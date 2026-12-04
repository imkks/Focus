package com.focus.app.core.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.focus.app.MainActivity
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.entity.AppHeartbeatEntity
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.limits.OverlayAction
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.core.usage.PhoneLockUnlockReceiver
import com.focus.app.core.usage.UsageSyncManager
import com.focus.app.feature.focus.FTOverlayActivity
import com.focus.app.feature.limits.OverlayActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Foreground usage & limit monitor (port of Regain's MyMonitorService + Lrg/G0).
 * Polls UsageEvents every 900ms, yields if Accessibility heartbeat < 5000ms,
 * skips while screen is off, and launches OverlayActivity on limit/doom-scroll triggers.
 */
@AndroidEntryPoint
class FocusMonitorService : Service() {

    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector
    @Inject lateinit var overlayDecisionEngine: OverlayDecisionEngine
    @Inject lateinit var appLimitDao: AppLimitDao
    @Inject lateinit var featureStatusDao: FeatureStatusDao
    @Inject lateinit var usageSyncManager: UsageSyncManager
    @Inject lateinit var permissionManager: PermissionManager
    @Inject lateinit var phoneLockUnlockReceiver: PhoneLockUnlockReceiver
    @Inject lateinit var monitorStateHolder: MonitorStateHolder
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var prefs: SharedPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var lastDbHeartbeatTs = 0L

    companion object {
        private const val TAG = "FocusBlock"
        const val NOTIFICATION_ID = 101
        const val CHANNEL_ID = "focus_monitor_channel"
        const val KEY_REGA_OVERLAY_EXPIRY = "rega_overlay_expiry_time"
        const val KEY_MONITOR_HEARTBEAT = "MONITOR_SERVICE_HEART_BEAT"

        fun start(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FocusMonitorService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        monitorStateHolder.isMonitorServiceRunning = true
        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        startPollingLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        monitorStateHolder.isMonitorServiceRunning = false
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startPollingLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            while (isActive) {
                val now = System.currentTimeMillis()
                runCatching {
                    if (now - lastDbHeartbeatTs >= FocusDefaults.MONITOR_HEARTBEAT_DB_INTERVAL_MS) {
                        lastDbHeartbeatTs = now
                        prefs.edit().putLong(KEY_MONITOR_HEARTBEAT, now).apply()
                        featureStatusDao.insertHeartbeat(
                            AppHeartbeatEntity(
                                name = "monitor_service",
                                timestamp = now,
                                trustedTimestamp = now,
                                createdAt = now,
                            ),
                        )
                    }

                    val screenOn = powerManager?.isInteractive ?: !phoneLockUnlockReceiver.isScreenOff
                    if (screenOn &&
                        !monitorStateHolder.shouldYieldToAccessibility(now) &&
                        permissionManager.hasUsageStatsPermission()
                    ) {
                        evaluateCurrentForegroundApp(now)
                    }
                }
                delay(FocusDefaults.CHECK_APP_INTERVAL_MS)
            }
        }
    }

    private suspend fun evaluateCurrentForegroundApp(now: Long) {
        val event = foregroundAppDetector.detectForegroundApp(now) ?: return
        if (event.eventType == 2) return
        if (event.appId == packageName) return
        if (!monitorStateHolder.canLaunchOverlay(event.appId, now)) return

        val appLimit = appLimitDao.getByAppId(event.appId)
        val nextMidnight = usageSyncManager.endOfDayMillis(now) + 1L
        if (appLimit != null && now > appLimit.euTodayResetExpiry) {
            appLimitDao.resetEuToday(appLimit.appId, nextMidnight)
        }
        val refreshedLimit = if (appLimit != null) appLimitDao.getByAppId(appLimit.appId) else null
        val regaCooldown = prefs.getLong(KEY_REGA_OVERLAY_EXPIRY, 0L)
        val focusSnapshot = focusRepository.getActiveFocusSessionSnapshot(now)

        val decision = overlayDecisionEngine.evaluate(
            appId = event.appId,
            className = event.className,
            ownPkg = packageName,
            eventTs = event.usageTimeStamp,
            now = now,
            nextMidnightMs = nextMidnight,
            isGlobalPaused = monitorStateHolder.isGlobalPaused,
            focusSession = focusSnapshot,
            isStandalonePmEnabledForApp = false,
            appLimit = refreshedLimit,
            regaCooldownExpiryMs = regaCooldown,
            queryTodayUsageMs = {
                val todayStart = usageSyncManager.startOfDayMillis(now)
                val todayMs = usageSyncManager.queryAppUsageInWindow(event.appId, todayStart, now)
                val recentWindowStart = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[0] * 60_000L)
                val recentMs = usageSyncManager.queryAppUsageInWindow(event.appId, recentWindowStart, now)
                Pair(todayMs, recentMs)
            },
            queryUsageSinceMs = { sinceTs ->
                usageSyncManager.queryAppUsageInWindow(event.appId, sinceTs, now)
            },
            onUpdateSnoozeExpiry = { newExpiry ->
                appLimitDao.updateSnoozeExpiry(event.appId, newExpiry)
            },
        )

        if (decision.action != OverlayAction.DO_NOTHING) {
            Log.d(TAG, "Monitor decision for ${event.appId}: ${decision.action} (focus=${focusSnapshot.isActive})")
        }

        if (decision.action == OverlayAction.SHOW_FT_OVERLAY) {
            monitorStateHolder.markOverlayLaunched(decision.appId, now)
            launchOverlayOnMain(FTOverlayActivity.createIntent(this, decision.appId))
        } else if (decision.action == OverlayAction.SHOW_GAME_OVERLAY ||
            decision.action == OverlayAction.SHOW_GAME_REGA_OVERLAY ||
            decision.action == OverlayAction.SHOW_LE_OVERLAY
        ) {
            monitorStateHolder.markOverlayLaunched(decision.appId, now)
            val overlayIntent = OverlayActivity.createIntent(
                context = this,
                appId = decision.appId,
                action = decision.action,
                todayUsageMs = decision.todayUsageMs,
                limitLeftMs = decision.limitLeftMs,
                openWaitTimeSecs = decision.openWaitTimeSecs,
                isIgnoreLimitActive = decision.isIgnoreLimitActive,
            )
            launchOverlayOnMain(overlayIntent)
        }
    }

    private suspend fun launchOverlayOnMain(intent: Intent) = withContext(Dispatchers.Main) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(intent)
        }.onFailure {
            Log.e(TAG, "Monitor failed to launch overlay", it)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Focus Monitor",
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus Monitor Active")
            .setContentText("Tracking app limits and focus rules locally.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .build()
    }
}

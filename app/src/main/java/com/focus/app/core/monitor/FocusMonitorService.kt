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
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.PhaseTransitionAction
import com.focus.app.core.focus.PhaseTransitionDecider
import com.focus.app.core.focus.PomodoroEngine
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
    @Inject lateinit var pomodoroEngine: PomodoroEngine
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
        if (intent?.action == "ACTION_ONE_MORE_MIN") {
            val targetApp = intent.getStringExtra("extra_app_id")
            if (!targetApp.isNullOrBlank()) {
                serviceScope.launch {
                    appLimitDao.applyOneMoreMin(targetApp, System.currentTimeMillis())
                    monitorStateHolder.oneMoreMinNotifiedAppId = null
                    foregroundAppDetector.invalidateCache()
                }
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(1999)
        }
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
                    checkOverdueActiveFocusPhase(now)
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

    private suspend fun checkOverdueActiveFocusPhase(now: Long) {
        val activeSession = focusRepository.getActiveSession() ?: return
        val events = focusRepository.getEventsForSession(activeSession.id)
        val state = pomodoroEngine.evaluateCurrentPhase(activeSession, events, now)
        // Phase-aware overdue check (not expectedEndTime alone, which is
        // stale across break/focus transitions): only act when the current
        // phase is actually due and the decider says a transition applies.
        // Paused, Stopwatch-focus and not-yet-due phases are no-ops.
        if (state.remainingPhaseMs > 0L) return
        val action = PhaseTransitionDecider.decide(
            mode = FocusMode.fromString(activeSession.mode),
            phase = state.phase,
            remainingPhaseMs = state.remainingPhaseMs,
        )
        if (action != PhaseTransitionAction.NONE &&
            state.phaseEndMs > 0L &&
            now >= state.phaseEndMs + 2_000L
        ) {
            focusRepository.handlePhaseAlarmTransition(activeSession.id)
        }
    }

    private suspend fun evaluateCurrentForegroundApp(now: Long) {
        if ((now - monitorStateHolder.lastPollAt) >= 5_000L) {
            monitorStateHolder.lastPollAt = now
            prefs.edit().putLong("MONITOR_LAST_POLL_AT", now).apply()
        }
        val event = foregroundAppDetector.detectForegroundApp(now) ?: return
        if (event.eventType == 2) return
        if (!monitorStateHolder.canLaunchOverlay(event.appId, now) && event.appId != packageName) return

        val appLimit = if (event.appId == packageName) null else appLimitDao.getByAppId(event.appId)
        val nextMidnight = usageSyncManager.endOfDayMillis(now) + 1L
        if (appLimit != null && now > appLimit.euTodayResetExpiry) {
            appLimitDao.resetEuToday(appLimit.appId, nextMidnight)
        }
        val refreshedLimit = if (appLimit != null) appLimitDao.getByAppId(appLimit.appId) else null
        val regaCooldown = prefs.getLong(KEY_REGA_OVERLAY_EXPIRY, 0L)
        val focusSnapshot = focusRepository.getActiveFocusSessionSnapshot(now)
        val isStandalonePm = when {
            event.appId in FocusDefaults.YOUTUBE_PACKAGES ->
                featureStatusDao.getById(com.focus.app.core.accessibility.FocusAccessibilityService.FEATURE_PM_YOUTUBE)?.isEnabled == true
            event.appId in FocusDefaults.BROWSER_PACKAGES ->
                featureStatusDao.getById(com.focus.app.core.accessibility.FocusAccessibilityService.FEATURE_PM_BROWSER)?.isEnabled == true
            else -> false
        }

        val decision = overlayDecisionEngine.evaluate(
            appId = event.appId,
            className = event.className,
            ownPkg = packageName,
            eventTs = event.usageTimeStamp,
            now = now,
            nextMidnightMs = nextMidnight,
            isGlobalPaused = monitorStateHolder.isGlobalPaused,
            focusSession = focusSnapshot,
            isStandalonePmEnabledForApp = isStandalonePm,
            appLimit = refreshedLimit,
            regaCooldownExpiryMs = regaCooldown,
            queryTodayUsageMs = {
                val todayStart = usageSyncManager.startOfDayMillis(now)
                val todayMs = usageSyncManager.queryAppUsageInWindow(event.appId, todayStart, now)
                val recent30Start = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[0] * 60_000L)
                val recent30Ms = usageSyncManager.queryAppUsageInWindow(event.appId, recent30Start, now)
                Pair(todayMs, recent30Ms)
            },
            queryUsageSinceMs = { sinceTs ->
                usageSyncManager.queryAppUsageInWindow(event.appId, sinceTs, now)
            },
            onUpdateSnoozeExpiry = { newExpiry ->
                appLimitDao.updateSnoozeExpiry(event.appId, newExpiry)
            },
            showLrRegaOverlay = true,
            queryRecent20And10UsageMs = {
                val todayStart = usageSyncManager.startOfDayMillis(now)
                val start20 = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[1] * 60_000L)
                val start10 = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[2] * 60_000L)
                val usage20 = usageSyncManager.queryAppUsageInWindow(event.appId, start20, now)
                val usage10 = usageSyncManager.queryAppUsageInWindow(event.appId, start10, now)
                Pair(usage20, usage10)
            },
        )

        if (decision.action != OverlayAction.DO_NOTHING) {
            Log.d(TAG, "Monitor decision for ${event.appId}: ${decision.action} (focus=${focusSnapshot.isActive})")
        }

        if (decision.showActiveBlockFloatingBubble) {
            com.focus.app.feature.limits.ActiveBlocksFloatingButtonService.show(this, decision.appId)
            if (monitorStateHolder.oneMoreMinNotifiedAppId != decision.appId) {
                monitorStateHolder.oneMoreMinNotifiedAppId = decision.appId
                postOneMoreMinNotification(decision.appId)
            }
        } else {
            com.focus.app.feature.limits.ActiveBlocksFloatingButtonService.hide(this)
        }

        if (decision.action == OverlayAction.HIDE_FT_OVERLAY) {
            monitorStateHolder.isOverlayCurrentlyVisible = false
            com.focus.app.feature.focus.FTOverlayService.hide(this)
            com.focus.app.feature.blocking.PMFloatingButtonService.hide(this)
            return
        }

        if (decision.action == OverlayAction.MINIMIZE_FT_OVERLAY) {
            monitorStateHolder.isOverlayCurrentlyVisible = false
            com.focus.app.feature.focus.FTOverlayService.show(this)
            return
        }

        if (!focusSnapshot.isActive) {
            com.focus.app.feature.focus.FTOverlayService.hide(this)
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

    private fun postOneMoreMinNotification(appId: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shortName = appId.substringAfterLast('.')
        val oneMoreIntent = Intent(this, FocusMonitorService::class.java).apply {
            action = "ACTION_ONE_MORE_MIN"
            putExtra("extra_app_id", appId)
        }
        val pi = PendingIntent.getService(
            this,
            appId.hashCode(),
            oneMoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("1 minute left on $shortName")
            .setContentText("Your daily limit is almost reached.")
            .addAction(0, "+1 More Min", pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        nm.notify(1999, notif)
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

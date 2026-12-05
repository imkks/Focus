package com.focus.app.core.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.focus.app.MainActivity
import com.focus.app.core.usage.formatDurationMillis
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground notification service for active Focus Timer / Pomodoro / Stopwatch sessions
 * with live 1s countdown/countup updates and Pause/Resume notification actions.
 */
@AndroidEntryPoint
class FocusTimerNotificationService : Service() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var statsEngine: FocusSessionStatsEngine
    @Inject lateinit var pomodoroEngine: PomodoroEngine

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickJob: Job? = null

    companion object {
        const val CHANNEL_ID = "focus_timer_channel"
        const val NOTIFICATION_ID = 1001
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val initial = buildIdleNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, initial)
        }
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startTicker()
        return START_STICKY
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob = serviceScope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val session = focusRepository.getActiveSession()
                if (session == null) {
                    stopSelf()
                    break
                }
                val now = System.currentTimeMillis()
                val events = focusRepository.getEventsForSession(session.id)
                val timing = statsEngine.computeLiveTiming(session, events, now)
                val pomState = pomodoroEngine.evaluateCurrentPhase(session, events, now)
                val mode = FocusMode.fromString(session.mode)

                val titleText = when {
                    pomState.phase == PomodoroPhase.SHORT_BREAK || pomState.phase == PomodoroPhase.LONG_BREAK ->
                        "Break time is active"
                    pomState.phase == PomodoroPhase.PAUSED ->
                        "Timer paused"
                    else -> "${mode.name.lowercase().replaceFirstChar { it.uppercase() }} · Focusing"
                }

                val isPaused = pomState.phase == PomodoroPhase.PAUSED
                val isBreak = pomState.phase == PomodoroPhase.SHORT_BREAK || pomState.phase == PomodoroPhase.LONG_BREAK
                val timeText = when {
                    mode == FocusMode.STOPWATCH && isPaused ->
                        "Elapsed ${formatDurationMillis(timing.elapsedFocusMs)} · Paused"
                    mode == FocusMode.STOPWATCH && !isBreak ->
                        "Elapsed ${formatDurationMillis(timing.elapsedFocusMs)}"
                    isPaused ->
                        "Remaining ${formatDurationMillis(pomState.remainingPhaseMs)} · Paused"
                    else -> "Remaining ${formatDurationMillis(pomState.remainingPhaseMs)}"
                }

                val openAppPi = PendingIntent.getActivity(
                    this@FocusTimerNotificationService,
                    0,
                    Intent(this@FocusTimerNotificationService, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val builder = NotificationCompat.Builder(this@FocusTimerNotificationService, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(titleText)
                    .setContentText(timeText)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setContentIntent(openAppPi)

                // Hardware Chronometer avoids polling noise while paused/running transitions cleanly
                if (!isPaused) {
                    if (mode == FocusMode.STOPWATCH && !isBreak) {
                        builder
                            .setWhen(now - timing.elapsedFocusMs)
                            .setUsesChronometer(true)
                            .setChronometerCountDown(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        builder
                            .setWhen(now + pomState.remainingPhaseMs)
                            .setUsesChronometer(true)
                            .setChronometerCountDown(true)
                    }
                } else {
                    builder.setUsesChronometer(false)
                }

                // Match Regain ts/C0: hide Pause/Resume action while Break time is active
                if (!isBreak) {
                    val actionIntent = Intent(this@FocusTimerNotificationService, FocusAlarmReceiver::class.java).apply {
                        action = if (isPaused) {
                            FocusAlarmScheduler.ACTION_FT_RESUME
                        } else {
                            FocusAlarmScheduler.ACTION_FT_PAUSE
                        }
                        putExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, session.id)
                    }
                    val actionPi = PendingIntent.getBroadcast(
                        this@FocusTimerNotificationService,
                        session.id.toInt() + 50,
                        actionIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    builder.addAction(
                        0,
                        if (isPaused) "Resume" else "Pause",
                        actionPi,
                    )
                }

                nm.notify(NOTIFICATION_ID, builder.build())
                delay(if (isPaused) 10_000L else 5_000L)
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Active Focus Timer",
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
    }

    private fun buildIdleNotification(): Notification {
        val openAppPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Focus Session Active")
            .setContentText("Running locally...")
            .setOngoing(true)
            .setContentIntent(openAppPi)
            .build()
    }
}

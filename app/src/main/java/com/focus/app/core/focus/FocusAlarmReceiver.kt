package com.focus.app.core.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.focus.app.MainActivity
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.permissions.FocusPermissionGate
import com.focus.app.core.permissions.PermissionGateRequest
import com.focus.app.core.permissions.PermissionGateResult
import com.focus.app.core.permissions.PermissionManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles Focus Timer / Pomodoro transitions, 2h inactivity checks, notification Pause/Resume,
 * and C68 Focus Schedule start/end alarms.
 */
@AndroidEntryPoint
class FocusAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var focusDao: FocusDao
    @Inject lateinit var alarmScheduler: FocusAlarmScheduler
    @Inject lateinit var permissionManager: PermissionManager

    companion object {
        const val ALERT_CHANNEL_ID = "focus_alerts_channel"
        const val ALERT_NOTIFICATION_ID = 1003
        const val INACTIVITY_NOTIFICATION_ID = 1102
        const val SCHEDULE_REMINDER_NOTIFICATION_ID = 505

        fun cancelAlertNotifications(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.cancel(ALERT_NOTIFICATION_ID)
            nm.cancel(INACTIVITY_NOTIFICATION_ID)
        }

        fun postAlertNotification(
            context: Context,
            title: String,
            message: String,
            notificationId: Int = ALERT_NOTIFICATION_ID,
            resumeSessionId: Long? = null,
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                nm.getNotificationChannel(ALERT_CHANNEL_ID) == null
            ) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        ALERT_CHANNEL_ID,
                        "Focus Session Alerts",
                        NotificationManager.IMPORTANCE_HIGH,
                    ),
                )
            }
            val openAppPi = PendingIntent.getActivity(
                context,
                notificationId + 7000,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val builder = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(openAppPi)
                .setAutoCancel(true)
            if (resumeSessionId != null && resumeSessionId > 0L) {
                val resumeIntent = Intent(context, FocusAlarmReceiver::class.java).apply {
                    action = FocusAlarmScheduler.ACTION_FT_RESUME
                    putExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, resumeSessionId)
                }
                val resumePi = PendingIntent.getBroadcast(
                    context,
                    resumeSessionId.toInt() + 900,
                    resumeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.addAction(0, "Resume timer", resumePi)
            }
            runCatching { nm.notify(notificationId, builder.build()) }
        }

        fun postFullScreenScheduleAlarm(
            context: Context,
            scheduleName: String,
            scheduleId: Int,
            alarmIntent: Intent,
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                nm.getNotificationChannel(ALERT_CHANNEL_ID) == null
            ) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        ALERT_CHANNEL_ID,
                        "Focus Session Alerts",
                        NotificationManager.IMPORTANCE_HIGH,
                    ),
                )
            }
            val fullScreenPi = PendingIntent.getActivity(
                context,
                9500 + scheduleId,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Focus Schedule · $scheduleName")
                .setContentText("Slide to start your scheduled focus session")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(fullScreenPi, true)
                .setAutoCancel(true)
                .setContentIntent(fullScreenPi)
                .build()
            runCatching { nm.notify(7100 + scheduleId, notif) }
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    FocusAlarmScheduler.ACTION_FT_PHASE_TRANSITION -> {
                        val sessionId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            val msg = focusRepository.handlePhaseAlarmTransition(sessionId)
                            if (msg != null) {
                                postAlertNotification(context, "Focus", msg)
                            }
                        }
                    }
                    FocusAlarmScheduler.ACTION_FT_INACTIVITY_CHECK -> {
                        val sessionId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            val paused = focusRepository.checkAndAutoPauseForInactivity(sessionId)
                            if (paused) {
                                postAlertNotification(
                                    context = context,
                                    title = "Focus Session Paused",
                                    message = "Auto-paused after 2 hours of inactivity. Tap Resume to continue.",
                                    notificationId = INACTIVITY_NOTIFICATION_ID,
                                    resumeSessionId = sessionId,
                                )
                            }
                        }
                    }
                    FocusAlarmScheduler.ACTION_FT_PAUSE -> {
                        val sessionId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            focusRepository.pauseSession(sessionId)
                        }
                    }
                    FocusAlarmScheduler.ACTION_FT_RESUME -> {
                        val sessionId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            val active = focusRepository.getActiveSession()
                            val gate = active?.takeIf { it.id == sessionId }?.let {
                                FocusPermissionGate.evaluate(
                                    permissionManager.getSnapshot(),
                                    PermissionGateRequest(
                                        mode = FocusMode.fromString(it.mode),
                                        isScheduled = it.scheduleId != null,
                                        notificationsBlocked = it.isNotificationsBlocked,
                                    ),
                                )
                            }
                            if (gate != null && !gate.canStart) {
                                postAlertNotification(
                                    context = context,
                                    title = "Focus not resumed",
                                    message = "Missing ${missingLabels(gate)}. " +
                                        "Open Focus to fix permissions, then resume.",
                                    notificationId = INACTIVITY_NOTIFICATION_ID,
                                )
                            } else {
                                focusRepository.resumeSession(sessionId)
                                cancelAlertNotifications(context)
                            }
                        }
                    }
                    FocusAlarmScheduler.ACTION_SCHEDULE_REMINDER -> {
                        val scheduleName = intent.getStringExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_NAME)
                            ?: "Focus Schedule"
                        postAlertNotification(
                            context = context,
                            title = "Upcoming Focus Session",
                            message = "$scheduleName starts in 15 minutes.",
                            notificationId = SCHEDULE_REMINDER_NOTIFICATION_ID,
                        )
                    }
                    FocusAlarmScheduler.ACTION_SCHEDULE_START -> {
                        val scheduleId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
                        val scheduleName = intent.getStringExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_NAME)
                            ?: "Scheduled Focus"
                        val durationMs = intent.getLongExtra(FocusAlarmScheduler.EXTRA_DURATION_MS, 0L)
                        if (scheduleId > 0L) {
                            val schedule = focusDao.getScheduleById(scheduleId)
                            if (schedule?.alarmEnabled == true) {
                                val alarmIntent = com.focus.app.feature.focus.C68AlarmActivity.createIntent(
                                    context = context,
                                    scheduleId = scheduleId,
                                    scheduleName = schedule.name,
                                    durationMs = if (durationMs > 0L) durationMs else schedule.durationMinutes * 60_000L,
                                )
                                postFullScreenScheduleAlarm(context, schedule.name, scheduleId.toInt(), alarmIntent)
                                runCatching { context.startActivity(alarmIntent) }
                            } else {
                                // Background start must not silently run
                                // unshielded: if required permissions were
                                // revoked, do not start and tell the user why.
                                val gate = FocusPermissionGate.evaluate(
                                    permissionManager.getSnapshot(),
                                    PermissionGateRequest(
                                        mode = FocusMode.STOPWATCH,
                                        isScheduled = true,
                                        notificationsBlocked = schedule?.isNotificationsBlocked
                                            ?: focusRepository.getConfig().isNotificationsBlocked,
                                    ),
                                )
                                if (!gate.canStart) {
                                    postAlertNotification(
                                        context = context,
                                        title = "$scheduleName didn't start",
                                        message = "Missing ${missingLabels(gate)}. " +
                                            "Open Focus to fix permissions, then start the session.",
                                    )
                                } else {
                                    focusRepository.startSessionFromConfig(
                                        scheduleId = scheduleId,
                                        overrideDurationMs = if (durationMs > 0L) durationMs else null,
                                    )
                                    postAlertNotification(context, "Focus", "$scheduleName started.")
                                }
                            }
                        }
                    }
                    FocusAlarmScheduler.ACTION_SCHEDULE_END -> {
                        val scheduleId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
                        val active = focusRepository.getActiveSession()
                        if (active != null && (scheduleId <= 0L || active.scheduleId == scheduleId)) {
                            focusRepository.endSession(active.id, markDeleted = false)
                            postAlertNotification(context, "Focus", "Focus Schedule completed!")
                        }
                        if (scheduleId > 0L) {
                            val schedule = focusDao.getScheduleById(scheduleId)
                            if (schedule != null) {
                                alarmScheduler.scheduleNextWindowFor(schedule)
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun missingLabels(gate: PermissionGateResult): String =
        gate.missingRequired.joinToString(", ") { it.label }
}

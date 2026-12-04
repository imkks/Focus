package com.focus.app.core.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.focus.app.core.database.dao.FocusDao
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

    companion object {
        private const val ALERT_CHANNEL_ID = "focus_alerts_channel"
        private const val ALERT_NOTIFICATION_ID = 1003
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
                                postTransitionAlert(context, msg)
                            }
                        }
                    }
                    FocusAlarmScheduler.ACTION_FT_INACTIVITY_CHECK -> {
                        val sessionId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SESSION_ID, -1L)
                        if (sessionId > 0L) {
                            val paused = focusRepository.checkAndAutoPauseForInactivity(sessionId)
                            if (paused) {
                                postTransitionAlert(context, "Focus session auto-paused after inactivity.")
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
                            focusRepository.resumeSession(sessionId)
                        }
                    }
                    FocusAlarmScheduler.ACTION_SCHEDULE_START -> {
                        val scheduleId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
                        val durationMs = intent.getLongExtra(FocusAlarmScheduler.EXTRA_DURATION_MS, 0L)
                        if (scheduleId > 0L) {
                            focusRepository.startSessionFromConfig(
                                scheduleId = scheduleId,
                                overrideDurationMs = if (durationMs > 0L) durationMs else null,
                            )
                            postTransitionAlert(context, "Focus Schedule started.")
                        }
                    }
                    FocusAlarmScheduler.ACTION_SCHEDULE_END -> {
                        val scheduleId = intent.getLongExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
                        val active = focusRepository.getActiveSession()
                        if (active != null && (scheduleId <= 0L || active.scheduleId == scheduleId)) {
                            focusRepository.endSession(active.id, markDeleted = false)
                            postTransitionAlert(context, "Focus Schedule completed!")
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

    private fun postTransitionAlert(context: Context, message: String) {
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
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Focus")
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(ALERT_NOTIFICATION_ID, notification) }
    }
}

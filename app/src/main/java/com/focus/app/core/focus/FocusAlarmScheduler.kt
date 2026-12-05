package com.focus.app.core.focus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.focus.app.MainActivity
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules AlarmManager.setAlarmClock exact wake-up alarms for Focus Timer / Pomodoro transitions,
 * 2-hour inactivity checks, and C68 Focus Schedules (Zen Mode).
 */
@Singleton
class FocusAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusDao: FocusDao,
    private val pomodoroEngine: PomodoroEngine,
    private val scheduleEngine: FocusScheduleEngine,
) {

    companion object {
        const val ACTION_FT_PHASE_TRANSITION = "com.evertrail.focus.action.FT_PHASE_TRANSITION"
        const val ACTION_FT_INACTIVITY_CHECK = "com.evertrail.focus.action.FT_INACTIVITY_CHECK"
        const val ACTION_FT_PAUSE = "com.evertrail.focus.action.FT_PAUSE"
        const val ACTION_FT_RESUME = "com.evertrail.focus.action.FT_RESUME"
        const val ACTION_SCHEDULE_REMINDER = "com.evertrail.focus.action.SCHEDULE_REMINDER"
        const val ACTION_SCHEDULE_START = "com.evertrail.focus.action.SCHEDULE_START"
        const val ACTION_SCHEDULE_END = "com.evertrail.focus.action.SCHEDULE_END"

        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_SCHEDULE_NAME = "extra_schedule_name"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_DURATION_MS = "extra_duration_ms"

        private const val ACTION_ORD_PHASE = 1
        private const val SCHEDULE_REMINDER_REQ_BASE = 250_000
        private const val SCHEDULE_START_REQ_BASE = 300_000
        private const val SCHEDULE_END_REQ_BASE = 400_000
    }

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleSessionAlarms(
        session: FocusTimerSessionEntity,
        triggerAtMs: Long?,
        isPaused: Boolean = false,
        inactivityAtMs: Long? = null,
    ) {
        val sessionId = session.id
        if (sessionId <= 0L) return

        // Phase transition alarm for TIMER and POMODORO
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_FT_PHASE_TRANSITION),
            pomodoroEngine.alarmRequestCode(sessionId, ACTION_ORD_PHASE),
        )
        if (!isPaused && triggerAtMs != null && triggerAtMs > System.currentTimeMillis()) {
            val pi = buildReceiverPendingIntent(
                action = ACTION_FT_PHASE_TRANSITION,
                requestCode = pomodoroEngine.alarmRequestCode(sessionId, ACTION_ORD_PHASE),
            ) {
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            setExactOrAlarmClock(triggerAtMs, pi)
        }

        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_FT_INACTIVITY_CHECK),
            pomodoroEngine.inactivityRequestCode(sessionId),
        )
        if (!isPaused) {
            // 2-hour inactivity auto-pause guard (only while actively running)
            val inactivityMs = inactivityAtMs ?: (
                System.currentTimeMillis() +
                    FocusDefaults.FT_INACTIVITY_THRESHOLD_HOURS * 3_600_000L
                )
            val inactivityPi = buildReceiverPendingIntent(
                action = ACTION_FT_INACTIVITY_CHECK,
                requestCode = pomodoroEngine.inactivityRequestCode(sessionId),
            ) {
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            setExactOrAlarmClock(inactivityMs, inactivityPi)
        }
    }

    fun rescheduleInactivityCheck(sessionId: Long, triggerAtMs: Long) {
        if (sessionId <= 0L || triggerAtMs <= System.currentTimeMillis()) return
        val inactivityPi = buildReceiverPendingIntent(
            action = ACTION_FT_INACTIVITY_CHECK,
            requestCode = pomodoroEngine.inactivityRequestCode(sessionId),
        ) {
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        setExactOrAlarmClock(triggerAtMs, inactivityPi)
    }

    fun cancelSessionAlarms(sessionId: Long) {
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_FT_PHASE_TRANSITION),
            pomodoroEngine.alarmRequestCode(sessionId, ACTION_ORD_PHASE),
        )
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_FT_INACTIVITY_CHECK),
            pomodoroEngine.inactivityRequestCode(sessionId),
        )
    }

    suspend fun rescheduleAll(nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val activeSession = focusDao.getActiveSession()
        if (activeSession != null) {
            val events = focusDao.getEventsForSession(activeSession.id)
            val state = pomodoroEngine.evaluateCurrentPhase(activeSession, events, nowMs)
            val targetMs = if (state.phase != PomodoroPhase.PAUSED && state.phaseEndMs > nowMs) {
                state.phaseEndMs
            } else {
                null
            }
            scheduleSessionAlarms(
                session = activeSession,
                triggerAtMs = targetMs,
                isPaused = state.phase == PomodoroPhase.PAUSED,
            )
        }

        val schedules = focusDao.getActiveSchedules()
        schedules.forEach { schedule ->
            scheduleNextWindowFor(schedule, nowMs)
        }
    }

    suspend fun scheduleNextWindowFor(
        schedule: FocusScheduleConfigEntity,
        nowMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        cancelScheduleAlarms(schedule.id)
        if (ScheduleConfigStatus.fromString(schedule.configStatus) != ScheduleConfigStatus.ACTIVE) {
            return@withContext
        }
        val deletedKeys = focusDao.getDeletedEntriesForSchedule(schedule.id)
            .map { it.deletedDateKey }
            .toSet()
        val window = scheduleEngine.computeNextWindow(schedule, nowMs, deletedKeys) ?: return@withContext

        val reminderMs = window.startMs - 15 * 60_000L
        if (reminderMs > nowMs) {
            val reminderPi = buildReceiverPendingIntent(
                action = ACTION_SCHEDULE_REMINDER,
                requestCode = SCHEDULE_REMINDER_REQ_BASE + schedule.id.toInt(),
            ) {
                putExtra(EXTRA_SCHEDULE_ID, schedule.id)
                putExtra(EXTRA_SCHEDULE_NAME, schedule.name)
            }
            setExactOrAlarmClock(reminderMs, reminderPi)
        }

        if (window.startMs > nowMs) {
            val startPi = buildReceiverPendingIntent(
                action = ACTION_SCHEDULE_START,
                requestCode = SCHEDULE_START_REQ_BASE + schedule.id.toInt(),
            ) {
                putExtra(EXTRA_SCHEDULE_ID, schedule.id)
                putExtra(EXTRA_DATE_KEY, window.dateKey)
                putExtra(EXTRA_DURATION_MS, window.endMs - window.startMs)
            }
            setExactOrAlarmClock(window.startMs, startPi)
        }

        if (window.endMs > nowMs) {
            val endPi = buildReceiverPendingIntent(
                action = ACTION_SCHEDULE_END,
                requestCode = SCHEDULE_END_REQ_BASE + schedule.id.toInt(),
            ) {
                putExtra(EXTRA_SCHEDULE_ID, schedule.id)
                putExtra(EXTRA_DATE_KEY, window.dateKey)
            }
            setExactOrAlarmClock(window.endMs, endPi)
        }
    }

    fun cancelScheduleAlarms(scheduleId: Long) {
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_SCHEDULE_REMINDER),
            SCHEDULE_REMINDER_REQ_BASE + scheduleId.toInt(),
        )
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_SCHEDULE_START),
            SCHEDULE_START_REQ_BASE + scheduleId.toInt(),
        )
        cancelPending(
            Intent(context, FocusAlarmReceiver::class.java).setAction(ACTION_SCHEDULE_END),
            SCHEDULE_END_REQ_BASE + scheduleId.toInt(),
        )
    }

    private fun buildReceiverPendingIntent(
        action: String,
        requestCode: Int,
        extras: Intent.() -> Unit,
    ): PendingIntent {
        val intent = Intent(context, FocusAlarmReceiver::class.java).apply {
            this.action = action
            extras()
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelPending(baseIntent: Intent, requestCode: Int) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            baseIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager?.cancel(pi)
        pi.cancel()
    }

    private fun setExactOrAlarmClock(triggerAtMs: Long, operation: PendingIntent) {
        val am = alarmManager ?: return
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
        val showIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canExact) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showIntent), operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        }
    }
}

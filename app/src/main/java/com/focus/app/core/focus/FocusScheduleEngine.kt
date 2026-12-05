package com.focus.app.core.focus

import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure JVM port of Regain's C68 Zen Mode / Focus Schedule engine:
 * - Day-of-week matching (1=Mon..7=Sun)
 * - Overnight wrap past 1440 minutes
 * - Deleted/skipped occurrence filtering (focus_schedule_delete_entries)
 * - Next window calculation for AlarmManager
 * - Schedule streak calculation (+1/day on REPEAT schedules)
 */
@Singleton
class FocusScheduleEngine @Inject constructor() {

    fun parseDaysCsv(daysCsv: String): Set<Int> {
        return daysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
    }

    fun computeActiveWindow(
        schedule: FocusScheduleConfigEntity,
        nowMs: Long,
        deletedDateKeys: Set<String>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): ScheduleWindow? {
        if (ScheduleConfigStatus.fromString(schedule.configStatus) != ScheduleConfigStatus.ACTIVE) {
            return null
        }
        val durationMs = schedule.durationMinutes.coerceAtLeast(1) * 60_000L
        val allowedDays = parseDaysCsv(schedule.daysCsv)
        val isRepeat = ScheduleType.fromString(schedule.scheduleType) == ScheduleType.REPEAT

        // Check yesterday (for overnight wrap past 1440m) and today
        for (dayOffset in listOf(-1, 0)) {
            val cal = calendarAtMidnight(nowMs, dayOffset, timeZone)
            val isoDay = calendarToIsoDay(cal.get(Calendar.DAY_OF_WEEK))
            if (isRepeat && allowedDays.isNotEmpty() && isoDay !in allowedDays) continue

            val dateKey = formatDateKey(cal.timeInMillis, timeZone)
            if (dateKey in deletedDateKeys) continue

            val startMs = cal.timeInMillis + schedule.startMinutesOfDay * 60_000L
            val endMs = startMs + durationMs
            if (schedule.startDateMs != null && startMs < schedule.startDateMs) continue
            if (schedule.endDateMs != null && startMs > schedule.endDateMs) continue
            if (nowMs in startMs until endMs) {
                return ScheduleWindow(
                    scheduleId = schedule.id,
                    dateKey = dateKey,
                    startMs = startMs,
                    endMs = endMs,
                )
            }
        }
        return null
    }

    fun computeNextWindow(
        schedule: FocusScheduleConfigEntity,
        afterMs: Long,
        deletedDateKeys: Set<String>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): ScheduleWindow? {
        if (ScheduleConfigStatus.fromString(schedule.configStatus) != ScheduleConfigStatus.ACTIVE) {
            return null
        }
        val durationMs = schedule.durationMinutes.coerceAtLeast(1) * 60_000L
        val allowedDays = parseDaysCsv(schedule.daysCsv)
        val isRepeat = ScheduleType.fromString(schedule.scheduleType) == ScheduleType.REPEAT

        // Scan -1 (in case an overnight window started yesterday and is still active or upcoming) through +14 days
        for (dayOffset in -1..14) {
            val cal = calendarAtMidnight(afterMs, dayOffset, timeZone)
            val isoDay = calendarToIsoDay(cal.get(Calendar.DAY_OF_WEEK))
            if (isRepeat && allowedDays.isNotEmpty() && isoDay !in allowedDays) continue

            val dateKey = formatDateKey(cal.timeInMillis, timeZone)
            if (dateKey in deletedDateKeys) continue

            val startMs = cal.timeInMillis + schedule.startMinutesOfDay * 60_000L
            val endMs = startMs + durationMs
            if (schedule.startDateMs != null && startMs < schedule.startDateMs) continue
            if (schedule.endDateMs != null && startMs > schedule.endDateMs) continue
            if (endMs > afterMs) {
                if (!isRepeat && dayOffset > 1) return null
                return ScheduleWindow(
                    scheduleId = schedule.id,
                    dateKey = dateKey,
                    startMs = startMs,
                    endMs = endMs,
                )
            }
        }
        return null
    }

    /**
     * +1 per day when a REPEAT schedule completes cleanly and streakUpdatedTimestamp < todayMidnightMs.
     */
    fun computeUpdatedStreak(
        currentStreak: Int,
        streakUpdatedTimestamp: Long,
        todayMidnightMs: Long,
        scheduleType: ScheduleType,
    ): Pair<Int, Long> {
        if (scheduleType != ScheduleType.REPEAT) {
            return currentStreak to streakUpdatedTimestamp
        }
        return if (streakUpdatedTimestamp < todayMidnightMs) {
            (currentStreak + 1) to todayMidnightMs
        } else {
            currentStreak to streakUpdatedTimestamp
        }
    }

    fun formatMinutesOfDay(minutesOfDay: Int): String {
        val norm = ((minutesOfDay % 1440) + 1440) % 1440
        val h = norm / 60
        val m = norm % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun calendarAtMidnight(
        baseMs: Long,
        dayOffset: Int,
        timeZone: TimeZone,
    ): Calendar {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = baseMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (dayOffset != 0) {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
        }
    }

    private fun calendarToIsoDay(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    private fun formatDateKey(dayStartMs: Long, timeZone: TimeZone): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return fmt.format(Date(dayStartMs))
    }
}

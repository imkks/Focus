package com.focus.app.core.streak

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Pure JVM port of Regain's at.1/k 370-day backfill + calendar epoch-day helpers (API 24+ safe).
 */
@Singleton
class StudyGoalBackfillEngine @Inject constructor() {

    fun computeMissingDaysToBackfill(
        targetEpochDay: Long,
        maxExistingEpochDay: Long?,
        defaultGoalMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): List<DailyStudyGoalEntity> {
        if (defaultGoalMinutes <= 0) return emptyList()
        val earliestAllowed = targetEpochDay - FocusDefaults.STUDY_GOAL_BACKFILL_MAX_DAYS
        val startDay = if (maxExistingEpochDay != null) {
            max(maxExistingEpochDay + 1L, earliestAllowed)
        } else {
            earliestAllowed
        }
        if (startDay > targetEpochDay) return emptyList()

        return (startDay..targetEpochDay).map { day ->
            DailyStudyGoalEntity(
                epochDay = day,
                goalMinutes = defaultGoalMinutes,
                isActiveDay = true,
                updatedAt = nowMs,
            )
        }
    }

    fun epochDayFromMillis(
        tsMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val localCal = Calendar.getInstance(timeZone).apply { timeInMillis = tsMs }
        val utcCal = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0,
            )
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis / FocusDefaults.MILLIS_IN_DAY
    }

    fun isoWeekMondayEpochDay(epochDay: Long): Long {
        // 1970-01-01 (epochDay = 0) was Thursday (0-based Mon=0 -> Thu=3)
        val dayIndexMon0 = ((epochDay + 3L) % 7L + 7L) % 7L
        return epochDay - dayIndexMon0
    }
}

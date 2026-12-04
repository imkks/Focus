package com.focus.app.core.streak

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

enum class StreakDayStatus {
    COMPLETED,
    FROZEN,
    MISSED,
    REPAIRED,
    OPEN_TODAY,
    INACTIVE,
}

data class DailyFocusSummary(
    val epochDay: Long,
    val bestSessionMs: Long,
    val totalFocusMs: Long,
    val hasTutorialSession: Boolean = false,
)

data class PendingStreakRepair(
    val lostStreak: Int,
    val lostEpochDay: Long,
    val deadlineEpochDay: Long,
)

data class StudyStreakSnapshot(
    val currentStreak: Int,
    val longestStreak: Int,
    val freezesUsedThisWeek: Int,
    val freezesLeftThisWeek: Int,
    val todayCompleted: Boolean,
    val pendingRepair: PendingStreakRepair?,
    val dayStatuses: Map<Long, StreakDayStatus>,
)

/**
 * Pure JVM port of Regain's LV5/e.B Study Streak Engine:
 * - Driven by completed focus_timer_session_stats (min single session = 5m / 300,000ms)
 * - 2 automatic freezes per ISO Monday-Sunday week
 * - Open today never consumes a freeze or breaks an active streak
 * - 3-day 30m (1,800,000ms) single-session repair window restores lost streak and marks days REPAIRED
 */
@Singleton
class StudyStreakEngine @Inject constructor(
    private val backfillEngine: StudyGoalBackfillEngine,
) {

    fun computeStreak(
        dailySummaries: Map<Long, DailyFocusSummary>,
        todayEpochDay: Long,
    ): StudyStreakSnapshot {
        if (dailySummaries.isEmpty()) {
            return StudyStreakSnapshot(
                currentStreak = 0,
                longestStreak = 0,
                freezesUsedThisWeek = 0,
                freezesLeftThisWeek = FocusDefaults.STREAK_FREEZES_PER_ISO_WEEK,
                todayCompleted = false,
                pendingRepair = null,
                dayStatuses = mapOf(todayEpochDay to StreakDayStatus.OPEN_TODAY),
            )
        }

        val minDay = minOf(dailySummaries.keys.minOrNull() ?: todayEpochDay, todayEpochDay)
        val dayStatuses = linkedMapOf<Long, StreakDayStatus>()
        val freezesUsedByWeek = mutableMapOf<Long, Int>()

        var currentStreak = 0
        var longestStreak = 0
        var pendingRepair: PendingStreakRepair? = null

        for (day in minDay..todayEpochDay) {
            val summary = dailySummaries[day]
            val qualifiesNormal = summary != null && (
                summary.bestSessionMs >= FocusDefaults.STREAK_MIN_SESSION_MS ||
                    summary.hasTutorialSession
                )
            val qualifiesRepair = summary != null &&
                summary.bestSessionMs >= FocusDefaults.STREAK_REPAIR_SESSION_MS

            if (pendingRepair != null) {
                if (day > pendingRepair.deadlineEpochDay) {
                    pendingRepair = null
                } else if (qualifiesRepair) {
                    currentStreak = pendingRepair.lostStreak + 1
                    longestStreak = max(longestStreak, currentStreak)
                    for (missedDay in pendingRepair.lostEpochDay until day) {
                        dayStatuses[missedDay] = StreakDayStatus.REPAIRED
                    }
                    dayStatuses[day] = StreakDayStatus.COMPLETED
                    pendingRepair = null
                    continue
                }
            }

            if (qualifiesNormal) {
                currentStreak += 1
                longestStreak = max(longestStreak, currentStreak)
                dayStatuses[day] = StreakDayStatus.COMPLETED
            } else if (day == todayEpochDay) {
                dayStatuses[day] = StreakDayStatus.OPEN_TODAY
            } else {
                if (currentStreak > 0) {
                    val weekMonday = backfillEngine.isoWeekMondayEpochDay(day)
                    val used = freezesUsedByWeek[weekMonday] ?: 0
                    if (used < FocusDefaults.STREAK_FREEZES_PER_ISO_WEEK) {
                        freezesUsedByWeek[weekMonday] = used + 1
                        dayStatuses[day] = StreakDayStatus.FROZEN
                    } else {
                        pendingRepair = PendingStreakRepair(
                            lostStreak = currentStreak,
                            lostEpochDay = day,
                            deadlineEpochDay = day + FocusDefaults.STREAK_REPAIR_WINDOW_DAYS,
                        )
                        currentStreak = 0
                        dayStatuses[day] = StreakDayStatus.MISSED
                    }
                } else {
                    dayStatuses[day] = StreakDayStatus.MISSED
                }
            }
        }

        if (pendingRepair != null && todayEpochDay > pendingRepair.deadlineEpochDay) {
            pendingRepair = null
        }

        val currentWeekMonday = backfillEngine.isoWeekMondayEpochDay(todayEpochDay)
        val freezesUsedThisWeek = freezesUsedByWeek[currentWeekMonday] ?: 0
        val freezesLeft = (FocusDefaults.STREAK_FREEZES_PER_ISO_WEEK - freezesUsedThisWeek).coerceAtLeast(0)

        return StudyStreakSnapshot(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            freezesUsedThisWeek = freezesUsedThisWeek,
            freezesLeftThisWeek = freezesLeft,
            todayCompleted = dayStatuses[todayEpochDay] == StreakDayStatus.COMPLETED,
            pendingRepair = pendingRepair,
            dayStatuses = dayStatuses,
        )
    }
}

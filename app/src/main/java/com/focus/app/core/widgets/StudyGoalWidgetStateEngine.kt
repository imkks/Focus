package com.focus.app.core.widgets

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exact 14-state machine for StudyGoalWidgetReceiverV1 & RegaGoalWidgetReceiverV1 (LPg/o).
 */
enum class StudyGoalWidgetState {
    FOCUSING,
    NO_GOAL,
    GOAL_DONE,
    REST_WELL,
    FIRST_FOCUS,
    MISSED_YOU,
    LAST_HOUR,
    STILL_TIME,
    NUDGE,
    READY,
    FOCUS_NOW,
    ALMOST,
    HALFWAY,
    KEEP_GOING,
}

@Singleton
class StudyGoalWidgetStateEngine @Inject constructor() {

    fun resolveState(
        isFocusing: Boolean,
        dailyGoalMins: Int,
        todayFocusMins: Int,
        hourOfDay: Int,
        hasEverFocused: Boolean,
        daysSinceLastFocus: Int,
    ): StudyGoalWidgetState {
        if (isFocusing) return StudyGoalWidgetState.FOCUSING
        if (dailyGoalMins <= 0) return StudyGoalWidgetState.NO_GOAL
        if (todayFocusMins >= dailyGoalMins) {
            return if (hourOfDay >= 21) StudyGoalWidgetState.REST_WELL else StudyGoalWidgetState.GOAL_DONE
        }
        if (!hasEverFocused) return StudyGoalWidgetState.FIRST_FOCUS

        if (todayFocusMins == 0) {
            return when {
                daysSinceLastFocus >= 3 -> StudyGoalWidgetState.MISSED_YOU
                hourOfDay >= 23 -> StudyGoalWidgetState.LAST_HOUR
                hourOfDay >= 20 -> StudyGoalWidgetState.STILL_TIME
                hourOfDay >= 16 -> StudyGoalWidgetState.NUDGE
                hourOfDay >= 11 -> StudyGoalWidgetState.FOCUS_NOW
                else -> StudyGoalWidgetState.READY
            }
        }

        val pct = (todayFocusMins * 100) / dailyGoalMins
        return when {
            pct >= 80 -> StudyGoalWidgetState.ALMOST
            pct >= 50 -> StudyGoalWidgetState.HALFWAY
            else -> StudyGoalWidgetState.KEEP_GOING
        }
    }

    fun headlineFor(state: StudyGoalWidgetState): String {
        return when (state) {
            StudyGoalWidgetState.FOCUSING -> "Focusing Now"
            StudyGoalWidgetState.NO_GOAL -> "Set a Daily Goal"
            StudyGoalWidgetState.GOAL_DONE -> "Goal Complete!"
            StudyGoalWidgetState.REST_WELL -> "Goal Done · Rest Well"
            StudyGoalWidgetState.FIRST_FOCUS -> "Start First Focus"
            StudyGoalWidgetState.MISSED_YOU -> "We Missed You!"
            StudyGoalWidgetState.LAST_HOUR -> "Last Hour Today"
            StudyGoalWidgetState.STILL_TIME -> "Still Time to Focus"
            StudyGoalWidgetState.NUDGE -> "Time for Deep Work"
            StudyGoalWidgetState.READY -> "Ready to Focus"
            StudyGoalWidgetState.FOCUS_NOW -> "Focus Now"
            StudyGoalWidgetState.ALMOST -> "Almost There!"
            StudyGoalWidgetState.HALFWAY -> "Halfway Done!"
            StudyGoalWidgetState.KEEP_GOING -> "Keep Going!"
        }
    }
}

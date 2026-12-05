package com.focus.app.core.focus

enum class FocusMode {
    TIMER,
    STOPWATCH,
    POMODORO,
    ;

    companion object {
        fun fromString(value: String): FocusMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TIMER
        }
    }
}

enum class FocusSessionStatus {
    ACTIVE,
    COMPLETED,
    SAVED,
    DELETED,
    ;

    companion object {
        fun fromString(value: String): FocusSessionStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ACTIVE
        }
    }
}

enum class FocusEventType(val code: Int) {
    FT_RESUME_EVENT(1),
    FT_PAUSE_EVENT(2),
    FT_START_BREAK_EVENT(3),
    FT_START_LONG_BREAK_EVENT(4),
    ;

    companion object {
        fun fromCode(code: Int): FocusEventType? = entries.firstOrNull { it.code == code }
    }
}

enum class PomodoroPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
    PAUSED,
    COMPLETED,
}

enum class AppAccessControl {
    BLOCKED,
    ALLOWED,
    RESTRICTED,
    ;

    companion object {
        fun fromString(value: String): AppAccessControl {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BLOCKED
        }
    }
}

enum class AppRestrictionType {
    YOUTUBE_SHORTS,
    YOUTUBE_HOMEPAGE,
    YOUTUBE_DISTRACTING_CHANNELS,
    BROWSER_ADULT_SITES,
    BROWSER_DISTRACTING_SITES,
    ;

    companion object {
        fun fromString(value: String): AppRestrictionType? {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
        }
    }
}

/**
 * Regain restriction implication rule:
 * Enabling YOUTUBE_DISTRACTING_CHANNELS automatically implies YOUTUBE_SHORTS.
 */
fun effectiveRestrictions(raw: Set<AppRestrictionType>): Set<AppRestrictionType> {
    return if (AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS in raw) {
        raw + AppRestrictionType.YOUTUBE_SHORTS
    } else {
        raw
    }
}

enum class ScheduleType {
    REPEAT,
    ONE_TIME,
    ;

    companion object {
        fun fromString(value: String): ScheduleType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: REPEAT
        }
    }
}

enum class ScheduleConfigStatus {
    DRAFT,
    ACTIVE,
    SUPERSEDED,
    DELETED,
    ;

    companion object {
        fun fromString(value: String): ScheduleConfigStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ACTIVE
        }
    }
}

enum class CelebrationTier {
    NONE,
    MILESTONE_CONFETTI,
    GOAL_COMPLETE,
}

data class MusicTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val localFileName: String,
    val remoteUrl: String,
)

data class MusicPlaybackState(
    val selectedTrackId: String = "NO_SOUND",
    val isPlaying: Boolean = false,
    val isFileCached: Boolean = false,
    val statusMessage: String = "No Sound",
)

data class AfterSessionResult(
    val percentOfGoal: Int,
    val bandIndex: Int,
    val headline: String,
    val subtext: String,
    val celebrationTier: CelebrationTier,
    val crossedMilestone: Int?,
    val sessionId: Long = 0L,
    val sessionStartMs: Long = 0L,
    val sessionFocusMs: Long = 0L,
    val noGoalConfigured: Boolean = false,
    val productiveAppUsageMs: Long = 0L,
    val distractingAppUsageMs: Long = 0L,
    val sessionAppsCount: Int = 0,
)

data class DailyFocusSegment(
    val dateKey: String,
    val dayStartMs: Long,
    val netFocusMs: Long,
    val totalBreakMs: Long,
    val excessBreakCreditMs: Long,
)

data class SessionStatsResult(
    val totalNetFocusMs: Long,
    val totalBreakMs: Long,
    val totalExcessBreakCreditMs: Long,
    val dailySegments: List<DailyFocusSegment>,
    val wasAnomalyCapped: Boolean,
)

data class PomodoroState(
    val phase: PomodoroPhase,
    val currentRound: Int,
    val completedFocusRounds: Int,
    val phaseStartMs: Long,
    val phaseEndMs: Long,
    val remainingPhaseMs: Long,
    val breaksUsed: Int,
)

data class ScheduleWindow(
    val scheduleId: Long,
    val dateKey: String,
    val startMs: Long,
    val endMs: Long,
)

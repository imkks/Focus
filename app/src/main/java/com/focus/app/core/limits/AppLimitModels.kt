package com.focus.app.core.limits

enum class AppLimitDifficulty(val raw: String) {
    NORMAL("NORMAL"),
    EASY("EASY"),
    ;

    companion object {
        fun fromRaw(raw: String?): AppLimitDifficulty {
            return if (raw.equals("EASY", ignoreCase = true)) EASY else NORMAL
        }
    }
}

enum class OverlayAction {
    DO_NOTHING,
    SHOW_GAME_OVERLAY,
    SHOW_GAME_REGA_OVERLAY,
    SHOW_LE_OVERLAY,
    SHOW_FT_OVERLAY,
    MINIMIZE_FT_OVERLAY,
    HIDE_FT_OVERLAY,
    HANDLE_PRODUCTIVE_MODE,
    HANDLE_FT_BLOCK_SHORTS,
    HANDLE_BROWSER_PRODUCTIVE_MODE,
}

data class OverlayDecision(
    val action: OverlayAction,
    val appId: String = "",
    val todayUsageMs: Long = 0L,
    val limitLeftMs: Long = 0L,
    val openWaitTimeSecs: Int = 0,
    val showActiveBlockFloatingBubble: Boolean = false,
    val isIgnoreLimitActive: Boolean = false,
)

data class SnoozeChip(
    val minutes: Int,
    val waitTimeMillis: Long,
    val isEnabled: Boolean = true,
)

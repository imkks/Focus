package com.focus.app.core.limits

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.floor

/**
 * Pure Kotlin port of Regain's Doom-Scroll & wait-time calculation (LM8/b.A & n).
 */
@Singleton
class DoomScrollEngine @Inject constructor() {

    fun computeWaitTimeSecs(
        todayUsageMs: Long,
        recent30MinUsageMs: Long,
        appLimitMins: Int,
        now: Long,
        regaCooldownExpiryMs: Long,
        recent20MinUsageMs: Long = recent30MinUsageMs,
        recent10MinUsageMs: Long = recent30MinUsageMs,
    ): Int {
        if (now < regaCooldownExpiryMs) {
            return 0
        }

        if (floor(todayUsageMs / 60_000.0) >= appLimitMins) {
            return FocusDefaults.APP_LIMIT_REACHED_WAIT_SECS
        }

        val minsList = FocusDefaults.DOOM_SCROLL_MINUTES
        val waitList = FocusDefaults.DOOM_SCROLL_WAIT_SECS
        val threshold = FocusDefaults.DOOM_SCROLL_THRESHOLD
        val recentWindows = listOf(recent30MinUsageMs, recent20MinUsageMs, recent10MinUsageMs)
        for (i in minsList.indices) {
            val windowUsageMs = recentWindows.getOrElse(i) { recent30MinUsageMs }
            if (windowUsageMs > minsList[i] * 60_000L * threshold) {
                return waitList[i]
            }
        }
        return 0
    }
}

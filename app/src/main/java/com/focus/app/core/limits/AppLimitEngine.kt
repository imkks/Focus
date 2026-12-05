package com.focus.app.core.limits

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.AppLimitEntity
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin port of Regain's App Limit state machine (LJ8/c0.d Step 7, Lg7/U.j, LWv/c.h).
 */
@Singleton
class AppLimitEngine @Inject constructor(
    private val doomScrollEngine: DoomScrollEngine,
) {

    fun computeEuTotal(limitMins: Int): Int = when {
        limitMins < 60 -> 1
        limitMins < 90 -> 2
        limitMins < 120 -> 3
        limitMins < 150 -> 4
        else -> 5
    }

    fun computeSnoozeChips(
        limitLeftMs: Long,
        isIgnoreLimitActive: Boolean,
    ): List<SnoozeChip> {
        val limitLeftMins = (limitLeftMs / 60_000L).toInt()
        val minVal = if (limitLeftMins >= 2 || isIgnoreLimitActive) 2 else 1
        return FocusDefaults.SNOOZE_CHIPS_MINS
            .filter { it >= minVal }
            .map { mins ->
                SnoozeChip(
                    minutes = mins,
                    waitTimeMillis = FocusDefaults.SNOOZE_WAIT_MILLIS_BY_MIN[mins] ?: 2_000L,
                    isEnabled = true,
                )
            }
    }

    fun computeSuggestedLimitMins(
        pastDaysUsageMs: List<Long>,
        todayUsageMs: Long? = null,
    ): Int {
        val weighted = pastDaysUsageMs.map { it * FocusDefaults.APP_LIMIT_SUGGESTION_RATIO } +
            listOfNotNull(todayUsageMs?.toDouble())
        if (weighted.isEmpty()) return FocusDefaults.APP_LIMIT_SUGGESTION_MIN_MINS
        val avgMins = (weighted.sum() / weighted.size) / 60_000.0
        return if (avgMins < FocusDefaults.APP_LIMIT_SUGGESTION_MIN_MINS) {
            FocusDefaults.APP_LIMIT_SUGGESTION_MIN_MINS
        } else {
            (ceil(avgMins / 20.0) * 20.0).roundToInt()
        }
    }

    fun isPaused(limit: AppLimitEntity, now: Long): Boolean {
        return (limit.pauseExpiryTime ?: 0L) > now
    }

    fun isIgnoreLimitActive(limit: AppLimitEntity, now: Long): Boolean {
        return (limit.ignoreLimitExpiryTime ?: 0L) > now
    }

    fun isStrictModeActive(limit: AppLimitEntity, now: Long): Boolean {
        return limit.isStrictModeEnabled &&
            (limit.strictModeExpiryTime == null || limit.strictModeExpiryTime > now)
    }

    /**
     * Evaluates App Limit state for a foreground app.
     * Callers provide suspend usage queries so this engine stays free of Android framework/Room.
     */
    suspend fun evaluateLimit(
        limit: AppLimitEntity,
        now: Long,
        nextMidnightMs: Long,
        regaCooldownExpiryMs: Long,
        showLrRegaOverlay: Boolean = true,
        queryTodayUsageMs: suspend () -> Pair<Long, Long>, // (todayUsageMs, recent30MinUsageMs)
        queryUsageSinceMs: suspend (sinceTs: Long) -> Long,
        onUpdateSnoozeExpiry: suspend (newExpiryMs: Long) -> Unit,
        queryRecent20And10UsageMs: (suspend () -> Pair<Long, Long>)? = null,
    ): OverlayDecision {
        if (!limit.enabled || isPaused(limit, now)) {
            return OverlayDecision(OverlayAction.DO_NOTHING, appId = limit.appId)
        }

        val difficulty = AppLimitDifficulty.fromRaw(limit.difficulty)
        val limitMs = limit.appLimitMins * 60_000L
        val snoozeExpiry = limit.snoozeExpiryTime ?: 0L

        if (difficulty == AppLimitDifficulty.EASY) {
            if (snoozeExpiry > now && (snoozeExpiry - now) / 1000L > FocusDefaults.SNOOZE_EXPIRY_GUARD_SECS) {
                return OverlayDecision(OverlayAction.DO_NOTHING, appId = limit.appId)
            }
            val (todayUsageMs, recent30Ms) = queryTodayUsageMs()
            if (todayUsageMs < limitMs) {
                onUpdateSnoozeExpiry(min(nextMidnightMs, now + (limitMs - todayUsageMs)))
                return OverlayDecision(OverlayAction.DO_NOTHING, appId = limit.appId, todayUsageMs = todayUsageMs)
            }
            return evaluateSnoozeAndBuildDecision(
                limit = limit,
                now = now,
                nextMidnightMs = nextMidnightMs,
                regaCooldownExpiryMs = regaCooldownExpiryMs,
                showLrRegaOverlay = showLrRegaOverlay,
                precomputedToday = Pair(todayUsageMs, recent30Ms),
                queryTodayUsageMs = queryTodayUsageMs,
                queryUsageSinceMs = queryUsageSinceMs,
                onUpdateSnoozeExpiry = onUpdateSnoozeExpiry,
                queryRecent20And10UsageMs = queryRecent20And10UsageMs,
            )
        }

        // NORMAL difficulty
        val snoozeStart = limit.snoozeStartTime
        if (snoozeStart != null && !isSameCalendarDate(snoozeStart, now)) {
            return buildDecision(
                limit = limit,
                now = now,
                isFirstOverlay = false,
                regaCooldownExpiryMs = regaCooldownExpiryMs,
                showLrRegaOverlay = showLrRegaOverlay,
                precomputedToday = null,
                queryTodayUsageMs = queryTodayUsageMs,
                queryRecent20And10UsageMs = queryRecent20And10UsageMs,
            )
        }

        return evaluateSnoozeAndBuildDecision(
            limit = limit,
            now = now,
            nextMidnightMs = nextMidnightMs,
            regaCooldownExpiryMs = regaCooldownExpiryMs,
            showLrRegaOverlay = showLrRegaOverlay,
            precomputedToday = null,
            queryTodayUsageMs = queryTodayUsageMs,
            queryUsageSinceMs = queryUsageSinceMs,
            onUpdateSnoozeExpiry = onUpdateSnoozeExpiry,
            queryRecent20And10UsageMs = queryRecent20And10UsageMs,
        )
    }

    private suspend fun evaluateSnoozeAndBuildDecision(
        limit: AppLimitEntity,
        now: Long,
        nextMidnightMs: Long,
        regaCooldownExpiryMs: Long,
        showLrRegaOverlay: Boolean,
        precomputedToday: Pair<Long, Long>?,
        queryTodayUsageMs: suspend () -> Pair<Long, Long>,
        queryUsageSinceMs: suspend (sinceTs: Long) -> Long,
        onUpdateSnoozeExpiry: suspend (newExpiryMs: Long) -> Unit,
        queryRecent20And10UsageMs: (suspend () -> Pair<Long, Long>)? = null,
    ): OverlayDecision {
        val snoozeStart = limit.snoozeStartTime
        val snoozeSelected = limit.snoozeSelectedTimeMs
        if (snoozeStart == null || snoozeSelected == null) {
            return buildDecision(
                limit = limit,
                now = now,
                isFirstOverlay = true,
                regaCooldownExpiryMs = regaCooldownExpiryMs,
                showLrRegaOverlay = showLrRegaOverlay,
                precomputedToday = precomputedToday,
                queryTodayUsageMs = queryTodayUsageMs,
                queryRecent20And10UsageMs = queryRecent20And10UsageMs,
            )
        }

        val snoozeExpiry = limit.snoozeExpiryTime ?: 0L
        if (snoozeExpiry > now && (snoozeExpiry - now) / 1000L > FocusDefaults.SNOOZE_EXPIRY_GUARD_SECS) {
            return OverlayDecision(OverlayAction.DO_NOTHING, appId = limit.appId)
        }

        val usageSinceSnoozeMs = queryUsageSinceMs(snoozeStart)
        return if (usageSinceSnoozeMs / 1000L > snoozeSelected / 1000L) {
            buildDecision(
                limit = limit,
                now = now,
                isFirstOverlay = false,
                regaCooldownExpiryMs = regaCooldownExpiryMs,
                showLrRegaOverlay = showLrRegaOverlay,
                precomputedToday = precomputedToday,
                queryTodayUsageMs = queryTodayUsageMs,
                queryRecent20And10UsageMs = queryRecent20And10UsageMs,
            )
        } else {
            onUpdateSnoozeExpiry(min(nextMidnightMs, now + max(0L, snoozeSelected - usageSinceSnoozeMs)))
            OverlayDecision(OverlayAction.DO_NOTHING, appId = limit.appId)
        }
    }

    private suspend fun buildDecision(
        limit: AppLimitEntity,
        now: Long,
        isFirstOverlay: Boolean,
        regaCooldownExpiryMs: Long,
        showLrRegaOverlay: Boolean,
        precomputedToday: Pair<Long, Long>?,
        queryTodayUsageMs: suspend () -> Pair<Long, Long>,
        queryRecent20And10UsageMs: (suspend () -> Pair<Long, Long>)? = null,
    ): OverlayDecision {
        val (todayUsageMs, recent30Ms) = precomputedToday ?: queryTodayUsageMs()
        val (recent20Ms, recent10Ms) = queryRecent20And10UsageMs?.invoke() ?: Pair(recent30Ms, recent30Ms)
        val rawWaitSecs = doomScrollEngine.computeWaitTimeSecs(
            todayUsageMs = todayUsageMs,
            recent30MinUsageMs = recent30Ms,
            appLimitMins = limit.appLimitMins,
            now = now,
            regaCooldownExpiryMs = regaCooldownExpiryMs,
            recent20MinUsageMs = recent20Ms,
            recent10MinUsageMs = recent10Ms,
        )
        val openWaitTime = if (isFirstOverlay) 0 else rawWaitSecs
        val limitLeftMs = (limit.appLimitMins * 60_000L) - todayUsageMs
        val ignoreActive = isIgnoreLimitActive(limit, now)

        val action = when {
            ignoreActive -> if (openWaitTime > 0) {
                OverlayAction.SHOW_GAME_REGA_OVERLAY
            } else {
                OverlayAction.SHOW_GAME_OVERLAY
            }
            limitLeftMs in 1L..59_999L -> return OverlayDecision(
                action = OverlayAction.DO_NOTHING,
                appId = limit.appId,
                todayUsageMs = todayUsageMs,
                limitLeftMs = limitLeftMs,
                openWaitTimeSecs = openWaitTime,
                showActiveBlockFloatingBubble = true,
            )
            limitLeftMs <= 0L -> OverlayAction.SHOW_LE_OVERLAY
            openWaitTime > 0 && showLrRegaOverlay -> OverlayAction.SHOW_GAME_REGA_OVERLAY
            else -> OverlayAction.SHOW_GAME_OVERLAY
        }

        return OverlayDecision(
            action = action,
            appId = limit.appId,
            todayUsageMs = todayUsageMs,
            limitLeftMs = limitLeftMs,
            openWaitTimeSecs = openWaitTime,
            isIgnoreLimitActive = ignoreActive,
        )
    }

    private fun isSameCalendarDate(tsA: Long, tsB: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = tsA }
        val calB = Calendar.getInstance().apply { timeInMillis = tsB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }
}

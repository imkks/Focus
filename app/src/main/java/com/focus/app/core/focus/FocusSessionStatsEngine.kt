package com.focus.app.core.focus

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

/**
 * Pure JVM port of Regain's LT3/b Focus Session Stats Engine:
 * - Event pairing (1=RESUME, 2=PAUSE, 3=SHORT_BREAK, 4=LONG_BREAK)
 * - Excess-break credit back to net focus when break exceeds allowed duration
 * - Midnight splitting across local dates
 * - 8-hour (28,800,000ms) anomaly cap
 * - TIMER end-timestamp clamp to expectedEndMs
 * - > 6,000ms per-app usage filter
 * - 2-hour inactivity auto-pause detection
 */
@Singleton
class FocusSessionStatsEngine @Inject constructor() {

    private enum class WalkState {
        FOCUS,
        PAUSED,
        SHORT_BREAK,
        LONG_BREAK,
    }

    private data class MutableDayAccum(
        val dateKey: String,
        val dayStartMs: Long,
        var netFocusMs: Long = 0L,
        var totalBreakMs: Long = 0L,
        var excessBreakCreditMs: Long = 0L,
    )

    data class LiveTimingSnapshot(
        val elapsedFocusMs: Long,
        val elapsedBreakMs: Long,
        val remainingMs: Long,
        val isPaused: Boolean,
        val isOnBreak: Boolean,
    )

    fun calculateSessionStats(
        sessionStartMs: Long,
        sessionEndMs: Long,
        mode: FocusMode,
        expectedEndMs: Long?,
        breakDurationMs: Long,
        longBreakDurationMs: Long,
        events: List<FocusTimerEventEntity>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): SessionStatsResult {
        if (sessionEndMs <= sessionStartMs) {
            return SessionStatsResult(0L, 0L, 0L, emptyList(), false)
        }

        val sortedEvents = events
            .asSequence()
            .filter { it.timestamp in sessionStartMs..sessionEndMs }
            .sortedWith(compareBy<FocusTimerEventEntity> { it.timestamp }.thenBy { it.id })
            .toList()
        val lastEventBeforeOrAtEnd = sortedEvents.lastOrNull()
        val isPausedAtEnd = lastEventBeforeOrAtEnd?.eventType == FocusEventType.FT_PAUSE_EVENT.code

        val effectiveEndMs = if (
            mode == FocusMode.TIMER &&
            !isPausedAtEnd &&
            expectedEndMs != null &&
            expectedEndMs > sessionStartMs
        ) {
            min(sessionEndMs, expectedEndMs)
        } else {
            sessionEndMs
        }

        if (effectiveEndMs <= sessionStartMs) {
            return SessionStatsResult(0L, 0L, 0L, emptyList(), false)
        }

        val clampedEvents = sortedEvents.filter { it.timestamp <= effectiveEndMs }

        val dayAccums = linkedMapOf<String, MutableDayAccum>()
        var currentState = WalkState.FOCUS
        var cursorMs = sessionStartMs

        fun accumulateInterval(startMs: Long, endMs: Long, state: WalkState) {
            if (endMs <= startMs) return
            when (state) {
                WalkState.FOCUS -> splitAndAdd(startMs, endMs, timeZone, dayAccums) { acc, slice ->
                    acc.netFocusMs += slice
                }
                WalkState.PAUSED -> Unit
                WalkState.SHORT_BREAK, WalkState.LONG_BREAK -> {
                    val maxAllowed = if (state == WalkState.SHORT_BREAK) {
                        max(0L, breakDurationMs)
                    } else {
                        max(0L, longBreakDurationMs)
                    }
                    val totalLen = endMs - startMs
                    if (totalLen <= maxAllowed) {
                        splitAndAdd(startMs, endMs, timeZone, dayAccums) { acc, slice ->
                            acc.totalBreakMs += slice
                        }
                    } else {
                        val breakEndMs = startMs + maxAllowed
                        splitAndAdd(startMs, breakEndMs, timeZone, dayAccums) { acc, slice ->
                            acc.totalBreakMs += slice
                        }
                        splitAndAdd(breakEndMs, endMs, timeZone, dayAccums) { acc, slice ->
                            acc.excessBreakCreditMs += slice
                            acc.netFocusMs += slice
                        }
                    }
                }
            }
        }

        for (event in clampedEvents) {
            accumulateInterval(cursorMs, event.timestamp, currentState)
            cursorMs = event.timestamp
            currentState = when (FocusEventType.fromCode(event.eventType)) {
                FocusEventType.FT_RESUME_EVENT -> WalkState.FOCUS
                FocusEventType.FT_PAUSE_EVENT -> WalkState.PAUSED
                FocusEventType.FT_START_BREAK_EVENT -> WalkState.SHORT_BREAK
                FocusEventType.FT_START_LONG_BREAK_EVENT -> WalkState.LONG_BREAK
                null -> currentState
            }
        }
        accumulateInterval(cursorMs, effectiveEndMs, currentState)

        // Apply 8-hour anomaly guard (Regain use_case/d.1 zeroes invalid > 8h focus sessions)
        val rawSegments = dayAccums.values.map {
            DailyFocusSegment(
                dateKey = it.dateKey,
                dayStartMs = it.dayStartMs,
                netFocusMs = it.netFocusMs,
                totalBreakMs = it.totalBreakMs,
                excessBreakCreditMs = it.excessBreakCreditMs,
            )
        }

        val rawTotalNet = rawSegments.sumOf { it.netFocusMs }
        val wasAnomaly = rawTotalNet > FocusDefaults.MAX_SESSION_STATS_DURATION_MS
        val finalSegments = if (!wasAnomaly) {
            rawSegments
        } else {
            rawSegments.map { seg ->
                seg.copy(
                    netFocusMs = 0L,
                    excessBreakCreditMs = 0L,
                )
            }
        }

        return SessionStatsResult(
            totalNetFocusMs = finalSegments.sumOf { it.netFocusMs },
            totalBreakMs = finalSegments.sumOf { it.totalBreakMs },
            totalExcessBreakCreditMs = finalSegments.sumOf { it.excessBreakCreditMs },
            dailySegments = finalSegments,
            wasAnomalyCapped = wasAnomaly,
        )
    }

    fun filterSessionAppUsage(rawUsageByApp: Map<String, Long>): Map<String, Long> {
        return rawUsageByApp.filterValues { it > FocusDefaults.MIN_SESSION_APP_USAGE_MS }
    }

    fun shouldAutoPauseForInactivity(lastEventOrStartMs: Long, nowMs: Long): Boolean {
        if (nowMs <= lastEventOrStartMs) return false
        val thresholdMs = FocusDefaults.FT_INACTIVITY_THRESHOLD_HOURS * 3_600_000L
        return (nowMs - lastEventOrStartMs) >= thresholdMs
    }

    fun computeLiveTiming(
        session: FocusTimerSessionEntity,
        events: List<FocusTimerEventEntity>,
        nowMs: Long,
    ): LiveTimingSnapshot {
        val sorted = events
            .asSequence()
            .filter { it.timestamp in session.startTime..nowMs }
            .sortedWith(compareBy<FocusTimerEventEntity> { it.timestamp }.thenBy { it.id })
            .toList()

        var state = WalkState.FOCUS
        var cursor = session.startTime
        var focusMs = 0L
        var breakMs = 0L

        for (ev in sorted) {
            val delta = max(0L, ev.timestamp - cursor)
            when (state) {
                WalkState.FOCUS -> focusMs += delta
                WalkState.SHORT_BREAK, WalkState.LONG_BREAK -> breakMs += delta
                WalkState.PAUSED -> Unit
            }
            cursor = ev.timestamp
            state = when (FocusEventType.fromCode(ev.eventType)) {
                FocusEventType.FT_RESUME_EVENT -> WalkState.FOCUS
                FocusEventType.FT_PAUSE_EVENT -> WalkState.PAUSED
                FocusEventType.FT_START_BREAK_EVENT -> WalkState.SHORT_BREAK
                FocusEventType.FT_START_LONG_BREAK_EVENT -> WalkState.LONG_BREAK
                null -> state
            }
        }
        val tail = max(0L, nowMs - cursor)
        when (state) {
            WalkState.FOCUS -> focusMs += tail
            WalkState.SHORT_BREAK, WalkState.LONG_BREAK -> breakMs += tail
            WalkState.PAUSED -> Unit
        }

        val mode = FocusMode.fromString(session.mode)
        val remaining = when (mode) {
            FocusMode.TIMER -> max(0L, session.durationMs - focusMs)
            FocusMode.POMODORO -> {
                if (state == WalkState.SHORT_BREAK) {
                    max(0L, session.breakDurationMs - tail)
                } else if (state == WalkState.LONG_BREAK) {
                    max(0L, session.longBreakDurationMs - tail)
                } else {
                    // Remaining in current focus block is tracked cleanly by PomodoroEngine as well
                    max(0L, session.durationMs - (focusMs % max(1L, session.durationMs)))
                }
            }
            FocusMode.STOPWATCH -> 0L
        }

        return LiveTimingSnapshot(
            elapsedFocusMs = focusMs,
            elapsedBreakMs = breakMs,
            remainingMs = remaining,
            isPaused = state == WalkState.PAUSED,
            isOnBreak = state == WalkState.SHORT_BREAK || state == WalkState.LONG_BREAK,
        )
    }

    private fun splitAndAdd(
        startMs: Long,
        endMs: Long,
        timeZone: TimeZone,
        accums: MutableMap<String, MutableDayAccum>,
        updater: (MutableDayAccum, Long) -> Unit,
    ) {
        if (endMs <= startMs) return
        val cal = Calendar.getInstance(timeZone)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        var cursor = startMs
        while (cursor < endMs) {
            cal.timeInMillis = cursor
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val nextDayStart = cal.timeInMillis
            val sliceEnd = min(endMs, nextDayStart)
            val sliceMs = sliceEnd - cursor
            if (sliceMs > 0L) {
                val dateKey = fmt.format(Date(dayStart))
                val accum = accums.getOrPut(dateKey) { MutableDayAccum(dateKey, dayStart) }
                updater(accum, sliceMs)
            }
            cursor = sliceEnd
        }
    }
}

package com.focus.app.core.focus

import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

enum class PhaseTransitionAction {
    NONE,
    START_BREAK,
    RESUME_FROM_BREAK,
    END_SESSION,
}

/**
 * Pure, phase-aware decision for what should happen when a phase alarm /
 * overdue check fires. Break-end resumes for every mode; focus-end ends
 * only a TIMER session (Pomodoro starts a break, Stopwatch keeps running).
 * A phase is due when its remaining time has run out (small grace for
 * alarm delivery jitter).
 */
object PhaseTransitionDecider {
    const val DUE_GRACE_MS = 1_500L

    fun decide(
        mode: FocusMode,
        phase: PomodoroPhase,
        remainingPhaseMs: Long,
    ): PhaseTransitionAction {
        if (phase == PomodoroPhase.PAUSED || phase == PomodoroPhase.COMPLETED) {
            return PhaseTransitionAction.NONE
        }
        if (remainingPhaseMs > DUE_GRACE_MS) return PhaseTransitionAction.NONE
        return when (phase) {
            PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK ->
                PhaseTransitionAction.RESUME_FROM_BREAK
            PomodoroPhase.FOCUS -> when (mode) {
                FocusMode.TIMER -> PhaseTransitionAction.END_SESSION
                FocusMode.POMODORO -> PhaseTransitionAction.START_BREAK
                FocusMode.STOPWATCH -> PhaseTransitionAction.NONE
            }
            PomodoroPhase.PAUSED, PomodoroPhase.COMPLETED -> PhaseTransitionAction.NONE
        }
    }
}

/**
 * Pure JVM port of Regain's Pomodoro state machine (LT3/b.e + LPm/B) and AlarmManager request codes.
 */
@Singleton
class PomodoroEngine @Inject constructor() {

    fun nextPhaseAfterFocus(
        completedFocusRounds: Int,
        roundsPerCycle: Int,
    ): PomodoroPhase {
        val safeCycle = max(1, roundsPerCycle)
        return if (completedFocusRounds > 0 && completedFocusRounds % safeCycle == 0) {
            PomodoroPhase.LONG_BREAK
        } else {
            PomodoroPhase.SHORT_BREAK
        }
    }

    fun evaluateCurrentPhase(
        session: FocusTimerSessionEntity,
        events: List<FocusTimerEventEntity>,
        nowMs: Long,
    ): PomodoroState {
        if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) {
            return PomodoroState(
                phase = PomodoroPhase.COMPLETED,
                currentRound = 1,
                completedFocusRounds = 0,
                phaseStartMs = session.startTime,
                phaseEndMs = session.endTime ?: nowMs,
                remainingPhaseMs = 0L,
                breaksUsed = 0,
            )
        }

        val sorted = events
            .asSequence()
            .filter { it.timestamp >= session.startTime }
            .sortedWith(compareBy<FocusTimerEventEntity> { it.timestamp }.thenBy { it.id })
            .toList()

        var phase = PomodoroPhase.FOCUS
        var activePhaseBeforePause = PomodoroPhase.FOCUS
        var currentRound = 1
        var completedFocusRounds = 0
        var breaksUsed = 0
        var phaseStartMs = session.startTime
        var accumulatedInCurrentPhaseMs = 0L
        // TIMER focus elapsed before the current break, so resuming a break
        // does not refill the whole timer duration.
        var focusAccumulatedBeforeBreakMs = 0L
        var cursorMs = session.startTime

        for (ev in sorted) {
            val delta = max(0L, ev.timestamp - cursorMs)
            when (FocusEventType.fromCode(ev.eventType)) {
                FocusEventType.FT_PAUSE_EVENT -> {
                    if (phase != PomodoroPhase.PAUSED) {
                        accumulatedInCurrentPhaseMs += delta
                        activePhaseBeforePause = phase
                        phase = PomodoroPhase.PAUSED
                        phaseStartMs = ev.timestamp
                    }
                }
                FocusEventType.FT_RESUME_EVENT -> {
                    if (phase == PomodoroPhase.SHORT_BREAK || phase == PomodoroPhase.LONG_BREAK) {
                        currentRound += 1
                        accumulatedInCurrentPhaseMs =
                            if (FocusMode.fromString(session.mode) == FocusMode.TIMER) {
                                focusAccumulatedBeforeBreakMs
                            } else {
                                0L
                            }
                        phase = PomodoroPhase.FOCUS
                        phaseStartMs = ev.timestamp
                    } else if (phase == PomodoroPhase.PAUSED) {
                        phase = activePhaseBeforePause
                        phaseStartMs = ev.timestamp
                    }
                }
                FocusEventType.FT_START_BREAK_EVENT -> {
                    if (phase == PomodoroPhase.FOCUS) {
                        focusAccumulatedBeforeBreakMs = accumulatedInCurrentPhaseMs + delta
                        completedFocusRounds += 1
                    } else if (phase == PomodoroPhase.PAUSED &&
                        activePhaseBeforePause == PomodoroPhase.FOCUS
                    ) {
                        focusAccumulatedBeforeBreakMs = accumulatedInCurrentPhaseMs
                        completedFocusRounds += 1
                    }
                    breaksUsed += 1
                    accumulatedInCurrentPhaseMs = 0L
                    phase = PomodoroPhase.SHORT_BREAK
                    phaseStartMs = ev.timestamp
                }
                FocusEventType.FT_START_LONG_BREAK_EVENT -> {
                    if (phase == PomodoroPhase.FOCUS) {
                        focusAccumulatedBeforeBreakMs = accumulatedInCurrentPhaseMs + delta
                        completedFocusRounds += 1
                    } else if (phase == PomodoroPhase.PAUSED &&
                        activePhaseBeforePause == PomodoroPhase.FOCUS
                    ) {
                        focusAccumulatedBeforeBreakMs = accumulatedInCurrentPhaseMs
                        completedFocusRounds += 1
                    }
                    breaksUsed += 1
                    accumulatedInCurrentPhaseMs = 0L
                    phase = PomodoroPhase.LONG_BREAK
                    phaseStartMs = ev.timestamp
                }
                null -> Unit
            }
            cursorMs = ev.timestamp
        }

        val targetPhaseDurationMs = when (phase) {
            PomodoroPhase.FOCUS -> session.durationMs
            PomodoroPhase.SHORT_BREAK -> session.breakDurationMs
            PomodoroPhase.LONG_BREAK -> session.longBreakDurationMs
            PomodoroPhase.PAUSED -> when (activePhaseBeforePause) {
                PomodoroPhase.SHORT_BREAK -> session.breakDurationMs
                PomodoroPhase.LONG_BREAK -> session.longBreakDurationMs
                else -> session.durationMs
            }
            PomodoroPhase.COMPLETED -> 0L
        }

        val elapsedSinceLastEvent = if (phase == PomodoroPhase.PAUSED) 0L else max(0L, nowMs - cursorMs)
        val totalInPhase = accumulatedInCurrentPhaseMs + elapsedSinceLastEvent
        val remainingPhaseMs = if (FocusMode.fromString(session.mode) == FocusMode.STOPWATCH && phase == PomodoroPhase.FOCUS) {
            0L
        } else {
            max(0L, targetPhaseDurationMs - totalInPhase)
        }
        val isStopwatchFocus = FocusMode.fromString(session.mode) == FocusMode.STOPWATCH &&
            phase == PomodoroPhase.FOCUS
        val phaseEndMs = when {
            phase == PomodoroPhase.PAUSED || isStopwatchFocus -> 0L
            remainingPhaseMs > 0L -> nowMs + remainingPhaseMs
            // Overdue: report when the phase was actually due, not "now",
            // so overdue checks do not flap on every poll.
            else -> cursorMs + max(0L, targetPhaseDurationMs - accumulatedInCurrentPhaseMs)
        }

        return PomodoroState(
            phase = phase,
            currentRound = currentRound,
            completedFocusRounds = completedFocusRounds,
            phaseStartMs = phaseStartMs,
            phaseEndMs = phaseEndMs,
            remainingPhaseMs = remainingPhaseMs,
            breaksUsed = breaksUsed,
        )
    }

    fun alarmRequestCode(sessionId: Long, actionOrdinal: Int): Int {
        return (sessionId.toInt() * 1000) + actionOrdinal
    }

    fun heartbeatRequestCode(sessionId: Long): Int {
        return 100_000 + sessionId.toInt()
    }

    fun inactivityRequestCode(sessionId: Long): Int {
        return 200_000 + sessionId.toInt()
    }
}

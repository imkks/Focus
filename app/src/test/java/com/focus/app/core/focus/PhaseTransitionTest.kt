package com.focus.app.core.focus

import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PhaseTransitionTest {

    private val engine = PomodoroEngine()

    @Test
    fun `due break resumes for every mode`() {
        for (mode in FocusMode.entries) {
            assertEquals(
                PhaseTransitionAction.RESUME_FROM_BREAK,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.SHORT_BREAK, 0L),
            )
            assertEquals(
                PhaseTransitionAction.RESUME_FROM_BREAK,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.LONG_BREAK, 0L),
            )
        }
    }

    @Test
    fun `due focus ends timer, starts pomodoro break, never ends stopwatch`() {
        assertEquals(
            PhaseTransitionAction.END_SESSION,
            PhaseTransitionDecider.decide(FocusMode.TIMER, PomodoroPhase.FOCUS, 0L),
        )
        assertEquals(
            PhaseTransitionAction.START_BREAK,
            PhaseTransitionDecider.decide(FocusMode.POMODORO, PomodoroPhase.FOCUS, 0L),
        )
        assertEquals(
            PhaseTransitionAction.NONE,
            PhaseTransitionDecider.decide(FocusMode.STOPWATCH, PomodoroPhase.FOCUS, 0L),
        )
    }

    @Test
    fun `paused completed and not yet due never transition`() {
        for (mode in FocusMode.entries) {
            assertEquals(
                PhaseTransitionAction.NONE,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.PAUSED, 0L),
            )
            assertEquals(
                PhaseTransitionAction.NONE,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.COMPLETED, 0L),
            )
            assertEquals(
                PhaseTransitionAction.NONE,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.FOCUS, 60_000L),
            )
            assertEquals(
                PhaseTransitionAction.NONE,
                PhaseTransitionDecider.decide(mode, PomodoroPhase.SHORT_BREAK, 60_000L),
            )
        }
    }

    private fun session(mode: FocusMode, start: Long) = FocusTimerSessionEntity(
        id = 1L,
        tagId = 1L,
        mode = mode.name,
        status = FocusSessionStatus.ACTIVE.name,
        startTime = start,
        durationMs = 1_500_000L, // 25m
        breakDurationMs = 300_000L, // 5m
        longBreakDurationMs = 600_000L,
        breaksAllowed = 2,
        pomodoroRoundsPerCycle = 3,
    )

    @Test
    fun `timer break does not refill focus duration on resume`() {
        val start = 1_000_000L
        // 10m focus, 5m break, resume; at +16m, 14m of focus remain (not 24m).
        val events = listOf(
            FocusTimerEventEntity(id = 1, sessionId = 1L, eventType = 3, timestamp = start + 600_000L),
            FocusTimerEventEntity(id = 2, sessionId = 1L, eventType = 1, timestamp = start + 900_000L),
        )
        val state = engine.evaluateCurrentPhase(
            session(FocusMode.TIMER, start),
            events,
            nowMs = start + 960_000L,
        )
        assertEquals(PomodoroPhase.FOCUS, state.phase)
        assertEquals(840_000L, state.remainingPhaseMs)
        assertEquals(start + 960_000L + 840_000L, state.phaseEndMs)
    }

    @Test
    fun `overdue break reports actual due time and resumes`() {
        val start = 1_000_000L
        val events = listOf(
            FocusTimerEventEntity(id = 1, sessionId = 1L, eventType = 3, timestamp = start + 600_000L),
        )
        // Break was due at start+15m; evaluating at start+20m must not move
        // phaseEndMs to "now" (that made overdue checks flap).
        val state = engine.evaluateCurrentPhase(
            session(FocusMode.STOPWATCH, start),
            events,
            nowMs = start + 1_200_000L,
        )
        assertEquals(PomodoroPhase.SHORT_BREAK, state.phase)
        assertEquals(0L, state.remainingPhaseMs)
        assertEquals(start + 900_000L, state.phaseEndMs)
        assertEquals(
            PhaseTransitionAction.RESUME_FROM_BREAK,
            PhaseTransitionDecider.decide(FocusMode.STOPWATCH, state.phase, state.remainingPhaseMs),
        )
    }

    @Test
    fun `pomodoro overdue focus starts break and overdue break resumes`() {
        val start = 1_000_000L
        val focusDue = engine.evaluateCurrentPhase(
            session(FocusMode.POMODORO, start),
            emptyList(),
            nowMs = start + 1_600_000L,
        )
        assertEquals(PomodoroPhase.FOCUS, focusDue.phase)
        assertEquals(start + 1_500_000L, focusDue.phaseEndMs)
        assertEquals(
            PhaseTransitionAction.START_BREAK,
            PhaseTransitionDecider.decide(FocusMode.POMODORO, focusDue.phase, focusDue.remainingPhaseMs),
        )

        val events = listOf(
            FocusTimerEventEntity(id = 1, sessionId = 1L, eventType = 3, timestamp = start + 1_500_000L),
        )
        val breakDue = engine.evaluateCurrentPhase(
            session(FocusMode.POMODORO, start),
            events,
            nowMs = start + 1_900_000L,
        )
        assertEquals(PomodoroPhase.SHORT_BREAK, breakDue.phase)
        assertEquals(
            PhaseTransitionAction.RESUME_FROM_BREAK,
            PhaseTransitionDecider.decide(FocusMode.POMODORO, breakDue.phase, breakDue.remainingPhaseMs),
        )
    }
}

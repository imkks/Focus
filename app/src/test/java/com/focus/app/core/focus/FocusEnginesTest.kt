package com.focus.app.core.focus

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FocusEnginesTest {

    private val statsEngine = FocusSessionStatsEngine()
    private val pomodoroEngine = PomodoroEngine()
    private val afterSessionEngine = AfterSessionEngine()
    private val scheduleEngine = FocusScheduleEngine()

    @Test
    fun `stats engine calculates net focus, pauses, and excess-break credit`() {
        val tz = TimeZone.getTimeZone("UTC")
        val start = 1_700_000_000_000L
        // 10m focus, 2m pause, 8m short break (limit 5m -> 3m excess credited to focus), then 5m focus
        val events = listOf(
            FocusTimerEventEntity(id = 1, sessionId = 1, eventType = 2, timestamp = start + 600_000L), // pause at 10m
            FocusTimerEventEntity(id = 2, sessionId = 1, eventType = 3, timestamp = start + 720_000L), // short break at 12m
            FocusTimerEventEntity(id = 3, sessionId = 1, eventType = 1, timestamp = start + 1_200_000L), // resume at 20m
        )
        val end = start + 1_500_000L // 25m total wall clock

        val res = statsEngine.calculateSessionStats(
            sessionStartMs = start,
            sessionEndMs = end,
            mode = FocusMode.POMODORO,
            expectedEndMs = null,
            breakDurationMs = 300_000L, // 5m
            longBreakDurationMs = 600_000L,
            events = events,
            timeZone = tz,
        )

        // Focus = 10m + 5m + 3m excess credit = 18m (1_080_000ms); break = 5m (300_000ms)
        assertEquals(1_080_000L, res.totalNetFocusMs)
        assertEquals(300_000L, res.totalBreakMs)
        assertEquals(180_000L, res.totalExcessBreakCreditMs)
        assertFalse(res.wasAnomalyCapped)
    }

    @Test
    fun `stats engine splits across local midnight and enforces 8h cap and timer clamp`() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(2025, Calendar.MARCH, 10, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = start + 25 * 60_000L // ends 00:15 next day

        val splitRes = statsEngine.calculateSessionStats(
            sessionStartMs = start,
            sessionEndMs = end,
            mode = FocusMode.STOPWATCH,
            expectedEndMs = null,
            breakDurationMs = 300_000L,
            longBreakDurationMs = 600_000L,
            events = emptyList(),
            timeZone = tz,
        )
        assertEquals(2, splitRes.dailySegments.size)
        assertEquals("2025-03-10", splitRes.dailySegments[0].dateKey)
        assertEquals(10 * 60_000L, splitRes.dailySegments[0].netFocusMs)
        assertEquals("2025-03-11", splitRes.dailySegments[1].dateKey)
        assertEquals(15 * 60_000L, splitRes.dailySegments[1].netFocusMs)

        // Timer mode clamp to expectedEndMs
        val clamped = statsEngine.calculateSessionStats(
            sessionStartMs = start,
            sessionEndMs = start + 60 * 60_000L,
            mode = FocusMode.TIMER,
            expectedEndMs = start + 25 * 60_000L,
            breakDurationMs = 300_000L,
            longBreakDurationMs = 600_000L,
            events = emptyList(),
            timeZone = tz,
        )
        assertEquals(25 * 60_000L, clamped.totalNetFocusMs)

        // 8h anomaly cap (10h session -> 8h capped)
        val capped = statsEngine.calculateSessionStats(
            sessionStartMs = start,
            sessionEndMs = start + 10 * 3_600_000L,
            mode = FocusMode.STOPWATCH,
            expectedEndMs = null,
            breakDurationMs = 300_000L,
            longBreakDurationMs = 600_000L,
            events = emptyList(),
            timeZone = tz,
        )
        assertEquals(0L, capped.totalNetFocusMs)
        assertTrue(capped.wasAnomalyCapped)

        // Paused TIMER session does NOT clamp to expectedEndMs
        val pausedTimer = statsEngine.calculateSessionStats(
            sessionStartMs = start,
            sessionEndMs = start + 1_800_000L,
            mode = FocusMode.TIMER,
            expectedEndMs = start + 1_500_000L,
            breakDurationMs = 300_000L,
            longBreakDurationMs = 600_000L,
            events = listOf(
                FocusTimerEventEntity(sessionId = 3L, eventType = 1, timestamp = start),
                FocusTimerEventEntity(sessionId = 3L, eventType = 2, timestamp = start + 600_000L),
            ),
            timeZone = tz,
        )
        assertEquals(600_000L, pausedTimer.totalNetFocusMs)
        assertFalse(pausedTimer.wasAnomalyCapped)

        // 6s app usage filter & 2h inactivity auto-pause
        val filteredUsage = statsEngine.filterSessionAppUsage(mapOf("a" to 6_000L, "b" to 6_001L))
        assertEquals(mapOf("b" to 6_001L), filteredUsage)
        assertFalse(statsEngine.shouldAutoPauseForInactivity(0L, 7_199_999L))
        assertTrue(statsEngine.shouldAutoPauseForInactivity(0L, 7_200_000L))
    }

    @Test
    fun `pomodoro engine cycles focus short break long break and builds request codes`() {
        assertEquals(PomodoroPhase.SHORT_BREAK, pomodoroEngine.nextPhaseAfterFocus(1, 3))
        assertEquals(PomodoroPhase.SHORT_BREAK, pomodoroEngine.nextPhaseAfterFocus(2, 3))
        assertEquals(PomodoroPhase.LONG_BREAK, pomodoroEngine.nextPhaseAfterFocus(3, 3))

        val session = FocusTimerSessionEntity(
            id = 7L,
            tagId = 1L,
            mode = FocusMode.POMODORO.name,
            status = FocusSessionStatus.ACTIVE.name,
            startTime = 1_000_000L,
            durationMs = 1_500_000L,
            breakDurationMs = 300_000L,
            longBreakDurationMs = 600_000L,
            breaksAllowed = 1,
            pomodoroRoundsPerCycle = 3,
        )
        val events = listOf(
            FocusTimerEventEntity(id = 1, sessionId = 7L, eventType = 3, timestamp = 2_500_000L), // short break
            FocusTimerEventEntity(id = 2, sessionId = 7L, eventType = 1, timestamp = 2_800_000L), // resume round 2
        )
        val state = pomodoroEngine.evaluateCurrentPhase(session, events, nowMs = 3_000_000L)
        assertEquals(PomodoroPhase.FOCUS, state.phase)
        assertEquals(2, state.currentRound)
        assertEquals(1, state.completedFocusRounds)
        assertEquals(1_300_000L, state.remainingPhaseMs)
        assertEquals(7001, pomodoroEngine.alarmRequestCode(7L, 1))
        assertEquals(100007, pomodoroEngine.heartbeatRequestCode(7L))
        assertEquals(200007, pomodoroEngine.inactivityRequestCode(7L))
    }

    @Test
    fun `after session engine resolves 22 bands and confetti milestones`() {
        val low = afterSessionEngine.evaluate(
            previousTodayFocusMs = 0L,
            sessionFocusMs = 60_000L, // 1m / 120m -> 1%
            dailyGoalMins = 120,
        )
        assertEquals(1, low.percentOfGoal)
        assertEquals(21, low.bandIndex)
        assertEquals(CelebrationTier.NONE, low.celebrationTier)

        val fifty = afterSessionEngine.evaluate(
            previousTodayFocusMs = 20 * 60_000L, // 20%
            sessionFocusMs = 30 * 60_000L, // -> 50%
            dailyGoalMins = 100,
        )
        assertEquals(50, fifty.percentOfGoal)
        assertEquals(11, fifty.bandIndex)
        assertEquals(CelebrationTier.MILESTONE_CONFETTI, fifty.celebrationTier)
        assertEquals(50, fifty.crossedMilestone)

        val noGoal = afterSessionEngine.evaluate(
            previousTodayFocusMs = 0L,
            sessionFocusMs = 1_500_000L,
            dailyGoalMins = 0,
            examName = "JEE",
        )
        assertTrue(noGoal.noGoalConfigured)
        assertEquals(0, noGoal.percentOfGoal)

        val examPersonalized = afterSessionEngine.evaluate(
            previousTodayFocusMs = 60 * 60_000L,
            sessionFocusMs = 30 * 60_000L,
            dailyGoalMins = 120,
            examName = "NEET",
        )
        assertFalse(examPersonalized.noGoalConfigured)
        assertTrue(examPersonalized.headline.contains("NEET"))

        val complete = afterSessionEngine.evaluate(
            previousTodayFocusMs = 95 * 60_000L,
            sessionFocusMs = 5 * 60_000L,
            dailyGoalMins = 100,
        )
        assertEquals(100, complete.percentOfGoal)
        assertEquals(1, complete.bandIndex)
        assertEquals(CelebrationTier.GOAL_COMPLETE, complete.celebrationTier)

        val over = afterSessionEngine.evaluate(
            previousTodayFocusMs = 100 * 60_000L,
            sessionFocusMs = 15 * 60_000L,
            dailyGoalMins = 100,
        )
        assertEquals(115, over.percentOfGoal)
        assertEquals(0, over.bandIndex)
        assertEquals(CelebrationTier.NONE, over.celebrationTier)
    }

    @Test
    fun `schedule engine handles overnight wrap, skip dates, next window, and streak`() {
        val tz = TimeZone.getTimeZone("UTC")
        // 2025-03-10 is a Monday (ISO day 1)
        val cal = Calendar.getInstance(tz).apply {
            set(2025, Calendar.MARCH, 10, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val mon2330 = cal.timeInMillis
        val tue0030 = mon2330 + 60 * 60_000L

        val overnightSchedule = FocusScheduleConfigEntity(
            id = 1L,
            name = "Night Study",
            scheduleType = ScheduleType.REPEAT.name,
            configStatus = ScheduleConfigStatus.ACTIVE.name,
            startMinutesOfDay = 23 * 60, // 23:00
            durationMinutes = 120, // until 01:00 Tuesday
            daysCsv = "1", // Mondays only
            tagId = 1L,
        )

        val activeWindow = scheduleEngine.computeActiveWindow(overnightSchedule, tue0030, emptySet(), tz)
        assertNotNull(activeWindow)
        assertEquals("2025-03-10", activeWindow?.dateKey)

        // Skipping 2025-03-10 removes the window and moves next occurrence 7 days forward
        assertNull(scheduleEngine.computeActiveWindow(overnightSchedule, tue0030, setOf("2025-03-10"), tz))
        val next = scheduleEngine.computeNextWindow(overnightSchedule, tue0030, setOf("2025-03-10"), tz)
        assertNotNull(next)
        assertEquals("2025-03-17", next?.dateKey)

        // Streak increments +1/day on REPEAT schedules idempotently
        val (s1, ts1) = scheduleEngine.computeUpdatedStreak(0, 0L, 1_000_000L, ScheduleType.REPEAT)
        assertEquals(1, s1)
        val (s2, _) = scheduleEngine.computeUpdatedStreak(s1, ts1, 1_000_000L, ScheduleType.REPEAT)
        assertEquals(1, s2)

        // Restriction implication: distracting channels implies shorts
        val effective = effectiveRestrictions(setOf(AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS))
        assertTrue(AppRestrictionType.YOUTUBE_SHORTS in effective)

        // startDateMs / endDateMs schedule date range filter
        val dateScoped = FocusScheduleConfigEntity(
            id = 9L,
            name = "Exam Sprint",
            scheduleType = ScheduleType.REPEAT.name,
            configStatus = ScheduleConfigStatus.ACTIVE.name,
            startMinutesOfDay = 0,
            durationMinutes = 60,
            daysCsv = "1,2,3,4,5,6,7",
            tagId = 1L,
            startDateMs = tue0030 + 5 * 86_400_000L,
            endDateMs = tue0030 + 10 * 86_400_000L,
        )
        assertNull(scheduleEngine.computeActiveWindow(dateScoped, tue0030, emptySet(), tz))
        val scopedNext = scheduleEngine.computeNextWindow(dateScoped, tue0030, emptySet(), tz)
        assertNotNull(scopedNext)
        assertTrue(scopedNext!!.startMs >= dateScoped.startDateMs!!)
    }

    @Test
    fun `resolveFocusAccessSets only blocks configured or distracting apps, not all installed apps`() {
        val configured = listOf(
            FocusTimerAllowedAppEntity("com.instagram.android", AppAccessControl.BLOCKED.name, 100L),
            FocusTimerAllowedAppEntity("com.google.android.youtube", AppAccessControl.RESTRICTED.name, 100L),
            FocusTimerAllowedAppEntity("com.zhiliaoapp.musically", AppAccessControl.ALLOWED.name, 100L),
        )
        val installedDistracting = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.reddit.frontpage",
        )
        val sets = resolveFocusAccessSets(
            allowedEntries = configured,
            installedDistractingIds = installedDistracting,
            isExempt = { it == "com.android.settings" },
        )

        // Configured BLOCKED + unconfigured distracting app are blocked
        assertTrue("com.instagram.android" in sets.blocked)
        assertTrue("com.reddit.frontpage" in sets.blocked)
        // Explicitly ALLOWED or RESTRICTED apps are not blocked
        assertFalse("com.zhiliaoapp.musically" in sets.blocked)
        assertFalse("com.google.android.youtube" in sets.blocked)
        assertTrue("com.google.android.youtube" in sets.restricted)
        // Regular/productive apps not in FocusTimerAllowedApps are never auto-blocked
        assertFalse("com.whatsapp" in sets.blocked)
        assertFalse("com.spotify.music" in sets.blocked)
        assertFalse("com.android.camera2" in sets.blocked)

        // When allowedEntries is empty, only distracting/preselected/YouTube apps default to blocked
        val emptyDbSets = resolveFocusAccessSets(
            allowedEntries = emptyList(),
            installedDistractingIds = setOf("com.reddit.frontpage"),
            isExempt = { it == "com.android.settings" },
        )
        assertTrue("com.reddit.frontpage" in emptyDbSets.blocked)
        assertTrue("com.google.android.youtube" in emptyDbSets.blocked)
        assertFalse("com.android.settings" in emptyDbSets.blocked)
        assertFalse("com.whatsapp" in emptyDbSets.blocked)
    }
}

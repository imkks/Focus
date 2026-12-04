package com.focus.app.core.growth

import com.focus.app.core.coach.AICoachRow
import com.focus.app.core.coach.RegaCoachSelector
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.stamps.StudyStampFilter
import com.focus.app.core.stamps.StudyStampRules
import com.focus.app.core.stamps.StudyStampShape
import com.focus.app.core.streak.DailyFocusSummary
import com.focus.app.core.streak.StreakDayStatus
import com.focus.app.core.streak.StreakIconAlias
import com.focus.app.core.streak.StreakIconSelector
import com.focus.app.core.streak.StudyGoalBackfillEngine
import com.focus.app.core.streak.StudyStreakEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class GrowthEnginesTest {

    private val backfillEngine = StudyGoalBackfillEngine()
    private val streakEngine = StudyStreakEngine(backfillEngine)
    private val iconSelector = StreakIconSelector()
    private val coachSelector = RegaCoachSelector()

    @Test
    fun `study goal backfill generates 370 days when empty and increments when populated`() {
        val today = 20_100L
        val full = backfillEngine.computeMissingDaysToBackfill(today, null, 120, nowMs = 1L)
        assertEquals(371, full.size) // [today - 370 .. today] inclusive
        assertEquals(today - 370L, full.first().epochDay)
        assertEquals(today, full.last().epochDay)

        val incremental = backfillEngine.computeMissingDaysToBackfill(today, today - 3L, 90, nowMs = 2L)
        assertEquals(3, incremental.size)
        assertEquals(listOf(today - 2L, today - 1L, today), incremental.map { it.epochDay })
    }

    @Test
    fun `streak engine handles 5m min, 2 weekly freezes, open today, and 3-day 30m repair`() {
        // Epoch day 4 is Monday 1970-01-05 (isoWeekMondayEpochDay == 4)
        val mon = 4L
        val summaries = mutableMapOf(
            mon to DailyFocusSummary(mon, FocusDefaults.STREAK_MIN_SESSION_MS, FocusDefaults.STREAK_MIN_SESSION_MS),
            // Tue & Wed missed -> should consume 2 freezes (within week Mon=4..Sun=10), streak preserved = 1
            (mon + 3L) to DailyFocusSummary(mon + 3L, FocusDefaults.STREAK_MIN_SESSION_MS, FocusDefaults.STREAK_MIN_SESSION_MS),
        )
        // Evaluating on Fri (mon+4): open today should NOT break or consume freeze
        val friSnapshot = streakEngine.computeStreak(summaries, todayEpochDay = mon + 4L)
        assertEquals(2, friSnapshot.currentStreak)
        assertEquals(2, friSnapshot.freezesUsedThisWeek)
        assertEquals(0, friSnapshot.freezesLeftThisWeek)
        assertEquals(StreakDayStatus.FROZEN, friSnapshot.dayStatuses[mon + 1L])
        assertEquals(StreakDayStatus.OPEN_TODAY, friSnapshot.dayStatuses[mon + 4L])

        // Miss Fri too (3rd miss in same ISO week) -> streak breaks at Fri with 3-day repair window until Mon(11)
        val satBreak = streakEngine.computeStreak(summaries, todayEpochDay = mon + 5L)
        assertEquals(0, satBreak.currentStreak)
        assertNotNull(satBreak.pendingRepair)
        assertEquals(2, satBreak.pendingRepair?.lostStreak)
        assertEquals(mon + 4L, satBreak.pendingRepair?.lostEpochDay)

        // Complete a 30m session on Sat (mon+5) -> repairs Fri & restores streak to 3!
        summaries[mon + 5L] = DailyFocusSummary(
            epochDay = mon + 5L,
            bestSessionMs = FocusDefaults.STREAK_REPAIR_SESSION_MS,
            totalFocusMs = FocusDefaults.STREAK_REPAIR_SESSION_MS,
        )
        val repaired = streakEngine.computeStreak(summaries, todayEpochDay = mon + 5L)
        assertEquals(3, repaired.currentStreak)
        assertNull(repaired.pendingRepair)
        assertEquals(StreakDayStatus.REPAIRED, repaired.dayStatuses[mon + 4L])
        assertEquals(StreakDayStatus.COMPLETED, repaired.dayStatuses[mon + 5L])
    }

    @Test
    fun `dynamic icon selector covers 28 aliases, deterministic rng, inactive rotation, and sony guard`() {
        assertEquals(28, StreakIconAlias.entries.size)
        assertFalse(iconSelector.isDeviceSupportedForDynamicIcons(25, "Google"))
        assertFalse(iconSelector.isDeviceSupportedForDynamicIcons(29, "Sony"))
        assertTrue(iconSelector.isDeviceSupportedForDynamicIcons(35, "Google"))

        val activeStreak = streakEngine.computeStreak(
            mapOf(100L to DailyFocusSummary(100L, 400_000L, 400_000L)),
            todayEpochDay = 101L,
        )
        val night1 = iconSelector.chooseIcon(activeStreak, epochDay = 101L, hourOfDay = 22, daysInactive = 0)
        val night2 = iconSelector.chooseIcon(activeStreak, epochDay = 101L, hourOfDay = 22, daysInactive = 0)
        assertEquals(night1, night2)
        assertTrue(night1.aliasSuffix.startsWith("streak_saver"))

        // 2-day inactive least-shown rotation
        val inactivePick = iconSelector.chooseIcon(
            streak = activeStreak,
            epochDay = 101L,
            hourOfDay = 10,
            daysInactive = 2,
            shownCounts = mapOf(
                StreakIconAlias.INACTIVE_DARK to 5,
                StreakIconAlias.INACTIVE_SCREAM to 5,
            ),
        )
        assertTrue(inactivePick.aliasSuffix.startsWith("inactive_"))
        assertFalse(inactivePick == StreakIconAlias.INACTIVE_DARK)
    }

    @Test
    fun `study stamp models enforce 160-char caption, 7 color filters, and borderless shapes`() {
        val longCaption = "A".repeat(200)
        assertEquals(160, StudyStampRules.sanitizeCaption(longCaption).length)
        assertEquals(7, StudyStampFilter.entries.size)
        StudyStampFilter.entries.forEach { assertEquals(20, it.colorMatrix20.size) }
        assertEquals("Ticket:borderless", StudyStampShape.TICKET.formatValue(true))
        assertEquals(StudyStampShape.TICKET to true, StudyStampShape.parse("Ticket:borderless"))
    }

    @Test
    fun `rega coach selector checks buckets, strict high usage money blend, and installed cta ranking`() {
        assertEquals("morning", coachSelector.timeOfDayBucket(6))
        assertEquals("evening", coachSelector.timeOfDayBucket(19))
        assertEquals("night", coachSelector.timeOfDayBucket(2))
        assertEquals("low", coachSelector.usageMinutesBucket(20))
        assertEquals("", coachSelector.usageMinutesBucket(60))
        assertEquals("high", coachSelector.usageMinutesBucket(61))

        val welcome = coachSelector.selectResponse(
            isFirstOverlay = true,
            appId = "com.instagram.android",
            appName = "Instagram",
            usageMins = 10,
            hourOfDay = 9,
            allowSmallResponses = true,
            candidates = emptyList(),
            installedAppAvgUsageMs = emptyMap(),
            installedAppNames = emptyMap(),
        )
        assertTrue(welcome.isWelcome)

        val rows = listOf(
            AICoachRow(
                appType = "social_media",
                usageMinutesBucket = "low",
                timeOfDayBucket = "morning",
                aiResponse = "Open notes instead!",
                aiResponseLength = 100,
                aiResponseCategory = "reflect",
                actionJson = """{"type":"notes_app","text":"Open {app_name}","link":""}""",
            ),
        )
        val picked = coachSelector.selectResponse(
            isFirstOverlay = false,
            appId = "com.instagram.android",
            appName = "Instagram",
            usageMins = 12,
            hourOfDay = 9,
            allowSmallResponses = true,
            candidates = rows,
            installedAppAvgUsageMs = mapOf(
                "com.google.android.keep" to 120_000L,
                "md.obsidian" to 450_000L,
            ),
            installedAppNames = mapOf(
                "com.google.android.keep" to "Google Keep",
                "md.obsidian" to "Obsidian",
            ),
            random = Random(42L),
        )
        assertEquals("Open notes instead!", picked.message)
        assertEquals("md.obsidian", picked.action?.resolvedPackage)
        assertEquals("Open Obsidian", picked.action?.text)
    }
}

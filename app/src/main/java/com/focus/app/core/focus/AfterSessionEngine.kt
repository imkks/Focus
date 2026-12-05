package com.focus.app.core.focus

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Pure JVM port of Regain's LW3/G, LW3/d, LW3/i0 After-Session celebration & 22 progress bands.
 */
@Singleton
class AfterSessionEngine @Inject constructor() {

    private data class ProgressBand(
        val index: Int,
        val headline: String,
        val subtext: String,
    )

    private val bands = listOf(
        ProgressBand(0, "Beyond 100%! Goal Crushed", "You went past your daily target — extraordinary deep work."),
        ProgressBand(1, "100% Daily Goal Complete!", "You hit your entire focus target for today."),
        ProgressBand(2, "95%+ — Almost There!", "Just one final sprint separates you from 100%."),
        ProgressBand(3, "90%+ — Final Stretch!", "90% milestone unlocked. Finish strong!"),
        ProgressBand(4, "85%+ — Nearly Done", "Your consistency today is paying off hugely."),
        ProgressBand(5, "80%+ — Strong Momentum", "Four-fifths of today's study goal complete."),
        ProgressBand(6, "75%+ — Three-Quarters Done!", "75% milestone hit — deep focus is locked in."),
        ProgressBand(7, "70%+ — Great Pace", "Over 70% done. Stay steady."),
        ProgressBand(8, "65%+ — Two-Thirds Complete", "Solid progress past the two-thirds mark."),
        ProgressBand(9, "60%+ — Well Past Halfway!", "60% milestone reached. Keep the streak alive."),
        ProgressBand(10, "55%+ — Building Lead", "More than halfway through today's target."),
        ProgressBand(11, "50%+ — Halfway There!", "50% milestone reached — half your goal is already banked."),
        ProgressBand(12, "45%+ — Closing On Halfway", "Almost at the 50% midpoint."),
        ProgressBand(13, "40%+ — Steady Progress", "Two-fifths of today's goal done."),
        ProgressBand(14, "35%+ — Finding Your Rhythm", "Focus flow is taking hold."),
        ProgressBand(15, "30%+ — Good Traction", "Solid early momentum toward your target."),
        ProgressBand(16, "25%+ — Quarter Goal Done!", "25% milestone unlocked — strong start!"),
        ProgressBand(17, "20%+ — One-Fifth In", "Every focused minute compounds."),
        ProgressBand(18, "15%+ — Warming Up", "You're actively building today's focus block."),
        ProgressBand(19, "10%+ — First Tenth Banked", "Great kick-off session."),
        ProgressBand(20, "5%+ — Off the Mark", "You've started moving the needle today."),
        ProgressBand(21, "1–4% — First Step Taken", "Starting is the hardest part. Keep going!"),
    )

    fun evaluate(
        previousTodayFocusMs: Long,
        sessionFocusMs: Long,
        dailyGoalMins: Int,
        examName: String? = null,
    ): AfterSessionResult {
        if (dailyGoalMins <= 0) {
            return AfterSessionResult(
                percentOfGoal = 0,
                bandIndex = 21,
                headline = "No goal for today",
                subtext = "Set a daily focus goal in Streaks to track goal milestones.",
                celebrationTier = CelebrationTier.NONE,
                crossedMilestone = null,
                sessionFocusMs = max(0L, sessionFocusMs),
                noGoalConfigured = true,
            )
        }

        val prevMins = (max(0L, previousTodayFocusMs) / 60_000L).toInt()
        val totalMins = ((max(0L, previousTodayFocusMs) + max(0L, sessionFocusMs)) / 60_000L).toInt()

        val prevPct = (prevMins * 100) / dailyGoalMins
        val pct = max(1, (totalMins * 100) / dailyGoalMins)

        val band = when {
            pct > 100 -> bands[0]
            pct == 100 -> bands[1]
            pct >= 95 -> bands[2]
            pct >= 90 -> bands[3]
            pct >= 85 -> bands[4]
            pct >= 80 -> bands[5]
            pct >= 75 -> bands[6]
            pct >= 70 -> bands[7]
            pct >= 65 -> bands[8]
            pct >= 60 -> bands[9]
            pct >= 55 -> bands[10]
            pct >= 50 -> bands[11]
            pct >= 45 -> bands[12]
            pct >= 40 -> bands[13]
            pct >= 35 -> bands[14]
            pct >= 30 -> bands[15]
            pct >= 25 -> bands[16]
            pct >= 20 -> bands[17]
            pct >= 15 -> bands[18]
            pct >= 10 -> bands[19]
            pct >= 5 -> bands[20]
            else -> bands[21]
        }

        val cleanExam = examName?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedHeadline = if (cleanExam != null) {
            when (band.index) {
                6 -> "75%+ — Ahead of the $cleanExam pack!"
                9 -> "60%+ — Real $cleanExam momentum!"
                11 -> "50%+ — Halfway to today's $cleanExam target!"
                13 -> "40%+ — Outworking most $cleanExam aspirants"
                17 -> "20%+ — $cleanExam prep underway"
                else -> band.headline
            }
        } else {
            band.headline
        }

        val crossedMilestone = FocusDefaults.CONFETTI_MILESTONE_PERCENTAGES
            .lastOrNull { milestone -> prevPct < milestone && pct >= milestone }

        val celebrationTier = when {
            pct >= 100 && prevPct < 100 -> CelebrationTier.GOAL_COMPLETE
            crossedMilestone != null -> CelebrationTier.MILESTONE_CONFETTI
            else -> CelebrationTier.NONE
        }

        return AfterSessionResult(
            percentOfGoal = pct,
            bandIndex = band.index,
            headline = resolvedHeadline,
            subtext = band.subtext,
            celebrationTier = celebrationTier,
            crossedMilestone = if (celebrationTier == CelebrationTier.GOAL_COMPLETE) 100 else crossedMilestone,
            sessionFocusMs = max(0L, sessionFocusMs),
        )
    }
}

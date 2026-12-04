package com.focus.app.core.streak

import java.util.SplittableRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exact 28 Dynamic Launcher Icon aliases ported from Lad/d.smali and Lad/b.smali.
 */
enum class StreakIconAlias(
    val aliasSuffix: String,
    val displayName: String,
) {
    DEFAULT("default", "Default Rega"),
    UNHINGED_CRY("unhinged_cry", "Backgrounded Cry"),

    // Afternoon (12:00-18:00)
    PRE_STREAK_SAVER_3("pre_streak_saver_3", "Pre-Saver 3"),
    PRE_STREAK_SAVER_4("pre_streak_saver_4", "Pre-Saver 4"),

    // Evening (18:00-21:00)
    PRE_STREAK_SAVER_5("pre_streak_saver_5", "Pre-Saver 5"),
    PRE_STREAK_SAVER_6("pre_streak_saver_6", "Pre-Saver 6"),
    PRE_STREAK_SAVER_7("pre_streak_saver_7", "Pre-Saver 7"),
    PRE_STREAK_SAVER_8("pre_streak_saver_8", "Pre-Saver 8"),
    PRE_STREAK_SAVER_9("pre_streak_saver_9", "Pre-Saver 9"),

    // Night (21:00-24:00) weighted saver pool (sum = 100.0)
    STREAK_SAVER("streak_saver", "Saver 1"),
    STREAK_SAVER_2("streak_saver_2", "Saver 2"),
    STREAK_SAVER_3("streak_saver_3", "Saver 3"),
    STREAK_SAVER_4("streak_saver_4", "Saver 4"),
    STREAK_SAVER_5("streak_saver_5", "Saver 5"),
    STREAK_SAVER_6("streak_saver_6", "Saver 6"),
    STREAK_SAVER_7("streak_saver_7", "Saver 7"),

    // Frozen pool
    STREAK_FROZEN_1("streak_frozen_1", "Frozen 1"),
    STREAK_FROZEN_2("streak_frozen_2", "Frozen 2"),
    STREAK_FROZEN_3("streak_frozen_3", "Frozen 3"),

    // 2-day inactive least-shown rotation
    INACTIVE_DARK("inactive_dark", "Inactive Dark"),
    INACTIVE_SCREAM("inactive_scream", "Inactive Scream"),
    INACTIVE_BLACK_AND_WHITE("inactive_black_and_white", "Inactive B&W"),
    INACTIVE_CHICKEN("inactive_chicken", "Inactive Chicken"),
    INACTIVE_BONE("inactive_bone", "Inactive Bone"),
    INACTIVE_BUFFERING("inactive_buffering", "Inactive Buffering"),
    INACTIVE_ROCK("inactive_rock", "Inactive Rock"),
    INACTIVE_BLOB_FISH("inactive_blob_fish", "Inactive Blob Fish"),
    INACTIVE_HORROR("inactive_horror", "Inactive Horror"),
    ;

    fun fullComponentClassName(packageName: String): String = "$packageName.StreakIcon_$aliasSuffix"
}

/**
 * Pure JVM deterministic icon selector using SplittableRandom(epochDay * 31 + salt * 7 + seed * 1_000_003).
 */
@Singleton
class StreakIconSelector @Inject constructor() {

    private val afternoonPool = listOf(
        StreakIconAlias.PRE_STREAK_SAVER_3,
        StreakIconAlias.PRE_STREAK_SAVER_4,
    )

    private val eveningPool = listOf(
        StreakIconAlias.PRE_STREAK_SAVER_5,
        StreakIconAlias.PRE_STREAK_SAVER_6,
        StreakIconAlias.PRE_STREAK_SAVER_7,
        StreakIconAlias.PRE_STREAK_SAVER_8,
        StreakIconAlias.PRE_STREAK_SAVER_9,
    )

    private val nightWeightedPool = listOf(
        StreakIconAlias.STREAK_SAVER to 43.0,
        StreakIconAlias.STREAK_SAVER_2 to 22.0,
        StreakIconAlias.STREAK_SAVER_3 to 20.0,
        StreakIconAlias.STREAK_SAVER_4 to 4.0,
        StreakIconAlias.STREAK_SAVER_5 to 3.9,
        StreakIconAlias.STREAK_SAVER_6 to 3.6,
        StreakIconAlias.STREAK_SAVER_7 to 3.5,
    )

    private val frozenPool = listOf(
        StreakIconAlias.STREAK_FROZEN_1,
        StreakIconAlias.STREAK_FROZEN_2,
        StreakIconAlias.STREAK_FROZEN_3,
    )

    private val inactivePool = listOf(
        StreakIconAlias.INACTIVE_DARK,
        StreakIconAlias.INACTIVE_SCREAM,
        StreakIconAlias.INACTIVE_BLACK_AND_WHITE,
        StreakIconAlias.INACTIVE_CHICKEN,
        StreakIconAlias.INACTIVE_BONE,
        StreakIconAlias.INACTIVE_BUFFERING,
        StreakIconAlias.INACTIVE_ROCK,
        StreakIconAlias.INACTIVE_BLOB_FISH,
        StreakIconAlias.INACTIVE_HORROR,
    )

    fun isDeviceSupportedForDynamicIcons(sdkInt: Int, manufacturer: String): Boolean {
        if (sdkInt < 26) return false
        if (sdkInt == 29 && manufacturer.equals("sony", ignoreCase = true)) return false
        return true
    }

    fun chooseIcon(
        streak: StudyStreakSnapshot,
        epochDay: Long,
        hourOfDay: Int,
        daysInactive: Int,
        isBackgroundedCry: Boolean = false,
        shownCounts: Map<StreakIconAlias, Int> = emptyMap(),
        seed: Long = 1L,
        salt: Long = 1L,
    ): StreakIconAlias {
        val rng = SplittableRandom(epochDay * 31L + salt * 7L + seed * 1_000_003L)

        if (isBackgroundedCry) {
            return StreakIconAlias.UNHINGED_CRY
        }

        if (daysInactive >= 2) {
            val minShown = inactivePool.minOf { shownCounts[it] ?: 0 }
            val candidates = inactivePool.filter { (shownCounts[it] ?: 0) == minShown }
            return candidates[rng.nextInt(candidates.size)]
        }

        val yesterdayFrozen = streak.dayStatuses[epochDay - 1L] == StreakDayStatus.FROZEN
        if (yesterdayFrozen && streak.freezesLeftThisWeek > 0 && hourOfDay < 21) {
            return frozenPool[rng.nextInt(frozenPool.size)]
        }

        if (streak.todayCompleted || streak.currentStreak == 0) {
            return StreakIconAlias.DEFAULT
        }

        return when (hourOfDay) {
            in 21..23 -> pickWeighted(nightWeightedPool, rng)
            in 18..20 -> eveningPool[rng.nextInt(eveningPool.size)]
            in 12..17 -> afternoonPool[rng.nextInt(afternoonPool.size)]
            else -> StreakIconAlias.DEFAULT
        }
    }

    private fun pickWeighted(
        pool: List<Pair<StreakIconAlias, Double>>,
        rng: SplittableRandom,
    ): StreakIconAlias {
        val total = pool.sumOf { it.second }
        val roll = rng.nextDouble(total)
        var cumulative = 0.0
        for ((alias, weight) in pool) {
            cumulative += weight
            if (roll < cumulative) return alias
        }
        return pool.first().first
    }
}

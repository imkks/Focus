package com.focus.app.core.usage

import com.focus.app.core.database.dao.BeforeAfterImpactRow
import kotlinx.coroutines.flow.Flow

data class ImpactStats(
    val beforeRegainDistractingMins: Int,
    val afterRegainDailyUsageMins: Int,
    val afterRegainDailyDistractingMins: Int,
    val timeSavedDailyMins: Int,
    val totalHoursSaved: Int,
    val hasData: Boolean,
)

data class WeeklyUsageComparison(
    val thisWeekTotalMs: Long = 0L,
    val prevWeekTotalMs: Long = 0L,
    val thisWeekDistractingMs: Long = 0L,
    val prevWeekDistractingMs: Long = 0L,
    val deltaPercent: Int = 0,
    val topDistractingApp: ResolvedAppUsageItem? = null,
    val topProductiveApp: ResolvedAppUsageItem? = null,
)

/**
 * Pluggable usage & category repository interface.
 */
interface UsageRepository {
    fun observeTodaySummary(): Flow<UsageCategorySummary>
    fun observeRangeSummary(days: Int): Flow<UsageCategorySummary>
    suspend fun getWeeklyComparison(): WeeklyUsageComparison
    fun observeTodayUnlockCount(): Flow<Int>
    fun observeImpactStats(): Flow<ImpactStats>
    suspend fun setUserAppCategory(appId: String, category: AppCategory)
    suspend fun refreshAll(forceRefresh: Boolean = false)
}

fun BeforeAfterImpactRow?.toImpactStats(): ImpactStats {
    if (this == null) {
        return ImpactStats(0, 0, 0, 0, 0, hasData = false)
    }
    val before = beforeRegainDistractingUsageInMins ?: 0
    val afterAll = afterRegainDailyUsageInMins ?: 0
    val afterDist = afterRegainDailyDistractingUsageInMins ?: 0
    val savedTotal = totalMinsSaved ?: 0
    val hasValid = totalMinsSaved != null &&
        beforeRegainDistractingUsageInMins != null &&
        afterRegainDailyUsageInMins != null &&
        afterRegainDailyDistractingUsageInMins != null &&
        before > 0
    return ImpactStats(
        beforeRegainDistractingMins = before,
        afterRegainDailyUsageMins = afterAll,
        afterRegainDailyDistractingMins = afterDist,
        timeSavedDailyMins = before - afterDist,
        totalHoursSaved = savedTotal / 60,
        hasData = hasValid,
    )
}

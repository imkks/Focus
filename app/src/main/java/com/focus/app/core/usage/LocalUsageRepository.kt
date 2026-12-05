package com.focus.app.core.usage

import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.UserAppCategoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-first Room + UsageStatsManager implementation of UsageRepository.
 */
@Singleton
class LocalUsageRepository @Inject constructor(
    private val usageDao: UsageDao,
    private val phoneUnlockDao: PhoneUnlockDao,
    private val seedImporter: SeedImporter,
    private val usageSyncManager: UsageSyncManager,
    private val calculationEngine: UsageCalculationEngine,
) : UsageRepository {

    override fun observeTodaySummary(): Flow<UsageCategorySummary> {
        return usageDao.observeResolvedTodayUsage().map { rows ->
            calculationEngine.computeCategorySummary(rows)
        }
    }

    override fun observeRangeSummary(days: Int): Flow<UsageCategorySummary> {
        if (days <= 1) return observeTodaySummary()
        return usageDao.observeResolvedTodayUsage().map { todayRows ->
            val now = System.currentTimeMillis()
            val todayStart = usageSyncManager.startOfDayMillis(now)
            val rangeStart = todayStart - (days - 1).coerceAtLeast(1) * 86_400_000L
            val pastRows = usageDao.getResolvedUsageForTimestampRange(rangeStart, todayStart - 1L)
            val combinedByApp = linkedMapOf<String, com.focus.app.core.database.dao.ResolvedAppUsageRow>()
            for (row in pastRows) {
                val prev = combinedByApp[row.appId]
                combinedByApp[row.appId] = if (prev == null) row else prev.copy(
                    usageInMillis = prev.usageInMillis + row.usageInMillis,
                    pmUsageInMillis = prev.pmUsageInMillis + row.pmUsageInMillis,
                )
            }
            for (row in todayRows) {
                val prev = combinedByApp[row.appId]
                combinedByApp[row.appId] = if (prev == null) row else prev.copy(
                    usageInMillis = prev.usageInMillis + row.usageInMillis,
                    pmUsageInMillis = prev.pmUsageInMillis + row.pmUsageInMillis,
                )
            }
            calculationEngine.computeCategorySummary(combinedByApp.values.toList())
        }
    }

    override suspend fun getWeeklyComparison(): WeeklyUsageComparison {
        val now = System.currentTimeMillis()
        val todayStart = usageSyncManager.startOfDayMillis(now)
        val thisWeekStart = todayStart - 6 * 86_400_000L
        val prevWeekStart = todayStart - 13 * 86_400_000L
        val prevWeekEnd = thisWeekStart - 1L

        val todayRows = usageDao.getResolvedTodayUsage()
        val thisWeekPast = usageDao.getResolvedUsageForTimestampRange(thisWeekStart, todayStart - 1L)
        val prevWeekRows = usageDao.getResolvedUsageForTimestampRange(prevWeekStart, prevWeekEnd)

        val thisMap = linkedMapOf<String, com.focus.app.core.database.dao.ResolvedAppUsageRow>()
        for (row in thisWeekPast + todayRows) {
            val prev = thisMap[row.appId]
            thisMap[row.appId] = if (prev == null) row else prev.copy(
                usageInMillis = prev.usageInMillis + row.usageInMillis,
                pmUsageInMillis = prev.pmUsageInMillis + row.pmUsageInMillis,
            )
        }
        val thisSummary = calculationEngine.computeCategorySummary(thisMap.values.toList())
        val prevSummary = calculationEngine.computeCategorySummary(prevWeekRows)

        val deltaPct = if (prevSummary.totalUsageMillis > 0L) {
            (((thisSummary.totalUsageMillis - prevSummary.totalUsageMillis) * 100.0) / prevSummary.totalUsageMillis).toInt()
        } else {
            0
        }
        return WeeklyUsageComparison(
            thisWeekTotalMs = thisSummary.totalUsageMillis,
            prevWeekTotalMs = prevSummary.totalUsageMillis,
            thisWeekDistractingMs = thisSummary.distractingUsageMillis,
            prevWeekDistractingMs = prevSummary.distractingUsageMillis,
            deltaPercent = deltaPct,
            topDistractingApp = thisSummary.items.firstOrNull { it.category == AppCategory.DISTRACTING },
            topProductiveApp = thisSummary.items.firstOrNull { it.category == AppCategory.PRODUCTIVE },
        )
    }

    override fun observeTodayUnlockCount(): Flow<Int> {
        val now = System.currentTimeMillis()
        val start = usageSyncManager.startOfDayMillis(now)
        val end = usageSyncManager.endOfDayMillis(now)
        return phoneUnlockDao.observeUnlockCountBetween(start, end)
    }

    override fun observeImpactStats(): Flow<ImpactStats> {
        return usageDao.observeBeforeAfterImpactStats().map { it.toImpactStats() }
    }

    override suspend fun setUserAppCategory(appId: String, category: AppCategory) {
        usageDao.upsertUserCategory(
            UserAppCategoryEntity(
                appId = appId,
                userCategory = category.raw,
            ),
        )
    }

    override suspend fun refreshAll(forceRefresh: Boolean) {
        seedImporter.ensureSeededAndRefreshInstalledApps()
        usageSyncManager.refreshTodayUsage(forceRefresh = forceRefresh)
        usageSyncManager.savePastDaysUsage()
    }
}

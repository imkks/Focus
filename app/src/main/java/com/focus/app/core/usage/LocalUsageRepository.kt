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

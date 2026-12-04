package com.focus.app.core.limits

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.usage.UsageSyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class LocalLimitRepository @Inject constructor(
    private val appLimitDao: AppLimitDao,
    private val usageDao: UsageDao,
    private val appLimitEngine: AppLimitEngine,
    private val usageSyncManager: UsageSyncManager,
) : LimitRepository {

    override fun observeLimitsWithUsage(): Flow<List<AppLimitWithUsage>> {
        return combine(
            appLimitDao.observeAll(),
            usageDao.observeResolvedTodayUsage(),
            usageDao.observeInstalledApps(),
        ) { limits, todayRows, installedApps ->
            val usageByApp = todayRows.associateBy { it.appId }
            val namesByApp = installedApps.associate { it.appId to it.appName }
            limits.map { limit ->
                val usageMs = usageByApp[limit.appId]?.usageInMillis ?: 0L
                val appName = namesByApp[limit.appId] ?: limit.appId
                AppLimitWithUsage(
                    limit = limit,
                    appName = appName,
                    todayUsageMs = usageMs,
                    euLeftToday = max(0, limit.euTotal - limit.euToday),
                )
            }
        }
    }

    override suspend fun getLimit(appId: String): AppLimitEntity? = appLimitDao.getByAppId(appId)

    override suspend fun saveLimit(
        appId: String,
        limitMins: Int,
        difficulty: AppLimitDifficulty,
        strictMode: Boolean,
    ) {
        val now = System.currentTimeMillis()
        val nextMidnight = usageSyncManager.endOfDayMillis(now) + 1L
        val existing = appLimitDao.getByAppId(appId)
        val euTotal = appLimitEngine.computeEuTotal(limitMins)
        val entity = (existing ?: AppLimitEntity(
            appId = appId,
            appLimitMins = limitMins,
            enabled = true,
            difficulty = difficulty.raw,
            streakStartTimestamp = now,
            createdAt = now,
            euTotal = euTotal,
            euTodayResetExpiry = nextMidnight,
            isStrictModeEnabled = strictMode,
        )).copy(
            appLimitMins = limitMins,
            enabled = true,
            difficulty = difficulty.raw,
            euTotal = euTotal,
            isStrictModeEnabled = strictMode,
            strictModeExpiryTime = if (strictMode) null else existing?.strictModeExpiryTime,
            pauseExpiryTime = if (strictMode) null else existing?.pauseExpiryTime,
            snoozeExpiryTime = null,
        )
        appLimitDao.upsert(entity)
    }

    override suspend fun getSuggestedLimitMins(appId: String): Int {
        val sinceTs = System.currentTimeMillis() - 7 * FocusDefaults.MILLIS_IN_DAY
        val pastRows = usageDao.getRecentUsageForApp(appId, sinceTs)
        val todayUsageMs = usageDao.getTodayUsage().firstOrNull { it.appId == appId }?.usageInMillis
        return appLimitEngine.computeSuggestedLimitMins(
            pastDaysUsageMs = pastRows.map { it.usageInMillis },
            todayUsageMs = todayUsageMs,
        )
    }

    override suspend fun togglePaused(appId: String, pauseDurationMs: Long?) {
        val now = System.currentTimeMillis()
        val expiry = pauseDurationMs?.let { now + it }
        appLimitDao.setPauseExpiry(appId, expiry, resetStreak = false, now = now)
    }

    override suspend fun deleteLimit(appId: String) {
        appLimitDao.deleteByAppId(appId)
    }

    override suspend fun applySnooze(appId: String, minutes: Int) {
        val now = System.currentTimeMillis()
        appLimitDao.applySnooze(appId, now = now, selectedTimeMs = minutes * 60_000L)
    }

    override suspend fun useEmergencyUse(appId: String) {
        appLimitDao.useEmergencyUse(appId, now = System.currentTimeMillis())
    }

    override suspend fun applyIgnoreLimit(appId: String) {
        val now = System.currentTimeMillis()
        val endOfDay = usageSyncManager.endOfDayMillis(now)
        val tomorrowMidnight = endOfDay + 1L
        appLimitDao.applyIgnoreLimit(
            appId = appId,
            endOfDay = endOfDay,
            tomorrowMidnight = tomorrowMidnight,
            now = now,
        )
    }

    override suspend fun applyOneMoreMin(appId: String) {
        appLimitDao.applyOneMoreMin(appId, now = System.currentTimeMillis())
    }
}

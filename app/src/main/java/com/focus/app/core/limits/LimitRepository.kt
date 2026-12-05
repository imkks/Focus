package com.focus.app.core.limits

import com.focus.app.core.database.entity.AppLimitEntity
import kotlinx.coroutines.flow.Flow

data class AppLimitWithUsage(
    val limit: AppLimitEntity,
    val appName: String,
    val todayUsageMs: Long,
    val euLeftToday: Int,
)

interface LimitRepository {
    fun observeLimitsWithUsage(): Flow<List<AppLimitWithUsage>>
    suspend fun getLimit(appId: String): AppLimitEntity?
    suspend fun saveLimit(
        appId: String,
        limitMins: Int,
        difficulty: AppLimitDifficulty,
        strictMode: Boolean,
        strictDurationDays: Int? = null,
    )
    suspend fun enableStrictMode(appId: String, strictDurationDays: Int?)
    suspend fun getSuggestedLimitMins(appId: String): Int
    suspend fun togglePaused(appId: String, pauseDurationMs: Long?)
    suspend fun deleteLimit(appId: String): Boolean
    suspend fun applySnooze(appId: String, minutes: Int)
    suspend fun useEmergencyUse(appId: String)
    suspend fun applyIgnoreLimit(appId: String)
    suspend fun applyOneMoreMin(appId: String)
}

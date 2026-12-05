package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.focus.app.core.database.entity.AppUsageEntity
import com.focus.app.core.database.entity.AppUsageTodayEntity
import com.focus.app.core.database.entity.BeforeRegainUsageEntity
import com.focus.app.core.database.entity.DistractingAppEntity
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import com.focus.app.core.database.entity.RegainAppCategoryEntity
import com.focus.app.core.database.entity.UserAppCategoryEntity
import com.focus.app.core.database.entity.UserTotalUsageEntity
import kotlinx.coroutines.flow.Flow

data class ResolvedAppUsageRow(
    val appId: String,
    val appName: String,
    val usageInMillis: Long,
    val pmUsageInMillis: Long,
    val category: String,
)

data class PreRegainAverageRow(
    val averageUsage: Double?,
    val daysConsidered: Int,
)

data class BeforeAfterImpactRow(
    val beforeRegainDistractingUsageInMins: Int?,
    val afterRegainDailyUsageInMins: Int?,
    val afterRegainDailyDistractingUsageInMins: Int?,
    val totalMinsSaved: Int?,
    val avgTotalMinsSaved: Int?,
)

@Dao
interface UsageDao {

    // --- EventData ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<EventDataEntity>)

    @Query("SELECT MAX(usage_timestamp) FROM EventData WHERE event_type IN (1, 2)")
    suspend fun getMaxResumeOrPauseTimestamp(): Long?

    @Query("DELETE FROM EventData WHERE usage_timestamp < :cutoff")
    suspend fun deleteEventsOlderThan(cutoff: Long)

    @Query("DELETE FROM EventData WHERE usage_timestamp >= :startTs")
    suspend fun deleteEventsSince(startTs: Long)

    @Query("DELETE FROM EventData WHERE usage_timestamp >= :startTs AND app_id NOT IN (:excludedAppIds)")
    suspend fun deleteEventsSinceExcluding(startTs: Long, excludedAppIds: List<String>)

    @Query(
        """
        SELECT * FROM EventData
        WHERE usage_timestamp >= :startTime
          AND usage_timestamp <= :endTime
          AND event_type IN (1, 2)
          AND app_id != :homePkg
          AND class_name NOT IN ('android.service.dreams.DreamActivity')
        ORDER BY usage_timestamp ASC, id ASC
        """,
    )
    suspend fun getEventsForWindow(
        startTime: Long,
        endTime: Long,
        homePkg: String,
    ): List<EventDataEntity>

    @Query(
        """
        SELECT * FROM EventData
        WHERE usage_timestamp < :beforeTs AND event_type IN (1, 2)
        ORDER BY usage_timestamp DESC, id DESC
        LIMIT :limit
        """,
    )
    suspend fun getPrevEvents(beforeTs: Long, limit: Int): List<EventDataEntity>

    @Query(
        """
        SELECT * FROM EventData
        WHERE usage_timestamp > :afterTs AND event_type IN (1, 2)
        ORDER BY usage_timestamp ASC, id ASC
        LIMIT :limit
        """,
    )
    suspend fun getNextEvents(afterTs: Long, limit: Int): List<EventDataEntity>

    // --- AppUsage ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppUsage(rows: List<AppUsageEntity>)

    @Query(
        """
        SELECT a.app_id AS appId,
               COALESCE(i.app_name, a.app_id) AS appName,
               a.usage_in_millis AS usageInMillis,
               a.pm_usage_in_millis AS pmUsageInMillis,
               COALESCE(uac.user_category, rac.regain_category, 'non_distracting') AS category
        FROM AppUsage a
        INNER JOIN (
            SELECT app_id, usage_date, MIN(created_at) AS min_created_at
            FROM AppUsage
            WHERE usage_date = :date
            GROUP BY app_id, usage_date
        ) d ON a.app_id = d.app_id AND a.usage_date = d.usage_date AND a.created_at = d.min_created_at
        LEFT JOIN installed_apps_meta i ON a.app_id = i.app_id
        LEFT JOIN UserAppCategory uac ON a.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON a.app_id = rac.app_id
        ORDER BY a.usage_in_millis DESC
        """,
    )
    suspend fun getResolvedUsageForDate(date: String): List<ResolvedAppUsageRow>

    @Query("SELECT * FROM AppUsage WHERE usage_timestamp >= :startTs AND usage_timestamp <= :endTs")
    suspend fun getAppUsageForRange(startTs: Long, endTs: Long): List<AppUsageEntity>

    @Query("SELECT * FROM AppUsage WHERE app_id = :appId AND usage_timestamp >= :sinceTs ORDER BY usage_timestamp DESC")
    suspend fun getRecentUsageForApp(appId: String, sinceTs: Long): List<AppUsageEntity>

    @Query("SELECT MAX(usage_timestamp) FROM AppUsage")
    suspend fun getLastSavedUsageTimestamp(): Long?

    @Query(
        """
        SELECT AVG(usage_in_millis) AS averageUsage,
               COUNT(DISTINCT usage_date) AS daysConsidered
        FROM AppUsage
        WHERE app_id = :appId AND usage_timestamp BETWEEN :startTs AND :endTs
        LIMIT 1
        """,
    )
    suspend fun getPreRegainAverage(appId: String, startTs: Long, endTs: Long): PreRegainAverageRow?

    // --- AppUsageToday ---

    @Query("SELECT * FROM app_usage_today")
    suspend fun getTodayUsage(): List<AppUsageTodayEntity>

    @Query("SELECT MAX(last_updated_at) FROM app_usage_today")
    suspend fun getTodayLastUpdatedAt(): Long?

    @Query("DELETE FROM app_usage_today")
    suspend fun clearTodayUsage()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTodayUsage(rows: List<AppUsageTodayEntity>)

    @Transaction
    suspend fun replaceTodayUsage(rows: List<AppUsageTodayEntity>) {
        clearTodayUsage()
        if (rows.isNotEmpty()) {
            insertTodayUsage(rows)
        }
    }

    @Query(
        """
        SELECT t.app_id AS appId,
               COALESCE(i.app_name, t.app_id) AS appName,
               t.usage_in_millis AS usageInMillis,
               t.pm_usage_in_millis AS pmUsageInMillis,
               COALESCE(uac.user_category, rac.regain_category, 'non_distracting') AS category
        FROM app_usage_today t
        LEFT JOIN installed_apps_meta i ON t.app_id = i.app_id
        LEFT JOIN UserAppCategory uac ON t.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON t.app_id = rac.app_id
        ORDER BY t.usage_in_millis DESC
        """,
    )
    fun observeResolvedTodayUsage(): Flow<List<ResolvedAppUsageRow>>

    @Query(
        """
        SELECT t.app_id AS appId,
               COALESCE(i.app_name, t.app_id) AS appName,
               t.usage_in_millis AS usageInMillis,
               t.pm_usage_in_millis AS pmUsageInMillis,
               COALESCE(uac.user_category, rac.regain_category, 'non_distracting') AS category
        FROM app_usage_today t
        LEFT JOIN installed_apps_meta i ON t.app_id = i.app_id
        LEFT JOIN UserAppCategory uac ON t.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON t.app_id = rac.app_id
        ORDER BY t.usage_in_millis DESC
        """,
    )
    suspend fun getResolvedTodayUsage(): List<ResolvedAppUsageRow>

    // --- Installed Apps & Categories ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstalledApps(apps: List<InstalledAppMetaEntity>)

    @Query("SELECT * FROM installed_apps_meta WHERE is_installed = 1 ORDER BY app_name ASC")
    suspend fun getAllInstalledApps(): List<InstalledAppMetaEntity>

    @Query("SELECT * FROM installed_apps_meta WHERE is_installed = 1 ORDER BY app_name ASC")
    fun observeInstalledApps(): Flow<List<InstalledAppMetaEntity>>

    @Query("SELECT app_id FROM installed_apps_meta WHERE modified_at >= :sinceTs")
    suspend fun getModifiedAppIdsSince(sinceTs: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserCategory(entry: UserAppCategoryEntity)

    @Query("DELETE FROM UserAppCategory WHERE app_id = :appId")
    suspend fun deleteUserCategory(appId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegainCategories(entries: List<RegainAppCategoryEntity>)

    @Query("SELECT COUNT(*) FROM RegainAppCategory")
    suspend fun getRegainCategoryCount(): Int

    @Query(
        """
        SELECT iam.app_id
        FROM installed_apps_meta iam
        LEFT JOIN UserAppCategory uac ON iam.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON iam.app_id = rac.app_id
        WHERE iam.is_installed = 1
          AND COALESCE(uac.user_category, rac.regain_category, 'non_distracting') = 'distracting'
        """,
    )
    suspend fun getInstalledDistractingAppIds(): List<String>

    @Query(
        """
        SELECT iam.app_id
        FROM installed_apps_meta iam
        LEFT JOIN UserAppCategory uac ON iam.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON iam.app_id = rac.app_id
        WHERE iam.is_installed = 1
          AND COALESCE(uac.user_category, rac.regain_category, 'non_distracting') = 'productive'
        """,
    )
    suspend fun getInstalledProductiveAppIds(): List<String>

    @Query("SELECT MAX(usage_timestamp) FROM EventData WHERE app_id IN (:packages) AND event_type IN (1, 2)")
    suspend fun getLatestEventTimestampForPackages(packages: List<String>): Long?

    @Query(
        """
        SELECT a.app_id AS appId,
               COALESCE(i.app_name, a.app_id) AS appName,
               SUM(a.usage_in_millis) AS usageInMillis,
               SUM(a.pm_usage_in_millis) AS pmUsageInMillis,
               COALESCE(uac.user_category, rac.regain_category, 'non_distracting') AS category
        FROM (
            SELECT app_id, usage_date, usage_in_millis, pm_usage_in_millis, usage_timestamp
            FROM AppUsage a1
            WHERE usage_timestamp >= :startTs AND usage_timestamp <= :endTs
              AND created_at = (
                  SELECT MIN(a2.created_at) FROM AppUsage a2
                  WHERE a2.app_id = a1.app_id AND a2.usage_date = a1.usage_date
              )
        ) a
        LEFT JOIN installed_apps_meta i ON a.app_id = i.app_id
        LEFT JOIN UserAppCategory uac ON a.app_id = uac.app_id
        LEFT JOIN RegainAppCategory rac ON a.app_id = rac.app_id
        GROUP BY a.app_id
        ORDER BY usageInMillis DESC
        """,
    )
    suspend fun getResolvedUsageForTimestampRange(startTs: Long, endTs: Long): List<ResolvedAppUsageRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDistractingApps(apps: List<DistractingAppEntity>)

    @Query("SELECT app_id FROM distracting_apps")
    suspend fun getDistractingAppIds(): List<String>

    // --- Productive Mode Events ---

    @Query(
        """
        SELECT * FROM productive_mode_events
        WHERE app_id = :appId AND usage_timestamp >= :startTs AND usage_timestamp <= :endTs
        ORDER BY usage_timestamp ASC
        """,
    )
    suspend fun getPmEventsInRange(
        appId: String,
        startTs: Long,
        endTs: Long,
    ): List<ProductiveModeEventEntity>

    @Query(
        """
        SELECT * FROM productive_mode_events
        WHERE app_id = :appId
        ORDER BY usage_timestamp DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestPmEvent(appId: String): ProductiveModeEventEntity?

    // --- Before-Regain & Impact Banner ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBeforeRegainUsage(entries: List<BeforeRegainUsageEntity>)

    @Query("SELECT COUNT(*) FROM before_regain_usage")
    suspend fun getBeforeRegainCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserTotalUsage(entry: UserTotalUsageEntity)

    @Query("SELECT * FROM user_total_usage ORDER BY total_usage_date DESC")
    fun observeUserTotalUsageHistory(): Flow<List<UserTotalUsageEntity>>

    @Query(
        """
        WITH distracting_apps AS (
            SELECT iam.app_id FROM installed_apps_meta iam
            LEFT JOIN UserAppCategory uac ON iam.app_id = uac.app_id
            LEFT JOIN RegainAppCategory rac ON iam.app_id = rac.app_id
            WHERE COALESCE(uac.user_category, rac.regain_category, 'non_distracting') = 'distracting'
        ),
        pre_regain AS (
            SELECT COALESCE(SUM(bru.pre_regain_usage_in_mins), 0) AS total_pre_regain
            FROM before_regain_usage bru
            INNER JOIN distracting_apps da ON bru.app_id = da.app_id
            WHERE bru.pre_regain_usage_in_mins IS NOT NULL
        ),
        all_after_regain AS (
            SELECT AVG(utu.phone_total_usage_in_mins) AS avg_all_usage,
                   AVG(utu.phone_total_distracting_usage_in_mins) AS avg_distracting_usage
            FROM user_total_usage utu
        ),
        saved_stats AS (
            SELECT SUM(CASE WHEN u.phone_total_distracting_usage_in_mins < p.total_pre_regain
                            THEN p.total_pre_regain - u.phone_total_distracting_usage_in_mins ELSE 0 END) AS total_saved,
                   SUM(CASE WHEN u.phone_total_distracting_usage_in_mins < p.total_pre_regain
                            THEN 1 ELSE 0 END) AS num_days_saved
            FROM user_total_usage u CROSS JOIN pre_regain p
        )
        SELECT
            CAST(p.total_pre_regain AS INTEGER) AS beforeRegainDistractingUsageInMins,
            CAST(a.avg_all_usage AS INTEGER) AS afterRegainDailyUsageInMins,
            CAST(a.avg_distracting_usage AS INTEGER) AS afterRegainDailyDistractingUsageInMins,
            CAST(ss.total_saved AS INTEGER) AS totalMinsSaved,
            CAST(CASE WHEN ss.num_days_saved > 0 THEN ss.total_saved / ss.num_days_saved ELSE 0 END AS INTEGER) AS avgTotalMinsSaved
        FROM pre_regain p CROSS JOIN all_after_regain a CROSS JOIN saved_stats ss
        """,
    )
    fun observeBeforeAfterImpactStats(): Flow<BeforeAfterImpactRow?>

    @Query("SELECT * FROM user_total_usage")
    suspend fun getAllTotalUsage(): List<UserTotalUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTotalUsageList(entries: List<UserTotalUsageEntity>)

    @Query("SELECT * FROM before_regain_usage")
    suspend fun getAllBeforeRegainUsage(): List<BeforeRegainUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBeforeRegainUsageList(entries: List<BeforeRegainUsageEntity>)

    @Query("SELECT * FROM UserAppCategory")
    suspend fun getAllUserCategories(): List<UserAppCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserCategories(entries: List<UserAppCategoryEntity>)
}

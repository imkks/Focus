package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.database.entity.UserSelectedLauncherEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLimitDao {

    @Query("SELECT * FROM app_limit ORDER BY created_at DESC")
    fun observeAll(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limit")
    suspend fun getAll(): List<AppLimitEntity>

    @Query("SELECT * FROM app_limit WHERE app_id = :appId LIMIT 1")
    suspend fun getByAppId(appId: String): AppLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppLimitEntity)

    @Query("DELETE FROM app_limit WHERE app_id = :appId")
    suspend fun deleteByAppId(appId: String)

    @Query(
        """
        UPDATE app_limit
        SET eu_today = 0, eu_today_reset_expiry = :nextResetExpiry
        WHERE app_id = :appId
        """,
    )
    suspend fun resetEuToday(appId: String, nextResetExpiry: Long)

    @Query(
        """
        UPDATE app_limit
        SET eu_today = eu_today + 1,
            snooze_start_time = :now,
            snooze_selected_time_ms = 300000,
            snooze_expiry_time = NULL
        WHERE app_id = :appId
        """,
    )
    suspend fun useEmergencyUse(appId: String, now: Long)

    @Query(
        """
        UPDATE app_limit
        SET snooze_start_time = :now,
            snooze_selected_time_ms = :selectedTimeMs,
            snooze_expiry_time = NULL
        WHERE app_id = :appId
        """,
    )
    suspend fun applySnooze(appId: String, now: Long, selectedTimeMs: Long)

    @Query("UPDATE app_limit SET snooze_expiry_time = :expiryTime WHERE app_id = :appId")
    suspend fun updateSnoozeExpiry(appId: String, expiryTime: Long)

    @Query(
        """
        UPDATE app_limit
        SET ignore_limit_expiry_time = :endOfDay,
            streak_start_timestamp = :tomorrowMidnight,
            snooze_start_time = :now,
            snooze_selected_time_ms = 600000,
            snooze_expiry_time = NULL
        WHERE app_id = :appId
        """,
    )
    suspend fun applyIgnoreLimit(
        appId: String,
        endOfDay: Long,
        tomorrowMidnight: Long,
        now: Long,
    )

    @Query(
        """
        UPDATE app_limit
        SET one_more_min_start_time = :now,
            snooze_start_time = :now,
            snooze_selected_time_ms = 60000,
            snooze_expiry_time = NULL
        WHERE app_id = :appId
        """,
    )
    suspend fun applyOneMoreMin(appId: String, now: Long)

    @Query(
        """
        UPDATE app_limit
        SET pause_expiry_time = :pauseExpiryTime,
            streak_start_timestamp = CASE WHEN :resetStreak = 1 THEN :now ELSE streak_start_timestamp END
        WHERE app_id = :appId
        """,
    )
    suspend fun setPauseExpiry(appId: String, pauseExpiryTime: Long?, resetStreak: Boolean, now: Long)

    @Query(
        """
        UPDATE app_limit
        SET is_strict_mode_enabled = 1,
            strict_mode_expiry_time = :expiryTime,
            enabled = 1,
            pause_expiry_time = NULL,
            snooze_start_time = NULL,
            snooze_selected_time_ms = NULL,
            snooze_expiry_time = NULL,
            ignore_limit_expiry_time = NULL
        WHERE app_id = :appId
        """,
    )
    suspend fun enableStrictMode(appId: String, expiryTime: Long?)

    @Query(
        """
        UPDATE app_limit
        SET snooze_start_time = NULL,
            snooze_selected_time_ms = NULL,
            snooze_expiry_time = NULL,
            one_more_min_start_time = NULL
        """,
    )
    suspend fun clearAllSnoozes()

    @Query("SELECT * FROM user_selected_launcher LIMIT 1")
    suspend fun getSelectedLauncher(): UserSelectedLauncherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSelectedLauncher(entity: UserSelectedLauncherEntity)
}

package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusScheduleDayWiseEntity
import com.focus.app.core.database.entity.FocusScheduleDeleteEntryEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionAppUsageEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FocusTimerSessionStatsEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.database.entity.MusicFileLastPlayedEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {

    // --- Tags ---

    @Query("SELECT * FROM ft_user_tag WHERE is_deleted = 0 ORDER BY id ASC")
    fun observeTags(): Flow<List<FtUserTagEntity>>

    @Query("SELECT * FROM ft_user_tag WHERE is_deleted = 0 ORDER BY id ASC")
    suspend fun getTags(): List<FtUserTagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: FtUserTagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun upsertDefaultTags(tags: List<FtUserTagEntity>)

    // --- Config ---

    @Query("SELECT * FROM focus_timer_config WHERE id = 1 LIMIT 1")
    fun observeConfig(): Flow<FocusTimerConfigEntity?>

    @Query("SELECT * FROM focus_timer_config WHERE id = 1 LIMIT 1")
    suspend fun getConfig(): FocusTimerConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: FocusTimerConfigEntity)

    // --- Sessions & Events ---

    @Query("SELECT * FROM focus_timer_session WHERE status = 'ACTIVE' ORDER BY id DESC LIMIT 1")
    fun observeActiveSession(): Flow<FocusTimerSessionEntity?>

    @Query("SELECT * FROM focus_timer_session WHERE status = 'ACTIVE' ORDER BY id DESC LIMIT 1")
    suspend fun getActiveSession(): FocusTimerSessionEntity?

    @Query("SELECT * FROM focus_timer_session WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): FocusTimerSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusTimerSessionEntity): Long

    @Update
    suspend fun updateSession(session: FocusTimerSessionEntity)

    @Query("SELECT * FROM focus_timer_session WHERE status != 'DELETED' ORDER BY start_time DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 20): Flow<List<FocusTimerSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: FocusTimerEventEntity): Long

    @Query("SELECT * FROM focus_timer_events WHERE session_id = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getEventsForSession(sessionId: Long): List<FocusTimerEventEntity>

    @Query("SELECT * FROM focus_timer_events WHERE session_id = :sessionId ORDER BY timestamp ASC, id ASC")
    fun observeEventsForSession(sessionId: Long): Flow<List<FocusTimerEventEntity>>

    // --- Allowed Apps & Restrictions ---

    @Query("SELECT * FROM focus_timer_allowed_apps")
    fun observeAllowedApps(): Flow<List<FocusTimerAllowedAppEntity>>

    @Query("SELECT * FROM focus_timer_allowed_apps")
    suspend fun getAllowedApps(): List<FocusTimerAllowedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedApp(entry: FocusTimerAllowedAppEntity)

    @Query("SELECT * FROM focus_timer_app_restrictions")
    fun observeRestrictions(): Flow<List<FocusTimerAppRestrictionEntity>>

    @Query("SELECT * FROM focus_timer_app_restrictions WHERE app_id = :appId AND is_enabled = 1")
    suspend fun getRestrictionsForApp(appId: String): List<FocusTimerAppRestrictionEntity>

    @Query("SELECT * FROM focus_timer_app_restrictions WHERE is_enabled = 1")
    suspend fun getAllEnabledRestrictions(): List<FocusTimerAppRestrictionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestriction(entry: FocusTimerAppRestrictionEntity)

    // --- Stats & App Usage ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionStats(stats: List<FocusTimerSessionStatsEntity>)

    @Query("DELETE FROM focus_timer_session_stats WHERE session_id = :sessionId")
    suspend fun deleteSessionStatsForSession(sessionId: Long)

    @Query("UPDATE focus_timer_session SET notes = :notes WHERE id = :sessionId")
    suspend fun updateSessionNotes(sessionId: Long, notes: String)

    @Query("SELECT * FROM focus_timer_session_stats WHERE date_key = :dateKey")
    suspend fun getStatsForDate(dateKey: String): List<FocusTimerSessionStatsEntity>

    @Query("SELECT COALESCE(SUM(net_focus_ms), 0) FROM focus_timer_session_stats WHERE date_key = :dateKey")
    suspend fun getTotalNetFocusForDate(dateKey: String): Long

    @Query("SELECT COALESCE(SUM(net_focus_ms), 0) FROM focus_timer_session_stats WHERE date_key = :dateKey")
    fun observeTotalNetFocusForDate(dateKey: String): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionAppUsages(usages: List<FocusTimerSessionAppUsageEntity>)

    @Query("DELETE FROM focus_timer_session_app_usage WHERE session_id = :sessionId")
    suspend fun deleteSessionAppUsageForSession(sessionId: Long)

    @Query("SELECT * FROM focus_timer_session_app_usage WHERE session_id = :sessionId ORDER BY usage_ms DESC")
    suspend fun getSessionAppUsages(sessionId: Long): List<FocusTimerSessionAppUsageEntity>

    // --- Music ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMusicLastPlayed(entry: MusicFileLastPlayedEntity)

    @Query("SELECT * FROM music_file_last_played ORDER BY last_played_at DESC LIMIT 1")
    suspend fun getLastPlayedMusic(): MusicFileLastPlayedEntity?

    // --- Schedules ---

    @Query("SELECT * FROM focus_schedule_config WHERE config_status != 'DELETED' ORDER BY start_minutes_of_day ASC, id DESC")
    fun observeActiveSchedules(): Flow<List<FocusScheduleConfigEntity>>

    @Query("SELECT * FROM focus_schedule_config WHERE config_status = 'ACTIVE' ORDER BY start_minutes_of_day ASC")
    suspend fun getActiveSchedules(): List<FocusScheduleConfigEntity>

    @Query("SELECT * FROM focus_schedule_config WHERE id = :id LIMIT 1")
    suspend fun getScheduleById(id: Long): FocusScheduleConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: FocusScheduleConfigEntity): Long

    @Update
    suspend fun updateSchedule(schedule: FocusScheduleConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleDayWise(entry: FocusScheduleDayWiseEntity): Long

    @Query("SELECT * FROM focus_schedule_day_wise WHERE schedule_id = :scheduleId AND date_key = :dateKey LIMIT 1")
    suspend fun getScheduleDayWise(scheduleId: Long, dateKey: String): FocusScheduleDayWiseEntity?

    @Update
    suspend fun updateScheduleDayWise(entry: FocusScheduleDayWiseEntity)

    @Query("SELECT * FROM focus_schedule_delete_entries WHERE schedule_id = :scheduleId")
    suspend fun getDeletedEntriesForSchedule(scheduleId: Long): List<FocusScheduleDeleteEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeleteEntry(entry: FocusScheduleDeleteEntryEntity)

    @Query("SELECT * FROM focus_timer_session")
    suspend fun getAllSessions(): List<FocusTimerSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<FocusTimerSessionEntity>)

    @Query("SELECT * FROM focus_timer_events")
    suspend fun getAllEvents(): List<FocusTimerEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<FocusTimerEventEntity>)

    @Query("SELECT * FROM focus_timer_session_stats")
    suspend fun getAllSessionStats(): List<FocusTimerSessionStatsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionStatsList(stats: List<FocusTimerSessionStatsEntity>)
}

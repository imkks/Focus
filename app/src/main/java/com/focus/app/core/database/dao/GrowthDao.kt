package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import com.focus.app.core.database.entity.StudyStampEntity
import kotlinx.coroutines.flow.Flow

data class CompletedSessionDayRow(
    val dateKey: String,
    val dayStartMs: Long,
    val netFocusMs: Long,
    val sessionId: Long,
)

@Dao
interface GrowthDao {

    // --- Daily Study Goal ---

    @Query(
        """
        SELECT * FROM daily_study_goal
        WHERE epoch_day BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epoch_day ASC
        """,
    )
    fun observeGoalsInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyStudyGoalEntity>>

    @Query(
        """
        SELECT * FROM daily_study_goal
        WHERE epoch_day BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epoch_day ASC
        """,
    )
    suspend fun getGoalsInRange(startEpochDay: Long, endEpochDay: Long): List<DailyStudyGoalEntity>

    @Query("SELECT * FROM daily_study_goal WHERE epoch_day = :epochDay LIMIT 1")
    suspend fun getGoalForDay(epochDay: Long): DailyStudyGoalEntity?

    @Query("SELECT MAX(epoch_day) FROM daily_study_goal")
    suspend fun getMaxGoalEpochDay(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(entity: DailyStudyGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(entities: List<DailyStudyGoalEntity>)

    // --- Completed Focus Session Stats (for Streak Engine) ---

    @Query(
        """
        SELECT st.date_key AS dateKey,
               st.day_start_ms AS dayStartMs,
               st.net_focus_ms AS netFocusMs,
               st.session_id AS sessionId
        FROM focus_timer_session_stats st
        INNER JOIN focus_timer_session s ON s.id = st.session_id
        WHERE s.status NOT IN ('ACTIVE', 'DELETED')
        ORDER BY st.day_start_ms ASC
        """,
    )
    fun observeCompletedDailySessionStats(): Flow<List<CompletedSessionDayRow>>

    @Query(
        """
        SELECT st.date_key AS dateKey,
               st.day_start_ms AS dayStartMs,
               st.net_focus_ms AS netFocusMs,
               st.session_id AS sessionId
        FROM focus_timer_session_stats st
        INNER JOIN focus_timer_session s ON s.id = st.session_id
        WHERE s.status NOT IN ('ACTIVE', 'DELETED')
        ORDER BY st.day_start_ms ASC
        """,
    )
    suspend fun getCompletedDailySessionStats(): List<CompletedSessionDayRow>

    // --- Study Stamps ---

    @Query("SELECT * FROM study_stamp WHERE deleted_at IS NULL ORDER BY created_at DESC")
    fun observeActiveStamps(): Flow<List<StudyStampEntity>>

    @Query("SELECT * FROM study_stamp WHERE deleted_at IS NULL ORDER BY created_at DESC")
    suspend fun getAllActiveStamps(): List<StudyStampEntity>

    @Query("SELECT * FROM study_stamp WHERE epoch_day = :epochDay AND deleted_at IS NULL ORDER BY created_at DESC")
    suspend fun getActiveStampsForDay(epochDay: Long): List<StudyStampEntity>

    @Query("SELECT * FROM study_stamp WHERE id = :id LIMIT 1")
    suspend fun getStampById(id: String): StudyStampEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStamp(entity: StudyStampEntity)

    @Query("UPDATE study_stamp SET deleted_at = :deletedAt, updated_at = :deletedAt WHERE id = :id")
    suspend fun softDeleteStamp(id: String, deletedAt: Long)
}

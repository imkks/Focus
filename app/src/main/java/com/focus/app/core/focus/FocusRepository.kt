package com.focus.app.core.focus

import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.monitor.ActiveFocusSessionSnapshot
import kotlinx.coroutines.flow.Flow

interface FocusRepository {
    suspend fun ensureInitialized()

    fun observeConfig(): Flow<FocusTimerConfigEntity?>
    fun observeTags(): Flow<List<FtUserTagEntity>>
    fun observeActiveSession(): Flow<FocusTimerSessionEntity?>
    fun observeEventsForSession(sessionId: Long): Flow<List<FocusTimerEventEntity>>
    fun observeRecentSessions(limit: Int = 20): Flow<List<FocusTimerSessionEntity>>
    fun observeTodayNetFocusMs(): Flow<Long>
    fun observeAllowedApps(): Flow<List<FocusTimerAllowedAppEntity>>
    fun observeRestrictions(): Flow<List<FocusTimerAppRestrictionEntity>>
    fun observeSchedules(): Flow<List<FocusScheduleConfigEntity>>

    suspend fun getConfig(): FocusTimerConfigEntity
    suspend fun updateConfig(transform: (FocusTimerConfigEntity) -> FocusTimerConfigEntity)
    suspend fun addTag(name: String, colorHex: String = "#4CAF50"): Long

    suspend fun getMusicCatalog(): List<MusicTrack>
    suspend fun markMusicPlayed(musicId: String)

    suspend fun setAppAccessControl(appId: String, control: AppAccessControl)
    suspend fun setAppRestriction(appId: String, type: AppRestrictionType, enabled: Boolean)

    suspend fun getActiveSession(): FocusTimerSessionEntity?
    suspend fun getSchedule(scheduleId: Long): FocusScheduleConfigEntity?
    suspend fun getEventsForSession(sessionId: Long): List<FocusTimerEventEntity>
    suspend fun getActiveFocusSessionSnapshot(nowMs: Long = System.currentTimeMillis()): ActiveFocusSessionSnapshot

    suspend fun startSessionFromConfig(scheduleId: Long? = null, overrideDurationMs: Long? = null): FocusTimerSessionEntity
    suspend fun pauseSession(sessionId: Long)
    suspend fun resumeSession(sessionId: Long)
    suspend fun startBreak(sessionId: Long, isLongBreak: Boolean)
    suspend fun endBreak(sessionId: Long)
    suspend fun handlePhaseAlarmTransition(sessionId: Long): String?
    suspend fun checkAndAutoPauseForInactivity(sessionId: Long): Boolean
    suspend fun endSession(sessionId: Long, markDeleted: Boolean = false): AfterSessionResult?
    suspend fun discardCompletedSession(sessionId: Long)
    suspend fun saveSessionNotes(sessionId: Long, notes: String)
    suspend fun endActiveSessionOnClockTamper(): Boolean

    suspend fun saveSchedule(schedule: FocusScheduleConfigEntity): Long
    suspend fun toggleScheduleEnabled(scheduleId: Long, enabled: Boolean)
    suspend fun deleteSchedule(scheduleId: Long)
    suspend fun skipScheduleDate(scheduleId: Long, dateKey: String)
}

package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ft_user_tag",
    indices = [Index(value = ["tag_name"], unique = true)],
)
data class FtUserTagEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "tag_name")
    val tagName: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "focus_timer_session")
data class FocusTimerSessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "tag_id")
    val tagId: Long,
    @ColumnInfo(name = "mode")
    val mode: String, // TIMER / STOPWATCH / POMODORO
    @ColumnInfo(name = "status")
    val status: String, // ACTIVE / COMPLETED / SAVED / DELETED
    @ColumnInfo(name = "start_time")
    val startTime: Long,
    @ColumnInfo(name = "end_time")
    val endTime: Long? = null,
    @ColumnInfo(name = "expected_end_time")
    val expectedEndTime: Long? = null,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "break_duration_ms")
    val breakDurationMs: Long,
    @ColumnInfo(name = "long_break_duration_ms")
    val longBreakDurationMs: Long,
    @ColumnInfo(name = "breaks_allowed")
    val breaksAllowed: Int,
    @ColumnInfo(name = "pomodoro_rounds_per_cycle")
    val pomodoroRoundsPerCycle: Int,
    @ColumnInfo(name = "is_strict_mode")
    val isStrictMode: Boolean = false,
    @ColumnInfo(name = "is_launcher_blocked")
    val isLauncherBlocked: Boolean = false,
    @ColumnInfo(name = "is_uninstall_blocked")
    val isUninstallBlocked: Boolean = false,
    @ColumnInfo(name = "is_notifications_blocked")
    val isNotificationsBlocked: Boolean = false,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long? = null,
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_timer_events",
    indices = [Index(value = ["session_id"])],
)
data class FocusTimerEventEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "event_type")
    val eventType: Int, // 1=RESUME, 2=PAUSE, 3=SHORT_BREAK, 4=LONG_BREAK
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0L,
)

@Entity(tableName = "focus_timer_config")
data class FocusTimerConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,
    @ColumnInfo(name = "default_mode")
    val defaultMode: String = "TIMER",
    @ColumnInfo(name = "timer_duration_ms")
    val timerDurationMs: Long = 1_500_000L,
    @ColumnInfo(name = "break_duration_ms")
    val breakDurationMs: Long = 300_000L,
    @ColumnInfo(name = "long_break_duration_ms")
    val longBreakDurationMs: Long = 600_000L,
    @ColumnInfo(name = "breaks_allowed")
    val breaksAllowed: Int = 1,
    @ColumnInfo(name = "pomodoro_rounds_per_cycle")
    val pomodoroRoundsPerCycle: Int = 3,
    @ColumnInfo(name = "stopwatch_break_duration_ms")
    val stopwatchBreakDurationMs: Long = 300_000L,
    @ColumnInfo(name = "stopwatch_breaks_allowed")
    val stopwatchBreaksAllowed: Int = 1,
    @ColumnInfo(name = "pomodoro_focus_duration_ms")
    val pomodoroFocusDurationMs: Long = 1_500_000L,
    @ColumnInfo(name = "sanctuary_theme_id")
    val sanctuaryThemeId: String = "nocturnal_aurora",
    @ColumnInfo(name = "is_strict_mode")
    val isStrictMode: Boolean = false,
    @ColumnInfo(name = "is_launcher_blocked")
    val isLauncherBlocked: Boolean = false,
    @ColumnInfo(name = "is_uninstall_blocked")
    val isUninstallBlocked: Boolean = false,
    @ColumnInfo(name = "is_notifications_blocked")
    val isNotificationsBlocked: Boolean = false,
    @ColumnInfo(name = "selected_tag_id")
    val selectedTagId: Long = 1L,
    @ColumnInfo(name = "selected_music_id")
    val selectedMusicId: String = "NO_SOUND",
    @ColumnInfo(name = "daily_study_goal_mins")
    val dailyStudyGoalMins: Int = 120,
)

@Entity(tableName = "focus_timer_allowed_apps")
data class FocusTimerAllowedAppEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "access_control")
    val accessControl: String, // BLOCKED / ALLOWED / RESTRICTED
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_timer_app_restrictions",
    primaryKeys = ["app_id", "restriction_type"],
)
data class FocusTimerAppRestrictionEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "restriction_type")
    val restrictionType: String,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_timer_session_stats",
    indices = [Index(value = ["session_id"]), Index(value = ["date_key"])],
)
data class FocusTimerSessionStatsEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "date_key")
    val dateKey: String,
    @ColumnInfo(name = "day_start_ms")
    val dayStartMs: Long,
    @ColumnInfo(name = "net_focus_ms")
    val netFocusMs: Long,
    @ColumnInfo(name = "total_break_ms")
    val totalBreakMs: Long,
    @ColumnInfo(name = "excess_break_credit_ms")
    val excessBreakCreditMs: Long,
    @ColumnInfo(name = "tag_id")
    val tagId: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_timer_session_app_usage",
    indices = [Index(value = ["session_id"])],
)
data class FocusTimerSessionAppUsageEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "usage_ms")
    val usageMs: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "music_file_last_played")
data class MusicFileLastPlayedEntity(
    @PrimaryKey
    @ColumnInfo(name = "music_id")
    val musicId: String,
    @ColumnInfo(name = "last_played_at")
    val lastPlayedAt: Long,
)

@Entity(tableName = "focus_schedule_config")
data class FocusScheduleConfigEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "schedule_type")
    val scheduleType: String, // REPEAT / ONE_TIME
    @ColumnInfo(name = "config_status")
    val configStatus: String, // DRAFT / ACTIVE / SUPERSEDED / DELETED
    @ColumnInfo(name = "start_minutes_of_day")
    val startMinutesOfDay: Int,
    @ColumnInfo(name = "duration_minutes")
    val durationMinutes: Int,
    @ColumnInfo(name = "days_csv")
    val daysCsv: String, // "1,2,3,4,5" (1=Mon..7=Sun)
    @ColumnInfo(name = "tag_id")
    val tagId: Long,
    @ColumnInfo(name = "is_strict_mode")
    val isStrictMode: Boolean = false,
    @ColumnInfo(name = "is_launcher_blocked")
    val isLauncherBlocked: Boolean = false,
    @ColumnInfo(name = "is_notifications_blocked")
    val isNotificationsBlocked: Boolean = false,
    @ColumnInfo(name = "streak_count")
    val streakCount: Int = 0,
    @ColumnInfo(name = "streak_updated_timestamp")
    val streakUpdatedTimestamp: Long = 0L,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#818CF8",
    @ColumnInfo(name = "emoji")
    val emoji: String = "\uD83D\uDCDA",
    @ColumnInfo(name = "break_duration_ms")
    val breakDurationMs: Long = 300_000L,
    @ColumnInfo(name = "breaks_allowed")
    val breaksAllowed: Int = 1,
    @ColumnInfo(name = "alarm_enabled")
    val alarmEnabled: Boolean = true,
    @ColumnInfo(name = "alarm_theme_id")
    val alarmThemeId: String = "keep_going",
    @ColumnInfo(name = "bad_app_ids_csv")
    val badAppIdsCsv: String = "",
    @ColumnInfo(name = "start_date_ms")
    val startDateMs: Long? = null,
    @ColumnInfo(name = "end_date_ms")
    val endDateMs: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_schedule_day_wise",
    indices = [Index(value = ["schedule_id"])],
)
data class FocusScheduleDayWiseEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long,
    @ColumnInfo(name = "date_key")
    val dateKey: String,
    @ColumnInfo(name = "scheduled_start_ms")
    val scheduledStartMs: Long,
    @ColumnInfo(name = "scheduled_end_ms")
    val scheduledEndMs: Long,
    @ColumnInfo(name = "completed_session_id")
    val completedSessionId: Long? = null,
    @ColumnInfo(name = "status")
    val status: String, // SCHEDULED / ACTIVE / COMPLETED / SKIPPED
)

@Entity(
    tableName = "focus_schedule_delete_entries",
    indices = [Index(value = ["schedule_id"])],
)
data class FocusScheduleDeleteEntryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long,
    @ColumnInfo(name = "deleted_date_key")
    val deletedDateKey: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

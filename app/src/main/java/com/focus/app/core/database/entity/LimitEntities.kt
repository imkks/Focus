package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_limit")
data class AppLimitEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "app_limit_mins")
    val appLimitMins: Int,
    @ColumnInfo(name = "enabled")
    val enabled: Boolean,
    @ColumnInfo(name = "pause_expiry_time")
    val pauseExpiryTime: Long? = null,
    @ColumnInfo(name = "difficulty")
    val difficulty: String = "NORMAL",
    @ColumnInfo(name = "streak_start_timestamp")
    val streakStartTimestamp: Long,
    @ColumnInfo(name = "snooze_start_time")
    val snoozeStartTime: Long? = null,
    @ColumnInfo(name = "snooze_selected_time_ms")
    val snoozeSelectedTimeMs: Long? = null,
    @ColumnInfo(name = "snooze_expiry_time")
    val snoozeExpiryTime: Long? = null,
    @ColumnInfo(name = "add_lr_suggestion_expiry_time")
    val addLrSuggestionExpiryTime: Long? = null,
    @ColumnInfo(name = "nudge_expiry_time")
    val nudgeExpiryTime: Long = 0L,
    @ColumnInfo(name = "ignore_limit_expiry_time")
    val ignoreLimitExpiryTime: Long? = null,
    @ColumnInfo(name = "streak_success_shown_time")
    val streakSuccessShownTime: Long? = null,
    @ColumnInfo(name = "one_more_min_start_time")
    val oneMoreMinStartTime: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "is_ob_overlay_shown")
    val isObOverlayShown: Boolean = false,
    @ColumnInfo(name = "eu_total")
    val euTotal: Int,
    @ColumnInfo(name = "eu_today")
    val euToday: Int = 0,
    @ColumnInfo(name = "eu_today_reset_expiry")
    val euTodayResetExpiry: Long,
    @ColumnInfo(name = "goal_start_time")
    val goalStartTime: Long? = null,
    @ColumnInfo(name = "goal_days")
    val goalDays: Int? = null,
    @ColumnInfo(name = "is_strict_mode_enabled")
    val isStrictModeEnabled: Boolean = false,
    @ColumnInfo(name = "strict_mode_expiry_time")
    val strictModeExpiryTime: Long? = null,
)

@Entity(tableName = "user_selected_launcher")
data class UserSelectedLauncherEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "activity_class_name")
    val activityClassName: String,
)

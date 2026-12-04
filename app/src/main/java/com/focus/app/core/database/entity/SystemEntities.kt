package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "phone_lock_unlock_event")
data class PhoneLockUnlockEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_timestamp")
    val eventTimestamp: Long,
    @ColumnInfo(name = "event_type")
    val eventType: String,
    @ColumnInfo(name = "event_date")
    val eventDate: String,
)

@Entity(tableName = "app_heartbeat")
data class AppHeartbeatEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    @ColumnInfo(name = "trusted_timestamp")
    val trustedTimestamp: Long?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "feature_status")
data class FeatureStatusEntity(
    @PrimaryKey
    @ColumnInfo(name = "feature_id")
    val featureId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "is_seen")
    val isSeen: Boolean,
    @ColumnInfo(name = "is_tried")
    val isTried: Boolean,
    @ColumnInfo(name = "pause_expiry_time")
    val pauseExpiryTime: Long?,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "is_on_boarding_done")
    val isOnboardingDone: Boolean?,
    @ColumnInfo(name = "is_setup_done")
    val isSetupDone: Boolean?,
    @ColumnInfo(name = "difficulty_level")
    val difficultyLevel: String,
    @ColumnInfo(name = "reward_coins")
    val rewardCoins: Int,
    @ColumnInfo(name = "is_reward_collected")
    val isRewardCollected: Boolean,
    @ColumnInfo(name = "strict_mode_expiry_time")
    val strictModeExpiryTime: Long?,
)

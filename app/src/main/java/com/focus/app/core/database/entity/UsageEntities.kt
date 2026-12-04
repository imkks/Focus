package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "EventData",
    indices = [
        Index(
            value = ["app_id", "class_name", "event_type", "usage_timestamp"],
            unique = true,
        ),
    ],
)
data class EventDataEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "class_name")
    val className: String,
    @ColumnInfo(name = "event_type")
    val eventType: Int,
    @ColumnInfo(name = "usage_timestamp")
    val usageTimestamp: Long,
    @ColumnInfo(name = "usage_date")
    val usageDate: String,
)

@Entity(
    tableName = "AppUsage",
    primaryKeys = ["app_id", "usage_timestamp"],
)
data class AppUsageEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "usage_date")
    val usageDate: String,
    @ColumnInfo(name = "usage_timestamp")
    val usageTimestamp: Long,
    @ColumnInfo(name = "usage_in_millis")
    val usageInMillis: Long,
    @ColumnInfo(name = "pm_usage_in_millis")
    val pmUsageInMillis: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "app_usage_today")
data class AppUsageTodayEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "usage_in_millis")
    val usageInMillis: Long,
    @ColumnInfo(name = "pm_usage_in_millis")
    val pmUsageInMillis: Long,
    @ColumnInfo(name = "last_updated_at")
    val lastUpdatedAt: Long,
)

@Entity(tableName = "installed_apps_meta")
data class InstalledAppMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "app_name")
    val appName: String,
    @ColumnInfo(name = "android_category")
    val androidCategory: String?,
    @ColumnInfo(name = "pre_regain_usage_in_mins")
    val preRegainUsageInMins: Int?,
    @ColumnInfo(name = "num_days_considered_for_usage")
    val numDaysConsideredForUsage: Int?,
    @ColumnInfo(name = "installed_at")
    val installedAt: Long,
    @ColumnInfo(name = "uninstalled_at")
    val uninstalledAt: Long?,
    @ColumnInfo(name = "is_installed")
    val isInstalled: Boolean,
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long,
)

@Entity(tableName = "UserAppCategory")
data class UserAppCategoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "user_category")
    val userCategory: String,
)

@Entity(tableName = "RegainAppCategory")
data class RegainAppCategoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "playstore_category")
    val playstoreCategory: String?,
    @ColumnInfo(name = "regain_category")
    val regainCategory: String,
)

@Entity(tableName = "distracting_apps")
data class DistractingAppEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "before_regain_usage")
data class BeforeRegainUsageEntity(
    @PrimaryKey
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "pre_regain_usage_in_mins")
    val preRegainUsageInMins: Int?,
    @ColumnInfo(name = "num_days_considered_for_usage")
    val numDaysConsideredForUsage: Int?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "user_total_usage")
data class UserTotalUsageEntity(
    @PrimaryKey
    @ColumnInfo(name = "total_usage_date")
    val totalUsageDate: String,
    @ColumnInfo(name = "phone_total_usage_in_mins")
    val phoneTotalUsageInMins: Int,
    @ColumnInfo(name = "phone_total_distracting_usage_in_mins")
    val phoneTotalDistractingUsageInMins: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "productive_mode_events",
    primaryKeys = ["app_id", "event_type", "usage_timestamp"],
)
data class ProductiveModeEventEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "event_type")
    val eventType: Int,
    @ColumnInfo(name = "usage_timestamp")
    val usageTimestamp: Long,
    @ColumnInfo(name = "usage_date")
    val usageDate: String,
)

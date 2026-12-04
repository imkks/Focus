package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_domain_details")
data class BlockedDomainDetailsEntity(
    @PrimaryKey
    @ColumnInfo(name = "domain_name")
    val domainName: String,
    @ColumnInfo(name = "category")
    val category: String?,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String = "",
    @ColumnInfo(name = "is_blocked")
    val isBlocked: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "blocked_website_config")
data class BlockedWebsiteConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "type")
    val type: String, // adult, productive, distracting, others
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "productive_mode_channel_meta_data")
data class ProductiveModeChannelMetaEntity(
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @PrimaryKey
    @ColumnInfo(name = "key_word")
    val keyWord: String,
    @ColumnInfo(name = "channel_handle")
    val channelHandle: String,
    @ColumnInfo(name = "subscriber_count")
    val subscriberCount: Long,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "is_productive")
    val isProductive: Boolean?,
)

@Entity(tableName = "productive_mode_allowed_key_words")
data class ProductiveModeAllowedKeywordEntity(
    @PrimaryKey
    @ColumnInfo(name = "key_word")
    val keyWord: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "pm_whitelisted_keywords")
data class PMWhitelistedKeywordEntity(
    @PrimaryKey
    @ColumnInfo(name = "key_word")
    val keyWord: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "pm_allowed_websites")
data class PMAllowedWebsiteEntity(
    @PrimaryKey
    @ColumnInfo(name = "domain_name")
    val domainName: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(tableName = "website_meta_data")
data class WebsiteMetaDataEntity(
    @PrimaryKey
    @ColumnInfo(name = "domain_name")
    val domainName: String,
    @ColumnInfo(name = "category")
    val category: String?,
    @ColumnInfo(name = "thumbnail_url")
    val thumbnailUrl: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Entity(
    tableName = "productive_mode_tags",
    primaryKeys = ["app_id", "key_word"],
)
data class ProductiveModeTagEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "key_word")
    val keyWord: String,
    @ColumnInfo(name = "tag")
    val tag: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(
    tableName = "pm_channel_event_data",
    primaryKeys = ["app_id", "event_name", "usage_timestamp"],
)
data class PMChannelEventDataEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "event_name")
    val eventName: String,
    @ColumnInfo(name = "event_type")
    val eventType: Int,
    @ColumnInfo(name = "channel_name")
    val channelName: String?,
    @ColumnInfo(name = "channel_handle")
    val channelHandle: String?,
    @ColumnInfo(name = "usage_timestamp")
    val usageTimestamp: Long,
    @ColumnInfo(name = "usage_date")
    val usageDate: String,
)

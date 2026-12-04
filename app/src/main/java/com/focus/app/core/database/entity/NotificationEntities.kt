package com.focus.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_meta_data")
data class NotificationMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: String,
    @ColumnInfo(name = "id")
    val id: Int? = null,
    @ColumnInfo(name = "ranking")
    val ranking: Int? = null,
    @ColumnInfo(name = "title")
    val title: String? = null,
    @ColumnInfo(name = "text")
    val text: String? = null,
    @ColumnInfo(name = "expanded_text")
    val expandedText: String? = null,
    @ColumnInfo(name = "category")
    val category: String? = null,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "post_time")
    val postTime: Long,
    @ColumnInfo(name = "channel_id")
    val channelId: String? = null,
    @ColumnInfo(name = "tag")
    val tag: String? = null,
    @ColumnInfo(name = "group_id")
    val groupId: String? = null,
    @ColumnInfo(name = "group_key")
    val groupKey: String? = null,
    @ColumnInfo(name = "sub_text")
    val subText: String? = null,
    @ColumnInfo(name = "big_text")
    val bigText: String? = null,
    @ColumnInfo(name = "is_clearable")
    val isClearable: Boolean? = null,
    @ColumnInfo(name = "is_dismissed")
    val isDismissed: Boolean = false,
    @ColumnInfo(name = "is_group_conversation")
    val isGroupConversation: Boolean? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notification_user_tag_data",
    primaryKeys = ["package_name", "channel_id", "notification_key"],
)
data class NotificationUserTagEntity(
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "notification_key")
    val notificationKey: String,
    @ColumnInfo(name = "tag")
    val tag: String, // instant / scheduled / protected_instant
    @ColumnInfo(name = "user_edited")
    val userEdited: Boolean = true,
    @ColumnInfo(name = "source")
    val source: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notification_channel_meta_data")
data class NotificationChannelMetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Long,
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "channel_name")
    val channelName: String,
    @ColumnInfo(name = "tag")
    val tag: String,
    @ColumnInfo(name = "show_in_setup")
    val showInSetup: Boolean,
    @ColumnInfo(name = "whitelist")
    val whitelist: Boolean,
    @ColumnInfo(name = "importance")
    val importance: Int,
    @ColumnInfo(name = "bypass_dnd")
    val bypassDnd: Boolean,
    @ColumnInfo(name = "deleted")
    val deleted: Boolean,
    @ColumnInfo(name = "group_id")
    val groupId: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notification_history_data",
    primaryKeys = ["app_id", "channel_id", "key", "post_time"],
)
data class NotificationHistoryEntity(
    @ColumnInfo(name = "app_id")
    val appId: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "key")
    val key: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "post_time")
    val postTime: Long,
)

@Entity(
    tableName = "notification_current_tag_data",
    primaryKeys = ["package_name", "channel_id", "notification_key"],
)
data class NotificationCurrentTagEntity(
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "notification_key")
    val notificationKey: String,
    @ColumnInfo(name = "tag")
    val tag: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "modified_at")
    val modifiedAt: Long = System.currentTimeMillis(),
)

package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.NotificationChannelMetaEntity
import com.focus.app.core.database.entity.NotificationCurrentTagEntity
import com.focus.app.core.database.entity.NotificationHistoryEntity
import com.focus.app.core.database.entity.NotificationMetaEntity
import com.focus.app.core.database.entity.NotificationUserTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    // --- Inbox / Meta ---

    @Query("SELECT * FROM notification_meta_data WHERE is_dismissed = 0 ORDER BY post_time DESC")
    fun observeScheduledInbox(): Flow<List<NotificationMetaEntity>>

    @Query("SELECT COUNT(*) FROM notification_meta_data WHERE is_dismissed = 0")
    suspend fun getUndismissedCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(entry: NotificationMetaEntity)

    @Query("UPDATE notification_meta_data SET is_dismissed = 1, modified_at = :now WHERE `key` = :key")
    suspend fun markDismissed(key: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE notification_meta_data SET is_dismissed = 1, modified_at = :now WHERE is_dismissed = 0")
    suspend fun markAllDismissed(now: Long = System.currentTimeMillis())

    @Query(
        """
        DELETE FROM notification_meta_data
        WHERE post_time < :cutoffMs
          AND package_name NOT IN (:exemptPackages)
        """,
    )
    suspend fun deleteMetaOlderThanExcluding(cutoffMs: Long, exemptPackages: List<String>)

    // --- User Tags ---

    @Query("SELECT * FROM notification_user_tag_data ORDER BY modified_at DESC")
    fun observeUserTags(): Flow<List<NotificationUserTagEntity>>

    @Query("SELECT * FROM notification_user_tag_data")
    suspend fun getAllUserTags(): List<NotificationUserTagEntity>

    @Query(
        """
        SELECT tag FROM notification_user_tag_data
        WHERE package_name = :packageName
          AND channel_id = :channelId
          AND notification_key = :notificationKey
        LIMIT 1
        """,
    )
    suspend fun getUserTag(packageName: String, channelId: String, notificationKey: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserTag(entry: NotificationUserTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserTags(entries: List<NotificationUserTagEntity>)

    // --- Channel Meta ---

    @Query("SELECT COUNT(*) FROM notification_channel_meta_data")
    suspend fun getChannelMetaCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelMetaBatch(entries: List<NotificationChannelMetaEntity>)

    @Query(
        """
        SELECT tag FROM notification_channel_meta_data
        WHERE app_id = :appId
          AND channel_id = :channelId
          AND whitelist = 1
          AND deleted = 0
        LIMIT 1
        """,
    )
    suspend fun getAdminWhitelistedTag(appId: String, channelId: String): String?

    // --- History & Current Tag ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: NotificationHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurrentTag(entry: NotificationCurrentTagEntity)

    @Query("SELECT * FROM notification_channel_meta_data WHERE deleted = 0 ORDER BY app_id ASC, channel_name ASC LIMIT 250")
    suspend fun getAllChannelMeta(): List<NotificationChannelMetaEntity>

    @Query("SELECT MAX(post_time) FROM notification_history_data")
    suspend fun getLatestHistoryTimestamp(): Long?

    @Query("DELETE FROM notification_history_data WHERE post_time < :cutoffMs")
    suspend fun deleteHistoryOlderThan(cutoffMs: Long)

    @Query("DELETE FROM notification_current_tag_data WHERE modified_at < :cutoffMs")
    suspend fun deleteCurrentTagsOlderThan(cutoffMs: Long)
}

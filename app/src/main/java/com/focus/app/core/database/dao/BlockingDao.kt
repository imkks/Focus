package com.focus.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focus.app.core.database.entity.BlockedDomainDetailsEntity
import com.focus.app.core.database.entity.BlockedWebsiteConfigEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.PMChannelEventDataEntity
import com.focus.app.core.database.entity.PMWhitelistedKeywordEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
import com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import com.focus.app.core.database.entity.ProductiveModeTagEntity
import com.focus.app.core.database.entity.WebsiteMetaDataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockingDao {

    // --- Website Blocking ---

    @Query("SELECT * FROM blocked_domain_details ORDER BY created_at DESC")
    fun observeBlockedDomains(): Flow<List<BlockedDomainDetailsEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_domain_details WHERE domain_name = :domain AND is_blocked = 1 LIMIT 1)")
    suspend fun isDomainBlocked(domain: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedDomain(entry: BlockedDomainDetailsEntity)

    @Query("DELETE FROM blocked_domain_details WHERE domain_name = :domain")
    suspend fun deleteBlockedDomain(domain: String)

    @Query("SELECT * FROM blocked_website_config")
    fun observeWebsiteConfigs(): Flow<List<BlockedWebsiteConfigEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_website_config WHERE type = :type AND is_enabled = 1 LIMIT 1)")
    suspend fun isWebsiteConfigEnabled(type: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWebsiteConfig(entry: BlockedWebsiteConfigEntity)

    @Query("SELECT * FROM website_meta_data WHERE domain_name = :domain LIMIT 1")
    suspend fun getWebsiteMeta(domain: String): WebsiteMetaDataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWebsiteMetaBatch(entries: List<WebsiteMetaDataEntity>)

    @Query("SELECT COUNT(*) FROM website_meta_data")
    suspend fun getWebsiteMetaCount(): Int

    // --- Productive Mode ---

    @Query("SELECT * FROM productive_mode_allowed_key_words ORDER BY created_at DESC")
    fun observeAllowedKeywords(): Flow<List<ProductiveModeAllowedKeywordEntity>>

    @Query("SELECT key_word FROM productive_mode_allowed_key_words")
    suspend fun getAllowedKeywords(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedKeyword(entry: ProductiveModeAllowedKeywordEntity)

    @Query("DELETE FROM productive_mode_allowed_key_words WHERE key_word = :keyword")
    suspend fun deleteAllowedKeyword(keyword: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhitelistedKeyword(entry: PMWhitelistedKeywordEntity)

    @Query("SELECT * FROM pm_allowed_websites ORDER BY created_at DESC")
    fun observeAllowedWebsites(): Flow<List<PMAllowedWebsiteEntity>>

    @Query("SELECT COUNT(*) FROM pm_allowed_websites")
    suspend fun getAllowedWebsiteCount(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM pm_allowed_websites WHERE domain_name = :domain LIMIT 1)")
    suspend fun isWebsiteAllowedInPm(domain: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedWebsite(entry: PMAllowedWebsiteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedWebsitesBatch(entries: List<PMAllowedWebsiteEntity>)

    @Query("DELETE FROM pm_allowed_websites WHERE domain_name = :domain")
    suspend fun deleteAllowedWebsite(domain: String)

    @Query(
        """
        SELECT is_productive FROM productive_mode_channel_meta_data
        WHERE LOWER(key_word) = LOWER(:name)
        LIMIT 1
        """,
    )
    suspend fun isChannelProductiveByName(name: String): Boolean?

    @Query(
        """
        SELECT is_productive FROM productive_mode_channel_meta_data
        WHERE LOWER(channel_handle) = LOWER(:handle)
        LIMIT 1
        """,
    )
    suspend fun isChannelProductiveByHandle(handle: String): Boolean?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelMetaBatch(entries: List<ProductiveModeChannelMetaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelMeta(entry: ProductiveModeChannelMetaEntity)

    @Query("SELECT COUNT(*) FROM productive_mode_channel_meta_data")
    suspend fun getChannelMetaCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPmTag(entry: ProductiveModeTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPmEvent(entry: ProductiveModeEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPmChannelEvent(entry: PMChannelEventDataEntity)

    @Query("SELECT key_word FROM pm_whitelisted_keywords")
    suspend fun getWhitelistedKeywords(): List<String>

    @Query("SELECT key_word FROM productive_mode_tags WHERE app_id = :appId")
    suspend fun getPmTagsForApp(appId: String): List<String>

    @Query("SELECT * FROM productive_mode_channel_meta_data ORDER BY subscriber_count DESC LIMIT 300")
    suspend fun getChannelMetaList(): List<ProductiveModeChannelMetaEntity>

    @Query("SELECT * FROM website_meta_data ORDER BY domain_name ASC LIMIT 300")
    suspend fun getWebsiteMetaList(): List<WebsiteMetaDataEntity>
}

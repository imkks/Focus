package com.focus.app.core.usage

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.focus.app.R
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.SeedMetaDao
import com.focus.app.core.database.SeedMetaEntity
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.DistractingAppEntity
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.database.entity.NotificationChannelMetaEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity
import com.focus.app.core.database.entity.RegainAppCategoryEntity
import com.focus.app.core.database.entity.WebsiteMetaDataEntity
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private data class SeedAppRow(
    @SerializedName("app_id") val appId: String,
    @SerializedName("playstore_category") val playstoreCategory: String?,
    @SerializedName("regain_category") val regainCategory: String?,
)

private data class OfflineCategoryWrapper(
    @SerializedName("data") val data: List<SeedAppRow>?,
)

private data class SeedWebsiteRow(
    @SerializedName("domain") val domain: String,
    @SerializedName("category") val category: String?,
    @SerializedName("favicon_url") val faviconUrl: String?,
)

private data class SeedYtChannelRow(
    @SerializedName("channel_id") val channelId: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("handle") val handle: String?,
    @SerializedName("subscriber_count") val subscriberCount: String?,
    @SerializedName("is_productive") val isProductive: Boolean?,
)

private data class SeedProductiveChannelRow(
    @SerializedName("channel_name") val channelName: String?,
    @SerializedName("is_productive") val isProductive: Int?,
)

private data class SeedNotifChannelWrapper(
    @SerializedName("response_data") val responseData: List<SeedNotifChannelRow>?,
)

private data class SeedNotifChannelRow(
    @SerializedName("id") val id: Long?,
    @SerializedName("app_id") val appId: String?,
    @SerializedName("channel_id") val channelId: String?,
    @SerializedName("channel_name") val channelName: String?,
    @SerializedName("tag") val tag: String?,
    @SerializedName("show_in_setup") val showInSetup: Boolean?,
    @SerializedName("whitelist") val whitelist: Boolean?,
    @SerializedName("importance") val importance: Int?,
    @SerializedName("bypass_dnd") val bypassDnd: Boolean?,
    @SerializedName("deleted") val deleted: Boolean?,
    @SerializedName("group_id") val groupId: String?,
)

/**
 * Imports bundled app-category, website, YouTube channel, and notification channel seed datasets
 * on first launch and keeps installed_apps_meta + distracting_apps synchronized with PackageManager.
 */
@Singleton
class SeedImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageDao: UsageDao,
    private val blockingDao: BlockingDao,
    private val notificationDao: NotificationDao,
    private val seedMetaDao: SeedMetaDao,
    private val gson: Gson,
) {
    private val mutex = Mutex()

    companion object {
        private const val APPS_SEED_KEY = "apps_seed_v1"
        private const val WEBSITES_SEED_KEY = "websites_seed_v1"
        private const val YT_CHANNELS_SEED_KEY = "yt_channels_seed_v1"
        private const val NOTIF_CHANNELS_SEED_KEY = "notif_channel_meta_v1"
        private const val SEED_VERSION = "1"
    }

    suspend fun ensureSeededAndRefreshInstalledApps() = withContext(Dispatchers.IO) {
        mutex.withLock {
            importAppCategoriesIfNeeded()
            importWebsitesIfNeeded()
            importYouTubeChannelsIfNeeded()
            importNotificationChannelMetaIfNeeded()
            refreshInstalledAppsInternal()
        }
    }

    private suspend fun importNotificationChannelMetaIfNeeded() {
        val existing = seedMetaDao.getByKey(NOTIF_CHANNELS_SEED_KEY)
        if (existing != null && notificationDao.getChannelMetaCount() > 0) return

        val now = System.currentTimeMillis()
        val entries = mutableListOf<NotificationChannelMetaEntity>()
        runCatching {
            context.resources.openRawResource(R.raw.notification_channel_meta).bufferedReader().use { reader ->
                val wrapper = gson.fromJson(reader, SeedNotifChannelWrapper::class.java)
                wrapper?.responseData.orEmpty().forEach { row ->
                    val id = row.id ?: return@forEach
                    val appId = row.appId?.trim().orEmpty()
                    if (appId.isEmpty()) return@forEach
                    entries.add(
                        NotificationChannelMetaEntity(
                            id = id,
                            appId = appId,
                            channelId = row.channelId ?: "",
                            channelName = row.channelName ?: "",
                            tag = row.tag ?: "scheduled",
                            showInSetup = row.showInSetup ?: false,
                            whitelist = row.whitelist ?: false,
                            importance = row.importance ?: 0,
                            bypassDnd = row.bypassDnd ?: false,
                            deleted = row.deleted ?: false,
                            groupId = row.groupId,
                            createdAt = now,
                            modifiedAt = now,
                        ),
                    )
                }
            }
        }
        if (entries.isNotEmpty()) {
            entries.chunked(500).forEach { batch ->
                notificationDao.upsertChannelMetaBatch(batch)
            }
            seedMetaDao.upsert(
                SeedMetaEntity(
                    datasetKey = NOTIF_CHANNELS_SEED_KEY,
                    version = SEED_VERSION,
                    rowCount = entries.size,
                    importedAt = now,
                ),
            )
        }
    }

    private suspend fun importAppCategoriesIfNeeded() {
        val existing = seedMetaDao.getByKey(APPS_SEED_KEY)
        if (existing != null && usageDao.getRegainCategoryCount() > 0) return

        val merged = linkedMapOf<String, RegainAppCategoryEntity>()

        // 1. Offline APK fallback mapping (1,000 entries)
        runCatching {
            context.resources.openRawResource(R.raw.app_category_offline).bufferedReader().use { reader ->
                val wrapper = gson.fromJson(reader, OfflineCategoryWrapper::class.java)
                wrapper?.data.orEmpty().forEach { row ->
                    merged[row.appId] = RegainAppCategoryEntity(
                        appId = row.appId,
                        playstoreCategory = row.playstoreCategory,
                        regainCategory = normalizeSeedCategory(row.regainCategory),
                    )
                }
            }
        }

        // 2. Curated seed/apps.json (1,039 entries, overrides offline map)
        runCatching {
            context.assets.open("seed/apps.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<SeedAppRow>>() {}.type
                val rows: List<SeedAppRow> = gson.fromJson(reader, listType) ?: emptyList()
                rows.forEach { row ->
                    merged[row.appId] = RegainAppCategoryEntity(
                        appId = row.appId,
                        playstoreCategory = row.playstoreCategory,
                        regainCategory = normalizeSeedCategory(row.regainCategory),
                    )
                }
            }
        }

        if (merged.isNotEmpty()) {
            merged.values.chunked(500).forEach { batch ->
                usageDao.upsertRegainCategories(batch)
            }
            seedMetaDao.upsert(
                SeedMetaEntity(
                    datasetKey = APPS_SEED_KEY,
                    version = SEED_VERSION,
                    rowCount = merged.size,
                    importedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun importWebsitesIfNeeded() {
        val existing = seedMetaDao.getByKey(WEBSITES_SEED_KEY)
        if (existing != null && blockingDao.getWebsiteMetaCount() > 0) return

        val now = System.currentTimeMillis()
        val rows: List<SeedWebsiteRow> = runCatching {
            context.assets.open("seed/websites.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<SeedWebsiteRow>>() {}.type
                gson.fromJson<List<SeedWebsiteRow>>(reader, listType) ?: emptyList()
            }
        }.getOrElse { emptyList() }

        if (rows.isNotEmpty()) {
            val metaEntities = rows.map { row ->
                WebsiteMetaDataEntity(
                    domainName = row.domain.trim().lowercase(),
                    category = row.category,
                    thumbnailUrl = row.faviconUrl ?: "",
                    createdAt = now,
                )
            }
            metaEntities.chunked(200).forEach { blockingDao.upsertWebsiteMetaBatch(it) }

            if (blockingDao.getAllowedWebsiteCount() == 0) {
                val allowed = rows
                    .filter { it.category.equals("productive", ignoreCase = true) }
                    .map { PMAllowedWebsiteEntity(domainName = it.domain.trim().lowercase(), createdAt = now) }
                if (allowed.isNotEmpty()) {
                    blockingDao.upsertAllowedWebsitesBatch(allowed)
                }
            }

            seedMetaDao.upsert(
                SeedMetaEntity(
                    datasetKey = WEBSITES_SEED_KEY,
                    version = SEED_VERSION,
                    rowCount = metaEntities.size,
                    importedAt = now,
                ),
            )
        }
    }

    private suspend fun importYouTubeChannelsIfNeeded() {
        val existing = seedMetaDao.getByKey(YT_CHANNELS_SEED_KEY)
        if (existing != null && blockingDao.getChannelMetaCount() > 0) return

        val now = System.currentTimeMillis()
        val merged = linkedMapOf<String, ProductiveModeChannelMetaEntity>()

        runCatching {
            context.assets.open("seed/productive_channels.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<SeedProductiveChannelRow>>() {}.type
                val rows: List<SeedProductiveChannelRow> = gson.fromJson(reader, listType) ?: emptyList()
                rows.forEach { row ->
                    val name = row.channelName?.trim().orEmpty()
                    if (name.isNotEmpty()) {
                        merged[name] = ProductiveModeChannelMetaEntity(
                            channelId = "",
                            keyWord = name,
                            channelHandle = "",
                            subscriberCount = 0L,
                            thumbnailUrl = "",
                            createdAt = now,
                            isProductive = (row.isProductive ?: 1) == 1,
                        )
                    }
                }
            }
        }

        runCatching {
            context.assets.open("seed/youtube_channels.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<SeedYtChannelRow>>() {}.type
                val rows: List<SeedYtChannelRow> = gson.fromJson(reader, listType) ?: emptyList()
                rows.forEach { row ->
                    val title = row.title?.trim().orEmpty()
                    if (title.isNotEmpty()) {
                        val prev = merged[title]
                        merged[title] = ProductiveModeChannelMetaEntity(
                            channelId = row.channelId ?: "",
                            keyWord = title,
                            channelHandle = row.handle ?: "",
                            subscriberCount = row.subscriberCount?.toLongOrNull() ?: 0L,
                            thumbnailUrl = "",
                            createdAt = now,
                            isProductive = row.isProductive ?: prev?.isProductive,
                        )
                    }
                }
            }
        }

        if (merged.isNotEmpty()) {
            merged.values.chunked(500).forEach { batch ->
                blockingDao.upsertChannelMetaBatch(batch)
            }
            seedMetaDao.upsert(
                SeedMetaEntity(
                    datasetKey = YT_CHANNELS_SEED_KEY,
                    version = SEED_VERSION,
                    rowCount = merged.size,
                    importedAt = now,
                ),
            )
        }
    }

    private suspend fun refreshInstalledAppsInternal() {
        val pm = context.packageManager
        val now = System.currentTimeMillis()
        val existingByPkg = usageDao.getAllInstalledApps().associateBy { it.appId }

        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launchIntent, 0)
        }

        val ownPkg = context.packageName
        val launchablePkgs = resolveInfos
            .mapNotNull { it.activityInfo?.packageName }
            .filter { it != ownPkg }
            .distinct()

        val installedEntities = launchablePkgs.mapNotNull { pkg ->
            runCatching {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                val label = pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                val androidCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ApplicationInfo.getCategoryTitle(context, appInfo.category)?.toString()
                } else {
                    null
                }
                val prev = existingByPkg[pkg]
                InstalledAppMetaEntity(
                    appId = pkg,
                    appName = label,
                    androidCategory = androidCategory,
                    preRegainUsageInMins = prev?.preRegainUsageInMins,
                    numDaysConsideredForUsage = prev?.numDaysConsideredForUsage,
                    installedAt = prev?.installedAt ?: pkgInfo.firstInstallTime,
                    uninstalledAt = null,
                    isInstalled = true,
                    modifiedAt = now,
                )
            }.getOrNull()
        }

        val launchableSet = launchablePkgs.toSet()
        val uninstalledUpdates = existingByPkg.values
            .filter { it.isInstalled && it.appId !in launchableSet }
            .map { it.copy(isInstalled = false, uninstalledAt = now, modifiedAt = now) }

        val allUpdates = installedEntities + uninstalledUpdates
        if (allUpdates.isNotEmpty()) {
            usageDao.upsertInstalledApps(allUpdates)
        }

        // Seed distracting_apps if empty using PRE_SELECTED_DISTRACTING_APPS + distracting category
        if (usageDao.getDistractingAppIds().isEmpty()) {
            val sqlDistracting = usageDao.getInstalledDistractingAppIds().toSet()
            val seedDistracting = (FocusDefaults.PRE_SELECTED_DISTRACTING_APPS.filter { it in launchableSet } +
                sqlDistracting).distinct()
            if (seedDistracting.isNotEmpty()) {
                usageDao.upsertDistractingApps(
                    seedDistracting.map { DistractingAppEntity(appId = it, createdAt = now) },
                )
            }
        }
    }

    private fun normalizeSeedCategory(raw: String?): String {
        return AppCategory.fromRaw(raw).raw
    }
}

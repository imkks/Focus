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
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.DistractingAppEntity
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.database.entity.RegainAppCategoryEntity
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

/**
 * Imports bundled app-category seed datasets on first launch and keeps
 * installed_apps_meta + distracting_apps synchronized with PackageManager.
 */
@Singleton
class SeedImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageDao: UsageDao,
    private val seedMetaDao: SeedMetaDao,
    private val gson: Gson,
) {
    private val mutex = Mutex()

    companion object {
        private const val APPS_SEED_KEY = "apps_seed_v1"
        private const val APPS_SEED_VERSION = "1"
    }

    suspend fun ensureSeededAndRefreshInstalledApps() = withContext(Dispatchers.IO) {
        mutex.withLock {
            importAppCategoriesIfNeeded()
            refreshInstalledAppsInternal()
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
                    version = APPS_SEED_VERSION,
                    rowCount = merged.size,
                    importedAt = System.currentTimeMillis(),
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

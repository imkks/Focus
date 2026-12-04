package com.focus.app.core.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import com.focus.app.R
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.AppUsageEntity
import com.focus.app.core.database.entity.AppUsageTodayEntity
import com.focus.app.core.database.entity.BeforeRegainUsageEntity
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.UserTotalUsageEntity
import com.focus.app.core.permissions.PermissionManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

/**
 * Ports Regain's UsageStatsManager.queryEvents sync (Lz1/n0.u, Lz1/a0, Lz1/G),
 * 60-second app_usage_today cache (Lz1/n), and daily history + impact persistence.
 */
@Singleton
class UsageSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageDao: UsageDao,
    private val prefs: SharedPreferences,
    private val calculationEngine: UsageCalculationEngine,
    private val permissionManager: PermissionManager,
    private val gson: Gson,
) {
    private val syncMutex = Mutex()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    companion object {
        private const val KEY_EVENT_SYNC_RESET = "EVENT_SYNC_RESET_V1"
        private const val KEY_TODAY_EVENT_SYNC_RESET_EXPIRY = "TODAY_EVENT_SYNC_RESET_EXPIRY_TIME"
        private const val KEY_FIRST_INSTALL_TIME = "FIRST_INSTALL_TIME_MS"
        private const val EVENT_CHUNK_BATCH_SIZE = 5_000
    }

    private val lookaround = object : EventLookaroundProvider {
        override suspend fun getPrevEvents(beforeTs: Long, limit: Int): List<EventDataEntity> {
            return usageDao.getPrevEvents(beforeTs, limit)
        }

        override suspend fun getNextEvents(afterTs: Long, limit: Int): List<EventDataEntity> {
            return usageDao.getNextEvents(afterTs, limit)
        }
    }

    suspend fun syncEvents(deleteOld: Boolean = false) = withContext(Dispatchers.IO) {
        if (!permissionManager.hasUsageStatsPermission()) return@withContext
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext

        syncMutex.withLock {
            val now = System.currentTimeMillis()
            if (deleteOld) {
                val expiryCutoff = now - FocusDefaults.EVENT_DATA_EXPIRY_DAYS * FocusDefaults.MILLIS_IN_DAY
                usageDao.deleteEventsOlderThan(expiryCutoff)
            }

            val lastSync = getEventDataLastSyncTime(now)
            if ((now - lastSync) / 1000L < 5L) {
                return@withLock
            }

            var chunkStart = lastSync + 1L
            while (chunkStart < now) {
                val chunkEnd = min(now, chunkStart + FocusDefaults.MILLIS_IN_DAY)
                val collected = queryUsageEventsChunk(usm, chunkStart, chunkEnd)
                if (collected.isNotEmpty()) {
                    collected.chunked(EVENT_CHUNK_BATCH_SIZE).forEach { batch ->
                        usageDao.insertEvents(batch)
                    }
                }
                chunkStart = chunkEnd + 1L
            }

            prefs.edit().putBoolean(KEY_EVENT_SYNC_RESET, false).apply()
        }
    }

    suspend fun refreshTodayUsage(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        if (!permissionManager.hasUsageStatsPermission()) return@withContext
        val now = System.currentTimeMillis()
        val lastUpdated = usageDao.getTodayLastUpdatedAt() ?: 0L
        if (!forceRefresh && (now - lastUpdated) < FocusDefaults.TODAY_USAGE_CACHE_TTL_MS) {
            return@withContext
        }

        syncEvents(deleteOld = false)

        val todayStart = startOfDayMillis(now)
        val homePkg = resolveDefaultHomePackage()
        val events = usageDao.getEventsForWindow(todayStart, now, homePkg)
        val usageMap = calculationEngine.calculateUsage(events, todayStart, now, now, lookaround)

        val rows = usageMap.map { (appId, usageMs) ->
            val pmUsageMs = if (calculationEngine.isPmEligibleApp(appId)) {
                val pmEvents = usageDao.getPmEventsInRange(appId, todayStart, now)
                val latestPm = usageDao.getLatestPmEvent(appId)
                calculationEngine.calculatePmUsage(
                    appId = appId,
                    events = events,
                    pmEvents = pmEvents,
                    latestPmEvent = latestPm,
                    startTime = todayStart,
                    endTime = now,
                    now = now,
                    lookaround = lookaround,
                )
            } else {
                0L
            }
            AppUsageTodayEntity(
                appId = appId,
                usageInMillis = usageMs,
                pmUsageInMillis = min(pmUsageMs, usageMs),
                lastUpdatedAt = now,
            )
        }

        usageDao.replaceTodayUsage(rows)
    }

    suspend fun queryAppUsageInWindow(
        appId: String,
        startMs: Long,
        endMs: Long,
    ): Long = withContext(Dispatchers.IO) {
        if (endMs <= startMs || !permissionManager.hasUsageStatsPermission()) return@withContext 0L
        syncEvents(deleteOld = false)
        val homePkg = resolveDefaultHomePackage()
        val events = usageDao.getEventsForWindow(startMs, endMs, homePkg)
            .filter { it.appId == appId }
        val usageMap = calculationEngine.calculateUsage(events, startMs, endMs, endMs, lookaround)
        usageMap[appId] ?: 0L
    }

    suspend fun savePastDaysUsage() = withContext(Dispatchers.IO) {
        if (!permissionManager.hasUsageStatsPermission()) return@withContext
        val now = System.currentTimeMillis()
        val todayStart = startOfDayMillis(now)
        val yesterdayEnd = todayStart - 1L
        val homePkg = resolveDefaultHomePackage()

        val lastSavedTs = usageDao.getLastSavedUsageTimestamp()
        val startFrom = when {
            lastSavedTs == null -> todayStart - 7 * FocusDefaults.MILLIS_IN_DAY
            (todayStart - startOfDayMillis(lastSavedTs)) > 2 * FocusDefaults.MILLIS_IN_DAY ->
                startOfDayMillis(lastSavedTs) + FocusDefaults.MILLIS_IN_DAY
            else -> todayStart - FocusDefaults.MILLIS_IN_DAY
        }

        var dayStart = startFrom
        while (dayStart < todayStart) {
            val dayEnd = min(yesterdayEnd, dayStart + FocusDefaults.MILLIS_IN_DAY - 1L)
            val dateStr = formatDate(dayStart)
            val events = usageDao.getEventsForWindow(dayStart, dayEnd, homePkg)
            val usageMap = calculationEngine.calculateUsage(events, dayStart, dayEnd, now, lookaround)

            if (usageMap.isNotEmpty()) {
                val entities = usageMap.map { (appId, usageMs) ->
                    val pmUsageMs = if (calculationEngine.isPmEligibleApp(appId)) {
                        val pmEvents = usageDao.getPmEventsInRange(appId, dayStart, dayEnd)
                        val latestPm = usageDao.getLatestPmEvent(appId)
                        calculationEngine.calculatePmUsage(
                            appId = appId,
                            events = events,
                            pmEvents = pmEvents,
                            latestPmEvent = latestPm,
                            startTime = dayStart,
                            endTime = dayEnd,
                            now = now,
                            lookaround = lookaround,
                        )
                    } else {
                        0L
                    }
                    AppUsageEntity(
                        appId = appId,
                        usageDate = dateStr,
                        usageTimestamp = dayStart,
                        usageInMillis = usageMs,
                        pmUsageInMillis = min(pmUsageMs, usageMs),
                        createdAt = now,
                    )
                }
                usageDao.upsertAppUsage(entities)
            }

            val resolvedForDay = usageDao.getResolvedUsageForDate(dateStr)
            val summary = calculationEngine.computeCategorySummary(resolvedForDay)
            usageDao.upsertUserTotalUsage(
                UserTotalUsageEntity(
                    totalUsageDate = dateStr,
                    phoneTotalUsageInMins = summary.totalUsageMins,
                    phoneTotalDistractingUsageInMins = summary.distractingUsageMins,
                    createdAt = now,
                ),
            )

            dayStart += FocusDefaults.MILLIS_IN_DAY
        }

        populateBeforeRegainUsageIfEmpty(now)
    }

    private suspend fun populateBeforeRegainUsageIfEmpty(now: Long) {
        if (usageDao.getBeforeRegainCount() > 0) return

        val installTime = getOrInitInstallTime(now)
        val windowStart = startOfDayMillis(installTime - 7 * FocusDefaults.MILLIS_IN_DAY)
        val windowEnd = startOfDayMillis(installTime) - 1L
        val distractingApps = usageDao.getInstalledDistractingAppIds()
        if (distractingApps.isEmpty()) return

        val entries = mutableListOf<BeforeRegainUsageEntity>()
        for (appId in distractingApps) {
            val row = usageDao.getPreRegainAverage(appId, windowStart, windowEnd)
            val avgMs = row?.averageUsage
            if (avgMs != null && row.daysConsidered > 0) {
                entries.add(
                    BeforeRegainUsageEntity(
                        appId = appId,
                        preRegainUsageInMins = calculationEngine.roundMillisToMinutes(avgMs.toLong()),
                        numDaysConsideredForUsage = row.daysConsidered,
                        createdAt = now,
                    ),
                )
            }
        }

        if (entries.isEmpty()) {
            // Fallback using bundled avg_usage_data_before_our_app.json across distracting apps
            val fallbackAverages = computeFallbackPreRegainAverages(distractingApps.toSet())
            fallbackAverages.forEach { (appId, avgMins) ->
                entries.add(
                    BeforeRegainUsageEntity(
                        appId = appId,
                        preRegainUsageInMins = avgMins,
                        numDaysConsideredForUsage = 7,
                        createdAt = now,
                    ),
                )
            }
        }

        if (entries.isNotEmpty()) {
            usageDao.upsertBeforeRegainUsage(entries)
        }
    }

    private fun computeFallbackPreRegainAverages(distractingApps: Set<String>): Map<String, Int> {
        return runCatching {
            context.resources.openRawResource(R.raw.avg_usage_data_before_our_app).bufferedReader().use { reader ->
                val mapType = object : TypeToken<Map<String, Map<String, Double>>>() {}.type
                val users: Map<String, Map<String, Double>> = gson.fromJson(reader, mapType) ?: emptyMap()
                val sums = mutableMapOf<String, Double>()
                val counts = mutableMapOf<String, Int>()
                users.values.forEach { perUser ->
                    perUser.forEach { (pkg, mins) ->
                        if (pkg in distractingApps) {
                            sums[pkg] = (sums[pkg] ?: 0.0) + mins
                            counts[pkg] = (counts[pkg] ?: 0) + 1
                        }
                    }
                }
                sums.mapValues { (pkg, sum) ->
                    val count = counts[pkg] ?: 1
                    java.lang.Math.rint(sum / count).toInt()
                }.filterValues { it > 0 }
            }
        }.getOrElse { emptyMap() }
    }

    private suspend fun getEventDataLastSyncTime(now: Long): Long {
        val defaultStart = now - 8 * FocusDefaults.MILLIS_IN_DAY
        val maxTs = usageDao.getMaxResumeOrPauseTimestamp()
        val isReset = prefs.getBoolean(KEY_EVENT_SYNC_RESET, true)
        if (isReset || maxTs == null) {
            return defaultStart
        }

        val resetExpiry = prefs.getLong(KEY_TODAY_EVENT_SYNC_RESET_EXPIRY, 0L)
        if (now > resetExpiry) {
            val resetStartTime = startOfDayMillis(now)
            val modifiedApps = usageDao.getModifiedAppIdsSince(resetStartTime)
            if (modifiedApps.isEmpty()) {
                usageDao.deleteEventsSince(resetStartTime)
            } else {
                usageDao.deleteEventsSinceExcluding(resetStartTime, modifiedApps)
            }
            val nextExpiry = now + FocusDefaults.EVENT_SYNC_RESET_EXPIRY_MINS * 60_000L
            prefs.edit().putLong(KEY_TODAY_EVENT_SYNC_RESET_EXPIRY, nextExpiry).apply()
            return min(maxTs, resetStartTime)
        }

        return maxTs
    }

    private fun queryUsageEventsChunk(
        usm: UsageStatsManager,
        startTime: Long,
        endTime: Long,
    ): List<EventDataEntity> {
        val events = usm.queryEvents(startTime, endTime) ?: return emptyList()
        val result = ArrayList<EventDataEntity>(256)
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val type = ev.eventType
            val pkg = ev.packageName ?: continue
            if (type == 1 || type == 2 || type == 10 || type == 12) {
                val ts = ev.timeStamp
                result.add(
                    EventDataEntity(
                        appId = pkg,
                        className = ev.className ?: "",
                        eventType = type,
                        usageTimestamp = ts,
                        usageDate = formatDate(ts),
                    ),
                )
            }
        }
        return result
    }

    private fun resolveDefaultHomePackage(): String {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return info?.activityInfo?.packageName ?: ""
    }

    private fun getOrInitInstallTime(now: Long): Long {
        val stored = prefs.getLong(KEY_FIRST_INSTALL_TIME, 0L)
        if (stored > 0L) return stored
        val pkgTime = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                ).firstInstallTime
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            }
        }.getOrDefault(now)
        prefs.edit().putLong(KEY_FIRST_INSTALL_TIME, pkgTime).apply()
        return pkgTime
    }

    private fun formatDate(ts: Long): String = synchronized(dateFormat) {
        dateFormat.format(Date(ts))
    }

    fun startOfDayMillis(ts: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(ts: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }
}

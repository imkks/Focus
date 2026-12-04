package com.focus.app.core.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.focus.app.core.config.FocusDefaults
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class ForegroundAppEvent(
    val appId: String,
    val className: String,
    val eventType: Int,
    val usageTimeStamp: Long,
)

/**
 * Ports Regain's Lxg/a.a + LW1/l UsageEvents foreground detector with
 * 45,001ms incremental cache and progressive [60, 600, 1200, 3600, 86400]s fallback.
 */
@Singleton
class ForegroundAppDetector @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var cachedApp: ForegroundAppEvent? = null
    private var lastQueryTs: Long = 0L
    private var lastFullScanTs: Long = 0L

    private val lookbackWindowsSec = listOf(60L, 600L, 1200L, 3600L, 86400L)

    @Synchronized
    fun invalidateCache() {
        cachedApp = null
        lastQueryTs = 0L
        lastFullScanTs = 0L
    }

    @Synchronized
    fun detectForegroundApp(now: Long = System.currentTimeMillis()): ForegroundAppEvent? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null

        val cached = cachedApp
        if (cached != null && lastQueryTs > 0L && now >= lastQueryTs &&
            (now - lastFullScanTs) < FocusDefaults.FOREGROUND_CACHE_FULL_REFRESH_TTL_MS
        ) {
            val deltaSec = (now - lastQueryTs) / 1000L + 2L
            if (deltaSec in 1L..300L) {
                val events = queryRawEvents(usm, now - deltaSec * 1000L, now)
                var newResumed: ForegroundAppEvent? = null
                var sawPauseForCached = false

                for (ev in events) {
                    if (ev.eventType == 1) {
                        newResumed = ev
                    } else if (ev.eventType == 2) {
                        if (newResumed != null && ev.appId == newResumed.appId) {
                            newResumed = null
                        }
                        if (ev.appId == cached.appId) {
                            sawPauseForCached = true
                        }
                    }
                }

                if (newResumed != null) {
                    cachedApp = newResumed
                    lastQueryTs = now
                    return newResumed
                }
                if (!sawPauseForCached) {
                    lastQueryTs = max(lastQueryTs, now - 15_000L)
                    return cached
                }
            }
        }

        for (windowSec in lookbackWindowsSec) {
            val events = queryRawEvents(usm, now - windowSec * 1000L, now)
            if (events.isEmpty()) continue

            val activeResumed = linkedMapOf<String, ForegroundAppEvent>()
            val distinctApps = hashSetOf<String>()
            var quickSwitchFlow: ForegroundAppEvent? = null
            var finalFlow: ForegroundAppEvent? = null

            for (ev in events) {
                distinctApps.add(ev.appId)
                finalFlow = ev
                when (ev.eventType) {
                    1 -> {
                        activeResumed[ev.appId] = ev
                        quickSwitchFlow = ev
                    }
                    2 -> activeResumed.remove(ev.appId)
                }
            }

            val normalFlow = activeResumed.values.lastOrNull()
            val candidate = normalFlow ?: (if (distinctApps.size <= 3) quickSwitchFlow else null) ?: finalFlow
            if (candidate != null && (candidate.eventType == 1 || windowSec > 600L || distinctApps.size > 3)) {
                cachedApp = candidate
                lastQueryTs = now
                lastFullScanTs = now
                return candidate
            }
        }

        return null
    }

    private fun queryRawEvents(
        usm: UsageStatsManager,
        startTime: Long,
        endTime: Long,
    ): List<ForegroundAppEvent> {
        val events = usm.queryEvents(startTime, endTime) ?: return emptyList()
        val result = ArrayList<ForegroundAppEvent>(64)
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue
            if (ev.eventType == 1 || ev.eventType == 2) {
                result.add(
                    ForegroundAppEvent(
                        appId = pkg,
                        className = ev.className ?: "",
                        eventType = ev.eventType,
                        usageTimeStamp = ev.timeStamp,
                    ),
                )
            }
        }
        return result
    }
}

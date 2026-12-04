package com.focus.app.core.usage

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.ResolvedAppUsageRow
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

/**
 * Provides boundary event lookback/lookahead around a query window so
 * UsageCalculationEngine remains pure Kotlin and unit-testable without Room.
 */
interface EventLookaroundProvider {
    suspend fun getPrevEvents(beforeTs: Long, limit: Int): List<EventDataEntity>
    suspend fun getNextEvents(afterTs: Long, limit: Int): List<EventDataEntity>
}

data class ResolvedAppUsageItem(
    val appId: String,
    val appName: String,
    val usageInMillis: Long,
    val pmUsageInMillis: Long,
    val category: AppCategory,
)

data class UsageCategorySummary(
    val totalUsageMillis: Long,
    val distractingUsageMillis: Long,
    val productiveUsageMillis: Long,
    val nonDistractingUsageMillis: Long,
    val totalUsageMins: Int,
    val distractingUsageMins: Int,
    val items: List<ResolvedAppUsageItem>,
)

/**
 * Pure Kotlin port of Regain's usage calculation algorithms:
 * - Lz1/n0.e (3-event pairing with boundary lookback/lookahead)
 * - Lz1/n0.f (Productive Mode usage interval splitting)
 * - Llh/h.u,v (PM -> PRODUCTIVE category splitting & Math.rint minute rounding)
 */
@Singleton
class UsageCalculationEngine @Inject constructor() {

    companion object {
        const val EVENT_RESUMED = 1
        const val EVENT_PAUSED = 2
        const val PM_RESUME_EVENT = 1
        const val PM_PAUSE_EVENT = 2
    }

    /**
     * Exact port of Lz1/n0.e(events, startTime, endTime).
     */
    suspend fun calculateUsage(
        events: List<EventDataEntity>,
        startTime: Long,
        endTime: Long,
        now: Long = System.currentTimeMillis(),
        lookaround: EventLookaroundProvider,
    ): Map<String, Long> {
        val clampedEnd = min(endTime, now)
        if (clampedEnd <= startTime) return emptyMap()

        if (events.isEmpty()) {
            val prev = lookaround.getPrevEvents(startTime, limit = 1)
            return if (prev.isNotEmpty() && prev[0].eventType == EVENT_RESUMED) {
                mapOf(prev[0].appId to (clampedEnd - startTime))
            } else {
                emptyMap()
            }
        }

        val usageMap = mutableMapOf<String, Long>()
        val lastResumeEventMap = mutableMapOf<String, Pair<Int, EventDataEntity>>()
        val unpairedResumeList = mutableListOf<EventDataEntity>()
        var isFirstEvent = true
        var resumeCounter = 0

        for (ev in events) {
            if (ev.usageTimestamp < startTime || ev.usageTimestamp > clampedEnd) continue
            val key = "${ev.appId}-${ev.className}"

            if (ev.eventType == EVENT_RESUMED) {
                resumeCounter++
                unpairedResumeList.add(ev)
                lastResumeEventMap[key] = Pair(resumeCounter, ev)
                isFirstEvent = false
            } else if (ev.eventType == EVENT_PAUSED) {
                if (isFirstEvent) {
                    val prev3 = lookaround.getPrevEvents(
                        beforeTs = startTime,
                        limit = FocusDefaults.EVENT_USAGE_LOOKBACK_LIMIT,
                    )
                    val match = prev3.firstOrNull {
                        it.appId == ev.appId && it.className == ev.className
                    }
                    if (match != null && match.eventType == EVENT_RESUMED) {
                        val delta = ev.usageTimestamp - max(startTime, match.usageTimestamp)
                        if (delta > 0L) {
                            usageMap[ev.appId] = (usageMap[ev.appId] ?: 0L) + delta
                        }
                    }
                    isFirstEvent = false
                }

                val entry = lastResumeEventMap[key]
                if (entry != null) {
                    val lastResume = entry.second
                    if ((resumeCounter - entry.first) < FocusDefaults.EVENT_USAGE_LOOKBACK_LIMIT) {
                        val delta = ev.usageTimestamp - lastResume.usageTimestamp
                        if (delta > 0L) {
                            usageMap[lastResume.appId] = (usageMap[lastResume.appId] ?: 0L) + delta
                        }
                        unpairedResumeList.remove(lastResume)
                    }
                }
                lastResumeEventMap.remove(key)
            }
        }

        for (resume in unpairedResumeList) {
            val next = lookaround.getNextEvents(afterTs = resume.usageTimestamp, limit = 1)
            val updatedEnd: Long? = when {
                next.isEmpty() -> clampedEnd
                next[0].eventType == EVENT_RESUMED ||
                    (next[0].appId == resume.appId && next[0].className == resume.className) ->
                    min(clampedEnd, next[0].usageTimestamp)
                else -> null
            }
            if (updatedEnd != null && updatedEnd > resume.usageTimestamp) {
                usageMap[resume.appId] =
                    (usageMap[resume.appId] ?: 0L) + (updatedEnd - resume.usageTimestamp)
            }
        }

        return usageMap
    }

    /**
     * Exact port of Lz1/n0.f(appId, events, pmEvents, latestPmEvent, startTime, endTime).
     */
    suspend fun calculatePmUsage(
        appId: String,
        events: List<EventDataEntity>,
        pmEvents: List<ProductiveModeEventEntity>,
        latestPmEvent: ProductiveModeEventEntity?,
        startTime: Long,
        endTime: Long,
        now: Long = System.currentTimeMillis(),
        lookaround: EventLookaroundProvider,
    ): Long {
        if (!isPmEligibleApp(appId)) return 0L
        val clampedEnd = min(endTime, now)
        if (clampedEnd <= startTime) return 0L

        if (pmEvents.isEmpty()) {
            return if (latestPmEvent?.eventType == PM_RESUME_EVENT) {
                calculateUsage(events, startTime, clampedEnd, now, lookaround)[appId] ?: 0L
            } else {
                0L
            }
        }

        val intervals = mutableListOf<Pair<Long, Long>>()
        var openPmStart: Long? = null

        for (pmEvent in pmEvents) {
            val ts = pmEvent.usageTimestamp.coerceIn(startTime, clampedEnd)
            when (pmEvent.eventType) {
                PM_RESUME_EVENT -> if (openPmStart == null) openPmStart = ts
                PM_PAUSE_EVENT -> {
                    val segStart = openPmStart ?: startTime
                    if (ts > segStart) {
                        intervals.add(segStart to ts)
                    }
                    openPmStart = null
                }
            }
        }

        if (openPmStart != null && clampedEnd > openPmStart) {
            intervals.add(openPmStart to clampedEnd)
        }

        var pmTotal = 0L
        for ((segStart, segEnd) in intervals) {
            val filtered = events.filter {
                it.appId == appId && it.usageTimestamp in segStart..segEnd
            }
            pmTotal += calculateUsage(filtered, segStart, segEnd, now, lookaround)[appId] ?: 0L
        }
        return pmTotal
    }

    /**
     * Exact port of Llh/h.u & v:
     * - Excludes IGNORE_APP_USAGE from summary totals
     * - Splits Productive Mode usage on eligible apps into PRODUCTIVE category
     * - Rounds total and distracting minutes with Math.rint(ms / 60000.0).toInt()
     */
    fun computeCategorySummary(rows: List<ResolvedAppUsageRow>): UsageCategorySummary {
        var totalMs = 0L
        var distractingMs = 0L
        var productiveMs = 0L
        var nonDistractingMs = 0L

        val resolvedItems = rows.map { row ->
            val cat = AppCategory.fromRaw(row.category)
            val clampedPm = min(max(0L, row.pmUsageInMillis), max(0L, row.usageInMillis))
            val total = max(0L, row.usageInMillis)

            if (cat != AppCategory.IGNORE_APP_USAGE) {
                totalMs += total
                val pmEligible = clampedPm > 0L && cat != AppCategory.PRODUCTIVE && isPmEligibleApp(row.appId)
                val nonPmMs = if (pmEligible) total - clampedPm else total
                val extraProdMs = if (pmEligible) clampedPm else 0L

                when (cat) {
                    AppCategory.DISTRACTING -> distractingMs += nonPmMs
                    AppCategory.PRODUCTIVE -> productiveMs += nonPmMs
                    AppCategory.NON_DISTRACTING -> nonDistractingMs += nonPmMs
                    AppCategory.IGNORE_APP_USAGE -> Unit
                }
                productiveMs += extraProdMs
            }

            ResolvedAppUsageItem(
                appId = row.appId,
                appName = row.appName,
                usageInMillis = total,
                pmUsageInMillis = clampedPm,
                category = cat,
            )
        }

        return UsageCategorySummary(
            totalUsageMillis = totalMs,
            distractingUsageMillis = distractingMs,
            productiveUsageMillis = productiveMs,
            nonDistractingUsageMillis = nonDistractingMs,
            totalUsageMins = roundMillisToMinutes(totalMs),
            distractingUsageMins = roundMillisToMinutes(distractingMs),
            items = resolvedItems,
        )
    }

    fun isPmEligibleApp(appId: String): Boolean {
        return appId in FocusDefaults.YOUTUBE_PACKAGES || appId in FocusDefaults.BROWSER_PACKAGES
    }

    fun roundMillisToMinutes(ms: Long): Int = java.lang.Math.rint(ms / 60_000.0).toInt()
}

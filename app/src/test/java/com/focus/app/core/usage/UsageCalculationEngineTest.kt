package com.focus.app.core.usage

import com.focus.app.core.database.dao.ResolvedAppUsageRow
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageCalculationEngineTest {

    private val engine = UsageCalculationEngine()

    private class FakeLookaround(
        private val prev: List<EventDataEntity> = emptyList(),
        private val next: List<EventDataEntity> = emptyList(),
    ) : EventLookaroundProvider {
        override suspend fun getPrevEvents(beforeTs: Long, limit: Int): List<EventDataEntity> {
            return prev.filter { it.usageTimestamp < beforeTs }
                .sortedByDescending { it.usageTimestamp }
                .take(limit)
        }

        override suspend fun getNextEvents(afterTs: Long, limit: Int): List<EventDataEntity> {
            return next.filter { it.usageTimestamp > afterTs }
                .sortedBy { it.usageTimestamp }
                .take(limit)
        }
    }

    private fun ev(app: String, cls: String, type: Int, ts: Long) = EventDataEntity(
        id = ts,
        appId = app,
        className = cls,
        eventType = type,
        usageTimestamp = ts,
        usageDate = "2026-12-04",
    )

    @Test
    fun `standard resume and pause pairs correctly`() = runTest {
        val events = listOf(
            ev("com.ig", "Main", 1, 10_000L),
            ev("com.ig", "Main", 2, 70_000L),
            ev("com.yt", "Watch", 1, 80_000L),
            ev("com.yt", "Watch", 2, 110_000L),
        )
        val result = engine.calculateUsage(events, 0L, 200_000L, 200_000L, FakeLookaround())
        assertEquals(60_000L, result["com.ig"])
        assertEquals(30_000L, result["com.yt"])
    }

    @Test
    fun `empty window credits full window when previous event was resume`() = runTest {
        val lookaround = FakeLookaround(
            prev = listOf(ev("com.yt", "Watch", 1, 500L)),
        )
        val result = engine.calculateUsage(emptyList(), 1_000L, 10_000L, 6_000L, lookaround)
        assertEquals(5_000L, result["com.yt"])
    }

    @Test
    fun `first event pause looks back up to 3 events`() = runTest {
        val lookaround = FakeLookaround(
            prev = listOf(
                ev("com.yt", "Watch", 1, 800L),
                ev("com.other", "A", 2, 900L),
                ev("com.other2", "B", 2, 950L),
            ),
        )
        val events = listOf(ev("com.yt", "Watch", 2, 2_500L))
        val result = engine.calculateUsage(events, 1_000L, 5_000L, 5_000L, lookaround)
        assertEquals(1_500L, result["com.yt"])
    }

    @Test
    fun `3 or more intervening resumes skips stale pairing`() = runTest {
        val events = listOf(
            ev("com.yt", "Watch", 1, 1_000L), // resumeCounter = 1
            ev("com.a", "A", 1, 2_000L),      // 2
            ev("com.b", "B", 1, 3_000L),      // 3
            ev("com.c", "C", 1, 4_000L),      // 4 -> diff = 3 (not < 3)
            ev("com.yt", "Watch", 2, 5_000L),
        )
        val lookaround = FakeLookaround(
            next = listOf(ev("com.d", "D", 2, 6_000L)), // unmatched next pause -> null
        )
        val result = engine.calculateUsage(events, 0L, 10_000L, 10_000L, lookaround)
        assertNull(result["com.yt"])
    }

    @Test
    fun `unpaired resume uses next resume or clamped end`() = runTest {
        val events = listOf(
            ev("com.yt", "Watch", 1, 1_000L),
        )
        val lookaround = FakeLookaround(
            next = listOf(ev("com.ig", "Main", 1, 4_000L)),
        )
        val result = engine.calculateUsage(events, 0L, 10_000L, 10_000L, lookaround)
        assertEquals(3_000L, result["com.yt"])
    }

    @Test
    fun `pm usage splits into productive and ignore is excluded from totals`() = runTest {
        val events = listOf(
            ev("com.google.android.youtube", "Watch", 1, 10_000L),
            ev("com.google.android.youtube", "Watch", 2, 130_000L),
        )
        val pmEvents = listOf(
            ProductiveModeEventEntity("com.google.android.youtube", 1, 40_000L, "2026-12-04"),
            ProductiveModeEventEntity("com.google.android.youtube", 2, 100_000L, "2026-12-04"),
        )
        val pmMs = engine.calculatePmUsage(
            appId = "com.google.android.youtube",
            events = events,
            pmEvents = pmEvents,
            latestPmEvent = null,
            startTime = 0L,
            endTime = 200_000L,
            now = 200_000L,
            lookaround = FakeLookaround(prev = events, next = events),
        )
        assertEquals(60_000L, pmMs)

        val summary = engine.computeCategorySummary(
            listOf(
                ResolvedAppUsageRow("com.google.android.youtube", "YouTube", 120_000L, pmMs, "distracting"),
                ResolvedAppUsageRow("com.launcher", "Launcher", 300_000L, 0L, "ignore_app_usage"),
            ),
        )
        assertEquals(120_000L, summary.totalUsageMillis)
        assertEquals(60_000L, summary.distractingUsageMillis)
        assertEquals(60_000L, summary.productiveUsageMillis)
        assertEquals(2, summary.totalUsageMins)
        assertEquals(1, summary.distractingUsageMins)
    }
}

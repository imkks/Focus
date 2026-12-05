package com.focus.app.core.limits

import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.monitor.ActiveFocusSessionSnapshot
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.OverlayDecisionEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLimitAndDoomScrollEngineTest {

    private val doomScrollEngine = DoomScrollEngine()
    private val appLimitEngine = AppLimitEngine(doomScrollEngine)
    private val decisionEngine = OverlayDecisionEngine(appLimitEngine)

    private fun baseLimit(
        appId: String = "com.instagram.android",
        limitMins: Int = 30,
        difficulty: String = "NORMAL",
        snoozeStart: Long? = null,
        snoozeSelectedMs: Long? = null,
        snoozeExpiry: Long? = null,
        ignoreExpiry: Long? = null,
        strictMode: Boolean = false,
    ) = AppLimitEntity(
        appId = appId,
        appLimitMins = limitMins,
        enabled = true,
        difficulty = difficulty,
        streakStartTimestamp = 1_000L,
        snoozeStartTime = snoozeStart,
        snoozeSelectedTimeMs = snoozeSelectedMs,
        snoozeExpiryTime = snoozeExpiry,
        ignoreLimitExpiryTime = ignoreExpiry,
        createdAt = 1_000L,
        euTotal = appLimitEngine.computeEuTotal(limitMins),
        euTodayResetExpiry = 100_000_000L,
        isStrictModeEnabled = strictMode,
    )

    @Test
    fun `doom scroll thresholds return 7 5 3 0 and respect 30m cooldown`() {
        val now = 10_000_000L
        assertEquals(7, doomScrollEngine.computeWaitTimeSecs(10 * 60_000L, 25 * 60_000L, 60, now, 0L))
        assertEquals(5, doomScrollEngine.computeWaitTimeSecs(10 * 60_000L, 17 * 60_000L, 60, now, 0L))
        assertEquals(3, doomScrollEngine.computeWaitTimeSecs(10 * 60_000L, 9 * 60_000L, 60, now, 0L))
        assertEquals(0, doomScrollEngine.computeWaitTimeSecs(5 * 60_000L, 5 * 60_000L, 60, now, 0L))
        assertEquals(7, doomScrollEngine.computeWaitTimeSecs(60 * 60_000L, 2 * 60_000L, 60, now, 0L))
        assertEquals(0, doomScrollEngine.computeWaitTimeSecs(60 * 60_000L, 25 * 60_000L, 60, now, now + 10_000L))
    }

    @Test
    fun `eu total and snooze chips and suggested limit match Regain rules`() {
        assertEquals(1, appLimitEngine.computeEuTotal(30))
        assertEquals(2, appLimitEngine.computeEuTotal(60))
        assertEquals(3, appLimitEngine.computeEuTotal(90))
        assertEquals(4, appLimitEngine.computeEuTotal(120))
        assertEquals(5, appLimitEngine.computeEuTotal(180))

        val chipsLow = appLimitEngine.computeSnoozeChips(limitLeftMs = 60_000L, isIgnoreLimitActive = false)
        assertEquals(listOf(1, 2, 5, 10, 20), chipsLow.map { it.minutes })
        assertEquals(1_000L, chipsLow.first().waitTimeMillis)

        val chipsNormal = appLimitEngine.computeSnoozeChips(limitLeftMs = 600_000L, isIgnoreLimitActive = false)
        assertEquals(listOf(2, 5, 10, 20), chipsNormal.map { it.minutes })
        assertEquals(7_000L, chipsNormal.last().waitTimeMillis)

        // Past days: 60m * 0.75 = 45m -> ceil to 20m = 60m
        assertEquals(60, appLimitEngine.computeSuggestedLimitMins(listOf(60 * 60_000L, 60 * 60_000L)))
        assertEquals(20, appLimitEngine.computeSuggestedLimitMins(listOf(10 * 60_000L)))
    }

    @Test
    fun `normal limit shows first overlay then 11s fast path skips then LE overlay when reached`() = runTest {
        val now = 1_700_000_000_000L
        val nextMidnight = now + 10_000_000L

        val firstDecision = appLimitEngine.evaluateLimit(
            limit = baseLimit(limitMins = 30),
            now = now,
            nextMidnightMs = nextMidnight,
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(5 * 60_000L, 5 * 60_000L) },
            queryUsageSinceMs = { 0L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.SHOW_GAME_OVERLAY, firstDecision.action)
        assertEquals(0, firstDecision.openWaitTimeSecs)

        val fastPathDecision = appLimitEngine.evaluateLimit(
            limit = baseLimit(
                limitMins = 30,
                snoozeStart = now - 60_000L,
                snoozeSelectedMs = 300_000L,
                snoozeExpiry = now + 60_000L,
            ),
            now = now,
            nextMidnightMs = nextMidnight,
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(5 * 60_000L, 5 * 60_000L) },
            queryUsageSinceMs = { 0L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.DO_NOTHING, fastPathDecision.action)

        val exceededDecision = appLimitEngine.evaluateLimit(
            limit = baseLimit(
                limitMins = 30,
                snoozeStart = now - 400_000L,
                snoozeSelectedMs = 300_000L,
            ),
            now = now,
            nextMidnightMs = nextMidnight,
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(31 * 60_000L, 25 * 60_000L) },
            queryUsageSinceMs = { 320_000L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.SHOW_LE_OVERLAY, exceededDecision.action)
    }

    @Test
    fun `overlay decision engine enforces launcher blocking and strict limit under focus`() = runTest {
        assertTrue(
            decisionEngine.isLauncherOrRecentsBlocked(
                appId = "com.miui.home.launcher",
                className = "Launcher",
                ownPkg = "com.focus.app",
                isFocusActive = true,
                isLauncherBlocked = true,
            ),
        )
        assertFalse(
            decisionEngine.isLauncherOrRecentsBlocked(
                appId = "com.miui.home.launcher",
                className = "Launcher",
                ownPkg = "com.focus.app",
                isFocusActive = true,
                isLauncherBlocked = false,
            ),
        )

        val now = 1_700_000_000_000L
        val strictDuringFocus = decisionEngine.evaluate(
            appId = "com.instagram.android",
            className = "MainActivity",
            ownPkg = "com.focus.app",
            eventTs = now - 5_000L,
            now = now,
            nextMidnightMs = now + 10_000_000L,
            isGlobalPaused = false,
            focusSession = ActiveFocusSessionSnapshot(isActive = true),
            isStandalonePmEnabledForApp = false,
            appLimit = baseLimit(strictMode = true, limitMins = 10),
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(11 * 60_000L, 11 * 60_000L) },
            queryUsageSinceMs = { 0L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.SHOW_LE_OVERLAY, strictDuringFocus.action)
    }

    @Test
    fun `monitor state cooldown allows re-trigger after snooze and fresh restricted event is handled`() = runTest {
        val stateHolder = MonitorStateHolder()
        val now = 100_000L
        assertTrue(stateHolder.canLaunchOverlay("com.instagram.android", now))
        stateHolder.markOverlayLaunched("com.instagram.android", now)
        assertFalse(stateHolder.canLaunchOverlay("com.instagram.android", now + 1_000L))
        assertTrue(stateHolder.canLaunchOverlay("com.instagram.android", now + 3_000L))
        stateHolder.isOverlayCurrentlyVisible = true
        assertFalse(stateHolder.canLaunchOverlay("com.instagram.android", now + 10_000L))

        val freshRestricted = decisionEngine.evaluate(
            appId = "com.google.android.youtube",
            className = "WatchActivity",
            ownPkg = "com.focus.app",
            eventTs = now,
            now = now,
            nextMidnightMs = now + 86_400_000L,
            isGlobalPaused = false,
            focusSession = ActiveFocusSessionSnapshot(
                isActive = true,
                restrictedApps = setOf("com.google.android.youtube"),
            ),
            isStandalonePmEnabledForApp = false,
            appLimit = null,
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(0L, 0L) },
            queryUsageSinceMs = { 0L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.HANDLE_FT_BLOCK_SHORTS, freshRestricted.action)

        // SETTINGS_APP_LOCK_TOKENS returns DO_NOTHING instead of blocking biometric/app lock prompts
        val lockPrompt = decisionEngine.evaluate(
            appId = "com.android.settings",
            className = "com.oplus.appunlock.BiometricConfirmActivity",
            ownPkg = "com.focus.app",
            eventTs = now,
            now = now,
            nextMidnightMs = now + 86_400_000L,
            isGlobalPaused = false,
            focusSession = ActiveFocusSessionSnapshot(isActive = false),
            isStandalonePmEnabledForApp = false,
            appLimit = baseLimit(appId = "com.android.settings"),
            regaCooldownExpiryMs = 0L,
            queryTodayUsageMs = { Pair(0L, 0L) },
            queryUsageSinceMs = { 0L },
            onUpdateSnoozeExpiry = {},
        )
        assertEquals(OverlayAction.DO_NOTHING, lockPrompt.action)

        // Independent 20m / 10m doom-scroll windows trigger 5s / 3s wait times and SHOW_GAME_REGA_OVERLAY
        assertEquals(5, doomScrollEngine.computeWaitTimeSecs(10 * 60_000L, 0L, 60, now, 0L, recent20MinUsageMs = 17 * 60_000L, recent10MinUsageMs = 0L))
        assertEquals(3, doomScrollEngine.computeWaitTimeSecs(10 * 60_000L, 0L, 60, now, 0L, recent20MinUsageMs = 0L, recent10MinUsageMs = 9 * 60_000L))
    }
}

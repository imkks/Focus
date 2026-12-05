package com.focus.app.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.entity.PMChannelEventDataEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import com.focus.app.core.focus.AppRestrictionType
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.effectiveRestrictions
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.core.limits.OverlayAction
import com.focus.app.core.monitor.ForegroundAppDetector
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.OverlayDecisionEngine
import com.focus.app.core.usage.PhoneLockUnlockReceiver
import com.focus.app.core.usage.UsageSyncManager
import com.focus.app.feature.blocking.BlockProtectionActivity
import com.focus.app.feature.blocking.ContentBlockActivity
import com.focus.app.feature.focus.FTOverlayActivity
import com.focus.app.feature.limits.OverlayActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Port of Regain's MyMonitorInAppBlockService:
 * - onAccessibilityEvent is a no-op; driven by 900ms coroutine loop
 * - Stamps accessibilityLastHeartBeat so FocusMonitorService yields
 * - Enforces Split-Screen/Floating-Window, Uninstall/Admin Protection,
 *   App Limits, Shorts/Reels/Spotlight, 8-Browser Website Blocking (4-stage exit),
 *   and YouTube/Browser Productive Mode.
 */
@AndroidEntryPoint
class FocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector
    @Inject lateinit var overlayDecisionEngine: OverlayDecisionEngine
    @Inject lateinit var spatialBucketingEngine: SpatialBucketingEngine
    @Inject lateinit var shortsDetectionEngine: ShortsDetectionEngine
    @Inject lateinit var websiteBlockerEngine: WebsiteBlockerEngine
    @Inject lateinit var productiveModeEngine: ProductiveModeEngine
    @Inject lateinit var antiBypassEngine: AntiBypassEngine
    @Inject lateinit var appLimitDao: AppLimitDao
    @Inject lateinit var blockingDao: BlockingDao
    @Inject lateinit var featureStatusDao: FeatureStatusDao
    @Inject lateinit var focusDao: FocusDao
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var usageSyncManager: UsageSyncManager
    @Inject lateinit var phoneLockUnlockReceiver: PhoneLockUnlockReceiver
    @Inject lateinit var monitorStateHolder: MonitorStateHolder
    @Inject lateinit var overlayWindowManager: com.focus.app.core.monitor.OverlayWindowManager
    @Inject lateinit var prefs: SharedPreferences

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var lastShortsOverlayTs = 0L
    private var lastProtectionOverlayTs = 0L
    private var lastShortsNumbers: List<Double> = emptyList()
    private var shortsFirstReelSeen = false
    private var lastPmAppId: String? = null
    private var lastLoggedTickPkg: String? = null
    @Volatile private var lastWindowPkg: String? = null
    @Volatile private var lastWindowClass: String = ""
    @Volatile private var lastWindowTs: Long = 0L
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    companion object {
        private const val TAG = "FocusBlock"
        const val FEATURE_PM_YOUTUBE = "PM_YT"
        const val FEATURE_PM_BROWSER = "PM_BROWSER"
        private const val MINI_PLAYER_CLOSE_ID = "com.google.android.youtube:id/floaty_close_button"
        private const val MINI_PLAYER_MODERN_CLOSE_ID = "com.google.android.youtube:id/modern_miniplayer_close"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank() && pkg != packageName && pkg != "com.android.systemui") {
                lastWindowPkg = pkg
                lastWindowClass = event.className?.toString().orEmpty()
                lastWindowTs = System.currentTimeMillis()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayWindowManager.accessibilityWindowManager = getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
        startPollingLoop()
    }

    override fun onDestroy() {
        overlayWindowManager.accessibilityWindowManager = null
        loopJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun startPollingLoop() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            while (isActive) {
                val now = System.currentTimeMillis()
                monitorStateHolder.accessibilityLastHeartBeat = now
                val screenOn = powerManager?.isInteractive ?: !phoneLockUnlockReceiver.isScreenOff
                if (screenOn && !monitorStateHolder.isGlobalPaused) {
                    runCatching { tick(now) }
                        .onFailure { Log.e(TAG, "Accessibility tick error", it) }
                }
                delay(FocusDefaults.CHECK_APP_INTERVAL_MS)
            }
        }
    }

    private suspend fun tick(now: Long) {
        // 1. Split-screen / floating-window protection
        if (checkWindowBypass(now)) return

        val liveRootPkg = withContext(Dispatchers.Main) {
            runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        }
        val usageEvent = foregroundAppDetector.detectForegroundApp(now)

        val resolvedPkg = when {
            !liveRootPkg.isNullOrBlank() &&
                liveRootPkg != packageName &&
                liveRootPkg != "com.android.systemui" -> liveRootPkg
            usageEvent != null && usageEvent.eventType != 2 -> usageEvent.appId
            !lastWindowPkg.isNullOrBlank() && (now - lastWindowTs) < 10_000L -> lastWindowPkg!!
            else -> return
        }
        if (resolvedPkg == packageName) return
        val appId = resolvedPkg
        val resolvedClass = if (usageEvent?.appId == appId && usageEvent.className.isNotBlank()) {
            usageEvent.className
        } else if (lastWindowPkg == appId) {
            lastWindowClass
        } else {
            ""
        }
        val eventTs = if (usageEvent?.appId == appId) usageEvent.usageTimeStamp else lastWindowTs

        // Close PM event & hide PM floating pill if user switched away from previous PM app
        if (lastPmAppId != null && lastPmAppId != appId) {
            recordPmEvent(lastPmAppId!!, 2, now)
            lastPmAppId = null
            com.focus.app.feature.blocking.PMFloatingButtonService.hide(this)
        }

        // 2. Uninstall / Device Admin settings page protection
        if (antiBypassEngine.isProtectedSettingsPackage(appId) && checkProtectedSettingsPage(now)) {
            return
        }

        // 3. Evaluate App Limits & Focus priority
        val appLimit = appLimitDao.getByAppId(appId)
        val nextMidnight = usageSyncManager.endOfDayMillis(now) + 1L
        if (appLimit != null && now > appLimit.euTodayResetExpiry) {
            appLimitDao.resetEuToday(appLimit.appId, nextMidnight)
        }
        val refreshedLimit = if (appLimit != null) appLimitDao.getByAppId(appId) else null
        val regaCooldown = prefs.getLong("rega_overlay_expiry_time", 0L)
        val focusSnapshot = focusRepository.getActiveFocusSessionSnapshot(now)

        val decision = overlayDecisionEngine.evaluate(
            appId = appId,
            className = resolvedClass,
            ownPkg = packageName,
            eventTs = eventTs,
            now = now,
            nextMidnightMs = nextMidnight,
            isGlobalPaused = monitorStateHolder.isGlobalPaused,
            focusSession = focusSnapshot,
            isStandalonePmEnabledForApp = isProductiveModeEnabledFor(appId),
            appLimit = refreshedLimit,
            regaCooldownExpiryMs = regaCooldown,
            queryTodayUsageMs = {
                val todayStart = usageSyncManager.startOfDayMillis(now)
                val todayMs = usageSyncManager.queryAppUsageInWindow(appId, todayStart, now)
                val recentStart = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[0] * 60_000L)
                val recentMs = usageSyncManager.queryAppUsageInWindow(appId, recentStart, now)
                Pair(todayMs, recentMs)
            },
            queryUsageSinceMs = { sinceTs ->
                usageSyncManager.queryAppUsageInWindow(appId, sinceTs, now)
            },
            onUpdateSnoozeExpiry = { newExpiry ->
                appLimitDao.updateSnoozeExpiry(appId, newExpiry)
            },
            showLrRegaOverlay = true,
            queryRecent20And10UsageMs = {
                val todayStart = usageSyncManager.startOfDayMillis(now)
                val start20 = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[1] * 60_000L)
                val start10 = maxOf(todayStart, now - FocusDefaults.DOOM_SCROLL_MINUTES[2] * 60_000L)
                Pair(
                    usageSyncManager.queryAppUsageInWindow(appId, start20, now),
                    usageSyncManager.queryAppUsageInWindow(appId, start10, now),
                )
            },
        )

        if (decision.showActiveBlockFloatingBubble) {
            com.focus.app.feature.limits.ActiveBlocksFloatingButtonService.show(this, decision.appId)
        } else {
            com.focus.app.feature.limits.ActiveBlocksFloatingButtonService.hide(this)
        }

        when (decision.action) {
            OverlayAction.HIDE_FT_OVERLAY -> com.focus.app.feature.focus.FTOverlayService.hide(this)
            OverlayAction.MINIMIZE_FT_OVERLAY -> com.focus.app.feature.focus.FTOverlayService.show(this)
            else -> if (!focusSnapshot.isActive) {
                com.focus.app.feature.focus.FTOverlayService.hide(this)
            }
        }

        if (decision.action != OverlayAction.DO_NOTHING || appId != lastLoggedTickPkg) {
            lastLoggedTickPkg = appId
            Log.d(
                TAG,
                "A11y decision pkg=$appId action=${decision.action} focus=${focusSnapshot.isActive} " +
                    "limitMins=${refreshedLimit?.appLimitMins} canLaunch=${monitorStateHolder.canLaunchOverlay(appId, now)}",
            )
        }

        if (decision.action == OverlayAction.SHOW_FT_OVERLAY) {
            if (monitorStateHolder.canLaunchOverlay(decision.appId, now)) {
                monitorStateHolder.markOverlayLaunched(decision.appId, now)
                exitVideoPlayerBeforeBlock(decision.appId)
                launchOverlayOnMain(
                    intent = FTOverlayActivity.createIntent(this, decision.appId),
                )
            }
            return
        }

        if (monitorStateHolder.canLaunchOverlay(decision.appId, now) &&
            (decision.action == OverlayAction.SHOW_GAME_OVERLAY ||
                decision.action == OverlayAction.SHOW_GAME_REGA_OVERLAY ||
                decision.action == OverlayAction.SHOW_LE_OVERLAY)
        ) {
            monitorStateHolder.markOverlayLaunched(decision.appId, now)
            if (decision.action == OverlayAction.SHOW_LE_OVERLAY) {
                exitVideoPlayerBeforeBlock(decision.appId)
            }
            launchOverlayOnMain(
                intent = OverlayActivity.createIntent(
                    context = this,
                    appId = decision.appId,
                    action = decision.action,
                    todayUsageMs = decision.todayUsageMs,
                    limitLeftMs = decision.limitLeftMs,
                    openWaitTimeSecs = decision.openWaitTimeSecs,
                    isIgnoreLimitActive = decision.isIgnoreLimitActive,
                ),
            )
            return
        }

        val (nodes, pivotSelected) = collectWindowNodes()
        if (nodes.isEmpty()) return

        val metrics = resources.displayMetrics
        val spatialMap = spatialBucketingEngine.buildSpatialMap(
            nodes = nodes,
            screenWidthPx = metrics.widthPixels,
            windowRightPx = metrics.widthPixels,
            pivotFirstButtonSelected = pivotSelected,
        )

        val ftRestrictions = if (decision.action == OverlayAction.HANDLE_FT_BLOCK_SHORTS ||
            decision.action == OverlayAction.HANDLE_BROWSER_PRODUCTIVE_MODE
        ) {
            effectiveRestrictions(
                focusDao.getRestrictionsForApp(appId)
                    .mapNotNull { AppRestrictionType.fromString(it.restrictionType) }
                    .toSet(),
            )
        } else {
            emptySet()
        }

        // 4. Shorts / Reels / Spotlight Blocker
        if (checkShortsBlocking(
                appId = appId,
                spatialMap = spatialMap,
                now = now,
                forceEnable = AppRestrictionType.YOUTUBE_SHORTS in ftRestrictions,
            )
        ) {
            return
        }

        // 5. 8-Browser Website & Short-Form Path Blocker
        if (appId in FocusDefaults.BROWSER_PACKAGES &&
            checkWebsiteBlocking(
                appId = appId,
                nodes = nodes,
                now = now,
                forceEnableYtShorts = AppRestrictionType.YOUTUBE_SHORTS in ftRestrictions,
            )
        ) {
            return
        }

        // 6. YouTube / Browser Productive (Study) Mode
        if (decision.action == OverlayAction.HANDLE_PRODUCTIVE_MODE ||
            decision.action == OverlayAction.HANDLE_BROWSER_PRODUCTIVE_MODE ||
            AppRestrictionType.YOUTUBE_HOMEPAGE in ftRestrictions ||
            AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS in ftRestrictions
        ) {
            handleProductiveMode(appId, spatialMap, nodes, now)
        }
    }

    private suspend fun checkWindowBypass(now: Long): Boolean {
        val splitEnabled = featureStatusDao.getById(AntiBypassEngine.FEATURE_BLOCK_SPLIT_SCREEN)?.isEnabled == true
        val floatEnabled = featureStatusDao.getById(AntiBypassEngine.FEATURE_BLOCK_FLOATING_WINDOW)?.isEnabled == true
        if (!splitEnabled && !floatEnabled) return false

        val boundsList = withContext(Dispatchers.Main) {
            val rect = Rect()
            windows.orEmpty().mapNotNull { w ->
                w.getBoundsInScreen(rect)
                val pkg = w.root?.packageName?.toString()
                SimpleWindowBounds(pkg, w.type, rect.left, rect.top, rect.right, rect.bottom)
            }
        }
        val metrics = resources.displayMetrics
        val bypass = antiBypassEngine.detectWindowBypass(
            windows = boundsList,
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            ownPackageName = packageName,
        )
        val shouldTrigger = (bypass == WindowBypassType.SPLIT_SCREEN && splitEnabled) ||
            (bypass == WindowBypassType.FLOATING_WINDOW && floatEnabled)
        if (shouldTrigger && (now - lastProtectionOverlayTs) > 2_000L) {
            lastProtectionOverlayTs = now
            launchOverlayOnMain(
                intent = BlockProtectionActivity.createIntent(
                    context = this,
                    reason = if (bypass == WindowBypassType.SPLIT_SCREEN) {
                        "Split-Screen Protection Active"
                    } else {
                        "Floating Window Protection Active"
                    },
                ),
                goHomeFirst = true,
            )
            return true
        }
        return false
    }

    private suspend fun checkProtectedSettingsPage(now: Long): Boolean {
        val upEnabled = featureStatusDao.getById(AntiBypassEngine.FEATURE_UNINSTALL_PROTECTION)?.isEnabled == true
        if (!upEnabled) return false
        val (nodes, _) = collectWindowNodes()
        val texts = nodes.mapNotNull { it.label }
        val appLabel = applicationInfo.loadLabel(packageManager).toString()
        val isProtected = antiBypassEngine.isAppInfoProtectionPage(texts, appLabel) ||
            antiBypassEngine.isDeviceAdminProtectionPage(texts, appLabel)
        if (isProtected && (now - lastProtectionOverlayTs) > 2_000L) {
            lastProtectionOverlayTs = now
            withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_BACK) }
            launchOverlayOnMain(
                BlockProtectionActivity.createIntent(
                    context = this,
                    reason = "Uninstall & Permission Protection Active",
                ),
            )
            return true
        }
        return false
    }

    private suspend fun checkShortsBlocking(
        appId: String,
        spatialMap: SpatialGroupMap,
        now: Long,
        forceEnable: Boolean = false,
    ): Boolean {
        val featureId = shortsDetectionEngine.featureIdForPackage(appId) ?: return false
        val status = featureStatusDao.getById(featureId)
        if (!forceEnable && status?.isEnabled != true) return false

        val result = shortsDetectionEngine.detectShortForm(appId, spatialMap)
        if (!result.detected) {
            shortsFirstReelSeen = false
            lastShortsNumbers = emptyList()
            return false
        }

        val difficulty = AppLimitDifficulty.fromRaw(status?.difficultyLevel)
        if (difficulty == AppLimitDifficulty.EASY) {
            if (!shortsFirstReelSeen) {
                shortsFirstReelSeen = true
                lastShortsNumbers = result.numbers
                return false
            }
            val scrolled = shortsDetectionEngine.hasScrolled(lastShortsNumbers, result.numbers)
            if (!scrolled) return false
            lastShortsNumbers = result.numbers
        }

        if ((now - lastShortsOverlayTs) < FocusDefaults.SHORTS_OVERLAY_COOLDOWN_MS) return true
        lastShortsOverlayTs = now
        shortsFirstReelSeen = false
        lastShortsNumbers = emptyList()

        exitVideoPlayerBeforeBlock(appId)
        launchOverlayOnMain(
            ContentBlockActivity.createIntent(
                context = this,
                title = "Short-Form Content Blocked",
                subtitle = "Reels / Shorts / Spotlight blocking is enabled.",
                appId = appId,
                blockKind = ContentBlockActivity.KIND_SHORTS,
                targetValue = featureId,
            ),
        )
        return true
    }

    private suspend fun checkWebsiteBlocking(
        appId: String,
        nodes: List<SimpleNode>,
        now: Long,
        forceEnableYtShorts: Boolean = false,
    ): Boolean {
        val rawUrl = websiteBlockerEngine.extractRawUrlFromNodes(appId, nodes) ?: return false

        val shortFeatureId = websiteBlockerEngine.detectBrowserShortFormFeature(rawUrl)
        if (shortFeatureId != null) {
            val shortEnabled = featureStatusDao.getById(shortFeatureId)?.isEnabled == true ||
                (forceEnableYtShorts && shortFeatureId == ShortsDetectionEngine.FEATURE_YOUTUBE_SHORTS)
            if (shortEnabled) {
                performCoveredWebsiteExit(appId)
                launchOverlayOnMain(
                    ContentBlockActivity.createIntent(
                        context = this,
                        title = "Short-Form Content Blocked",
                        subtitle = "Blocked in browser ($rawUrl)",
                        appId = appId,
                        blockKind = ContentBlockActivity.KIND_SHORTS,
                        targetValue = shortFeatureId,
                    ),
                )
                return true
            }
        }

        val domain = websiteBlockerEngine.normalizeDomain(rawUrl) ?: return false
        val explicitlyBlocked = blockingDao.isDomainBlocked(domain)
        val meta = blockingDao.getWebsiteMeta(domain)
        val adultEnabled = blockingDao.isWebsiteConfigEnabled("adult")
        val distractingEnabled = blockingDao.isWebsiteConfigEnabled("distracting")

        val isCategoryBlocked = (adultEnabled && meta?.category.equals("adult", ignoreCase = true)) ||
            (distractingEnabled && meta?.category.equals("distracting", ignoreCase = true))

        if (!explicitlyBlocked && !isCategoryBlocked) return false

        performCoveredWebsiteExit(appId)
        launchOverlayOnMain(
            ContentBlockActivity.createIntent(
                context = this,
                title = "Website Blocked",
                subtitle = "$domain is blocked by your website rules.",
                appId = appId,
                blockKind = ContentBlockActivity.KIND_WEBSITE,
                targetValue = domain,
            ),
        )
        return true
    }

    private suspend fun performCoveredWebsiteExit(appId: String) {
        val cfg = websiteBlockerEngine.getBrowserConfig(appId)
        withContext(Dispatchers.Main) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            if (cfg != null) {
                val root = rootInActiveWindow
                val bar = root?.findAccessibilityNodeInfosByViewId(cfg.urlBarViewId)?.firstOrNull()
                if (bar != null) {
                    bar.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
                    }
                    bar.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                }
            }
        }
        val stageDelays = longArrayOf(180L, 220L, 260L, 300L)
        for (waitMs in stageDelays) {
            delay(waitMs)
            val after = collectWindowNodes().first
            if (websiteBlockerEngine.extractDomainFromNodes(appId, after) == null) {
                return
            }
        }
        withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_HOME) }
    }

    private suspend fun handleProductiveMode(
        appId: String,
        spatialMap: SpatialGroupMap,
        nodes: List<SimpleNode>,
        now: Long,
    ) {
        if (appId in FocusDefaults.BROWSER_PACKAGES) {
            val domain = websiteBlockerEngine.extractDomainFromNodes(appId, nodes) ?: return
            val allowed = blockingDao.isWebsiteAllowedInPm(domain) ||
                blockingDao.getWebsiteMeta(domain)?.category.equals("productive", ignoreCase = true)
            if (allowed) {
                com.focus.app.feature.blocking.PMFloatingButtonService.show(this, appId, null, domain)
                if (lastPmAppId != appId) {
                    recordPmEvent(appId, 1, now)
                    lastPmAppId = appId
                }
            } else {
                performCoveredWebsiteExit(appId)
                launchOverlayOnMain(
                    ContentBlockActivity.createIntent(
                        context = this,
                        title = "Browser Study Mode",
                        subtitle = "$domain is not in your study allowlist.",
                        appId = appId,
                        blockKind = ContentBlockActivity.KIND_PM_WEBSITE,
                        targetValue = domain,
                    ),
                )
            }
            return
        }

        if (appId in FocusDefaults.YOUTUBE_PACKAGES) {
            if (productiveModeEngine.isYouTubeMiniPlayerVisible(nodes)) {
                withContext(Dispatchers.Main) {
                    val root = rootInActiveWindow
                    val closeBtn = root?.findAccessibilityNodeInfosByViewId(MINI_PLAYER_CLOSE_ID)?.firstOrNull()
                        ?: root?.findAccessibilityNodeInfosByViewId(MINI_PLAYER_MODERN_CLOSE_ID)?.firstOrNull()
                    closeBtn?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                return
            }
            if (productiveModeEngine.isAdVisible(nodes)) return

            val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            if (!isLandscape && productiveModeEngine.isYouTubeHomePage(spatialMap, nodes)) {
                withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_BACK) }
                launchOverlayOnMain(
                    ContentBlockActivity.createIntent(
                        context = this,
                        title = "YouTube Study Mode",
                        subtitle = "Homepage feed is hidden in Study Mode. Search for a study channel or video.",
                        appId = appId,
                        blockKind = ContentBlockActivity.KIND_PM_YT,
                        targetValue = "",
                    ),
                )
                return
            }

            if (!spatialMap.isVideoPage && !isLandscape) return
            val extracted = productiveModeEngine.extractYouTubeChannel(nodes, spatialMap.isVideoPage || isLandscape)
            val combinedKeywords = (blockingDao.getAllowedKeywords() +
                blockingDao.getWhitelistedKeywords() +
                blockingDao.getPmTagsForApp(appId))
                .distinct()
            val keywordMatch = productiveModeEngine.matchesAllowedKeywords(nodes, combinedKeywords)
            val channelMatch = (extracted.channelName != null &&
                blockingDao.isChannelProductiveByName(extracted.channelName) == true) ||
                extracted.handles.any { blockingDao.isChannelProductiveByHandle(it) == true }

            val dateStr = synchronized(dateFormat) { dateFormat.format(Date(now)) }
            blockingDao.insertPmChannelEvent(
                PMChannelEventDataEntity(
                    appId = appId,
                    eventName = if (keywordMatch || channelMatch) "ALLOWED" else "BLOCKED",
                    eventType = if (keywordMatch || channelMatch) 1 else 2,
                    channelName = extracted.channelName,
                    channelHandle = extracted.handles.firstOrNull(),
                    usageTimestamp = now,
                    usageDate = dateStr,
                ),
            )

            if (keywordMatch || channelMatch) {
                com.focus.app.feature.blocking.PMFloatingButtonService.show(
                    context = this,
                    appId = appId,
                    channelName = extracted.channelName ?: extracted.handles.firstOrNull(),
                    domain = null,
                )
                if (lastPmAppId != appId) {
                    recordPmEvent(appId, 1, now)
                    lastPmAppId = appId
                }
            } else if (extracted.channelName != null || extracted.handles.isNotEmpty()) {
                val display = extracted.channelName ?: extracted.handles.first()
                withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_BACK) }
                launchOverlayOnMain(
                    ContentBlockActivity.createIntent(
                        context = this,
                        title = "Non-Study YouTube Channel Blocked",
                        subtitle = "Channel \"$display\" is not marked as productive.",
                        appId = appId,
                        blockKind = ContentBlockActivity.KIND_PM_YT,
                        targetValue = display,
                    ),
                )
            }
        }
    }

    private suspend fun isProductiveModeEnabledFor(appId: String): Boolean {
        return when (appId) {
            in FocusDefaults.YOUTUBE_PACKAGES -> featureStatusDao.getById(FEATURE_PM_YOUTUBE)?.isEnabled == true
            in FocusDefaults.BROWSER_PACKAGES -> featureStatusDao.getById(FEATURE_PM_BROWSER)?.isEnabled == true
            else -> false
        }
    }

    /**
     * Exits active short-form/video players (e.g. YouTube Shorts/Reels) via BACK -> BACK -> HOME
     * before showing a full-screen block activity so Android PiP does not shrink the video into a
     * small floating window.
     */
    private suspend fun exitVideoPlayerBeforeBlock(appId: String) {
        val isVideoOrShortsApp = appId in FocusDefaults.YOUTUBE_PACKAGES ||
            shortsDetectionEngine.featureIdForPackage(appId) != null
        if (!isVideoOrShortsApp) return

        withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_BACK) }
        delay(140L)
        withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_BACK) }
        delay(120L)
        withContext(Dispatchers.Main) { performGlobalAction(GLOBAL_ACTION_HOME) }
        delay(120L)
    }

    private suspend fun launchOverlayOnMain(
        intent: Intent,
        goHomeFirst: Boolean = false,
    ) {
        if (goHomeFirst) {
            withContext(Dispatchers.Main) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            delay(350L)
        }
        withContext(Dispatchers.Main) {
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                startActivity(intent)
            }.onFailure {
                Log.e(TAG, "Failed to start overlay activity", it)
            }
        }
    }

    private suspend fun recordPmEvent(appId: String, eventType: Int, ts: Long) {
        val dateStr = synchronized(dateFormat) { dateFormat.format(Date(ts)) }
        blockingDao.insertPmEvent(
            ProductiveModeEventEntity(
                appId = appId,
                eventType = eventType,
                usageTimestamp = ts,
                usageDate = dateStr,
            ),
        )
    }

    private suspend fun collectWindowNodes(): Pair<List<SimpleNode>, Boolean?> = withContext(Dispatchers.Main) {
        val root = rootInActiveWindow ?: return@withContext Pair(emptyList(), null)
        val result = ArrayList<SimpleNode>(128)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()
        var pivotFirstButtonSelected: Boolean? = null

        while (queue.isNotEmpty() && result.size < FocusDefaults.MAX_TREE_WALK_NODES) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName
            if (viewId == "com.google.android.youtube:id/pivot_bar" && node.isVisibleToUser && pivotFirstButtonSelected == null) {
                for (i in 0 until node.childCount) {
                    val c = node.getChild(i) ?: continue
                    if (c.className?.toString() == "android.widget.Button" || c.isSelected) {
                        pivotFirstButtonSelected = c.isSelected
                        break
                    }
                }
            }
            node.getBoundsInScreen(rect)
            result.add(
                SimpleNode(
                    viewId = viewId,
                    className = node.className?.toString(),
                    text = node.text?.toString(),
                    contentDescription = node.contentDescription?.toString(),
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom,
                    isSelected = node.isSelected,
                    isVisible = node.isVisibleToUser,
                ),
            )
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        Pair(result, pivotFirstButtonSelected)
    }
}

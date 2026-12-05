package com.focus.app.core.monitor

import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.limits.AppLimitEngine
import com.focus.app.core.limits.OverlayAction
import com.focus.app.core.limits.OverlayDecision
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveFocusSessionSnapshot(
    val isActive: Boolean = false,
    val isOnBreak: Boolean = false,
    val isPaused: Boolean = false,
    val isLauncherBlocked: Boolean = false,
    val isNotificationsBlocked: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val restrictedApps: Set<String> = emptySet(),
)

/**
 * Pure Kotlin port of Regain's master overlay priority tree (LJ8/c0.d)
 * plus whitelisted class checking (Lwu/b.j) and launcher/recents blocking (LJ8/c.b).
 */
@Singleton
class OverlayDecisionEngine @Inject constructor(
    private val appLimitEngine: AppLimitEngine,
) {

    fun isWhitelistedClass(className: String): Boolean {
        if (className.isBlank()) return false
        if (className in FocusDefaults.OVERLAY_WHITELIST_CLASS_NAMES) return true
        val lower = className.lowercase(Locale.ROOT)
        return FocusDefaults.SETTINGS_APP_LOCK_TOKENS.any { lower.contains(it) }
    }

    fun isUnsupportedApp(appId: String): Boolean {
        return appId in FocusDefaults.UNSUPPORTED_APPS
    }

    fun isLauncherOrRecentsBlocked(
        appId: String,
        className: String,
        ownPkg: String,
        isFocusActive: Boolean,
        isLauncherBlocked: Boolean,
    ): Boolean {
        if (!isFocusActive || !isLauncherBlocked) return false
        val pkg = appId.lowercase(Locale.ROOT)
        val cls = className.lowercase(Locale.ROOT)
        if (pkg == ownPkg.lowercase(Locale.ROOT)) return true
        if (FocusDefaults.LAUNCHER_PACKAGE_TOKENS.any { pkg.contains(it) }) return true
        if (FocusDefaults.RECENTS_CLASS_OR_PKG_TOKENS.any { cls.contains(it) || pkg.contains(it) }) {
            return true
        }
        return false
    }

    suspend fun evaluate(
        appId: String,
        className: String,
        ownPkg: String,
        eventTs: Long,
        now: Long,
        nextMidnightMs: Long,
        isGlobalPaused: Boolean,
        focusSession: ActiveFocusSessionSnapshot,
        isStandalonePmEnabledForApp: Boolean,
        appLimit: AppLimitEntity?,
        regaCooldownExpiryMs: Long,
        queryTodayUsageMs: suspend () -> Pair<Long, Long>,
        queryUsageSinceMs: suspend (sinceTs: Long) -> Long,
        onUpdateSnoozeExpiry: suspend (newExpiryMs: Long) -> Unit,
        showLrRegaOverlay: Boolean = true,
        queryRecent20And10UsageMs: (suspend () -> Pair<Long, Long>)? = null,
    ): OverlayDecision {
        // 1. Global Pause
        if (isGlobalPaused || isUnsupportedApp(appId)) {
            return OverlayDecision(OverlayAction.DO_NOTHING, appId = appId)
        }

        // 2. Whitelisted Activity Class & System Biometric/App-Lock screens
        if (isWhitelistedClass(className)) {
            return if (focusSession.isActive && appId != ownPkg) {
                OverlayDecision(OverlayAction.MINIMIZE_FT_OVERLAY, appId = appId)
            } else if (focusSession.isActive && appId == ownPkg) {
                OverlayDecision(OverlayAction.HIDE_FT_OVERLAY, appId = appId)
            } else {
                OverlayDecision(OverlayAction.DO_NOTHING, appId = appId)
            }
        }

        // 3. Active Focus / Schedule session
        if (focusSession.isActive) {
            if (appId == ownPkg) {
                return OverlayDecision(OverlayAction.HIDE_FT_OVERLAY, appId = appId)
            }
            val isLauncherBlockedForPkg = isLauncherOrRecentsBlocked(
                appId = appId,
                className = className,
                ownPkg = ownPkg,
                isFocusActive = true,
                isLauncherBlocked = focusSession.isLauncherBlocked,
            )
            val isFreshEvent = (now - eventTs) <= 2_000L
            if (isFreshEvent &&
                appId !in focusSession.blockedApps &&
                appId !in focusSession.restrictedApps &&
                !isLauncherBlockedForPkg
            ) {
                return OverlayDecision(OverlayAction.DO_NOTHING, appId = appId)
            }
            if (focusSession.isOnBreak) {
                if (appLimit != null && appLimitEngine.isStrictModeActive(appLimit, now)) {
                    // Fall through to App Limit strict mode
                } else {
                    return OverlayDecision(OverlayAction.MINIMIZE_FT_OVERLAY, appId = appId)
                }
            } else if (appId in focusSession.restrictedApps) {
                val action = if (appId in FocusDefaults.YOUTUBE_PACKAGES) {
                    OverlayAction.HANDLE_FT_BLOCK_SHORTS
                } else {
                    OverlayAction.HANDLE_BROWSER_PRODUCTIVE_MODE
                }
                return OverlayDecision(action, appId = appId)
            } else if (appId in focusSession.blockedApps) {
                return OverlayDecision(OverlayAction.SHOW_FT_OVERLAY, appId = appId)
            } else if (isLauncherBlockedForPkg) {
                return OverlayDecision(OverlayAction.SHOW_FT_OVERLAY, appId = appId)
            } else if (appLimit != null && appLimitEngine.isStrictModeActive(appLimit, now)) {
                // Fall through to Step 7 (App Limit Strict Mode)
            } else {
                return OverlayDecision(OverlayAction.MINIMIZE_FT_OVERLAY, appId = appId)
            }
        }

        // 4. Standalone Productive Mode (full YT/Browser handler in M3)
        if (isStandalonePmEnabledForApp) {
            return OverlayDecision(OverlayAction.HANDLE_PRODUCTIVE_MODE, appId = appId)
        }

        // 7. App Limit / App Reminder / Doom-Scroll / Reality-Check
        if (appLimit != null) {
            return appLimitEngine.evaluateLimit(
                limit = appLimit,
                now = now,
                nextMidnightMs = nextMidnightMs,
                regaCooldownExpiryMs = regaCooldownExpiryMs,
                showLrRegaOverlay = showLrRegaOverlay,
                queryTodayUsageMs = queryTodayUsageMs,
                queryUsageSinceMs = queryUsageSinceMs,
                onUpdateSnoozeExpiry = onUpdateSnoozeExpiry,
                queryRecent20And10UsageMs = queryRecent20And10UsageMs,
            )
        }

        return OverlayDecision(OverlayAction.DO_NOTHING, appId = appId)
    }
}

package com.focus.app.core.monitor

import com.focus.app.core.config.FocusDefaults
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared volatile state for FocusMonitorService, Accessibility service yield handshake,
 * overlay launch deduplication, and global pause.
 */
@Singleton
class MonitorStateHolder @Inject constructor() {
    @Volatile
    var isMonitorServiceRunning: Boolean = false

    @Volatile
    var lastOverlayLaunchTs: Long = 0L

    @Volatile
    var lastOverlayAppId: String? = null

    @Volatile
    var isOverlayCurrentlyVisible: Boolean = false

    @Volatile
    var accessibilityLastHeartBeat: Long = 0L

    @Volatile
    var isGlobalPaused: Boolean = false

    @Volatile
    var lastPollAt: Long = 0L

    @Volatile
    var oneMoreMinNotifiedAppId: String? = null

    fun shouldYieldToAccessibility(now: Long = System.currentTimeMillis()): Boolean {
        return (now - accessibilityLastHeartBeat) < FocusDefaults.ACCESSIBILITY_HEARTBEAT_STALE_MS
    }

    fun canLaunchOverlay(
        appId: String,
        now: Long = System.currentTimeMillis(),
        cooldownMs: Long = 2_500L,
    ): Boolean {
        if (isOverlayCurrentlyVisible) return false
        if (appId == lastOverlayAppId && (now - lastOverlayLaunchTs) < cooldownMs) return false
        return true
    }

    fun markOverlayLaunched(appId: String, now: Long = System.currentTimeMillis()) {
        lastOverlayAppId = appId
        lastOverlayLaunchTs = now
    }
}

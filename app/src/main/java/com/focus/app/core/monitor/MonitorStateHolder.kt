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
    var accessibilityLastHeartBeat: Long = 0L

    @Volatile
    var isGlobalPaused: Boolean = false

    fun shouldYieldToAccessibility(now: Long = System.currentTimeMillis()): Boolean {
        return (now - accessibilityLastHeartBeat) < FocusDefaults.ACCESSIBILITY_HEARTBEAT_STALE_MS
    }
}

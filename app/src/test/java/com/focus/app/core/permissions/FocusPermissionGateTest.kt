package com.focus.app.core.permissions

import com.focus.app.core.focus.FocusMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPermissionGateTest {

    private fun snapshot(
        usageAccess: Boolean = true,
        overlay: Boolean = true,
        accessibility: Boolean = true,
        notificationListener: Boolean = true,
        postNotifications: Boolean = true,
        exactAlarms: Boolean = true,
        batteryOptimizationIgnored: Boolean = true,
        fullScreenIntent: Boolean = true,
    ) = PermissionSnapshot(
        usageAccess = usageAccess,
        overlay = overlay,
        accessibility = accessibility,
        notificationListener = notificationListener,
        postNotifications = postNotifications,
        exactAlarms = exactAlarms,
        batteryOptimizationIgnored = batteryOptimizationIgnored,
        fullScreenIntent = fullScreenIntent,
    )

    @Test
    fun `all granted can start with no warnings`() {
        val result = FocusPermissionGate.evaluate(
            snapshot(),
            PermissionGateRequest(FocusMode.TIMER, notificationsBlocked = true),
        )
        assertTrue(result.canStart)
        assertTrue(result.isFullyGranted)
    }

    @Test
    fun `each core shield permission is required`() {
        val request = PermissionGateRequest(FocusMode.TIMER)
        assertEquals(
            listOf(FocusPermission.ACCESSIBILITY),
            FocusPermissionGate.evaluate(snapshot(accessibility = false), request).missingRequired,
        )
        assertEquals(
            listOf(FocusPermission.USAGE_ACCESS),
            FocusPermissionGate.evaluate(snapshot(usageAccess = false), request).missingRequired,
        )
        assertEquals(
            listOf(FocusPermission.OVERLAY),
            FocusPermissionGate.evaluate(snapshot(overlay = false), request).missingRequired,
        )
        assertFalse(
            FocusPermissionGate.evaluate(snapshot(accessibility = false), request).canStart,
        )
    }

    @Test
    fun `notification access only required when notifications blocked`() {
        val blocked = FocusPermissionGate.evaluate(
            snapshot(notificationListener = false),
            PermissionGateRequest(FocusMode.TIMER, notificationsBlocked = true),
        )
        assertEquals(listOf(FocusPermission.NOTIFICATION_LISTENER), blocked.missingRequired)

        val notBlocked = FocusPermissionGate.evaluate(
            snapshot(notificationListener = false),
            PermissionGateRequest(FocusMode.TIMER, notificationsBlocked = false),
        )
        assertTrue(notBlocked.canStart)
        assertTrue(notBlocked.missingRequired.isEmpty())
    }

    @Test
    fun `exact alarms required for timer pomodoro and scheduled but not stopwatch`() {
        val noExact = snapshot(exactAlarms = false)
        assertFalse(
            FocusPermissionGate.evaluate(noExact, PermissionGateRequest(FocusMode.TIMER)).canStart,
        )
        assertFalse(
            FocusPermissionGate.evaluate(noExact, PermissionGateRequest(FocusMode.POMODORO)).canStart,
        )
        assertFalse(
            FocusPermissionGate.evaluate(
                noExact,
                PermissionGateRequest(FocusMode.STOPWATCH, isScheduled = true),
            ).canStart,
        )
        assertTrue(
            FocusPermissionGate.evaluate(noExact, PermissionGateRequest(FocusMode.STOPWATCH)).canStart,
        )
    }

    @Test
    fun `post notifications and battery are warnings only`() {
        val result = FocusPermissionGate.evaluate(
            snapshot(postNotifications = false, batteryOptimizationIgnored = false),
            PermissionGateRequest(FocusMode.TIMER),
        )
        assertTrue(result.canStart)
        assertEquals(
            listOf(FocusPermission.POST_NOTIFICATIONS, FocusPermission.BATTERY),
            result.missingWarnings,
        )
    }

    @Test
    fun `full screen intent warns only for scheduled sessions`() {
        val scheduled = FocusPermissionGate.evaluate(
            snapshot(fullScreenIntent = false),
            PermissionGateRequest(FocusMode.STOPWATCH, isScheduled = true),
        )
        assertTrue(scheduled.canStart)
        assertEquals(listOf(FocusPermission.FULL_SCREEN_INTENT), scheduled.missingWarnings)

        val manual = FocusPermissionGate.evaluate(
            snapshot(fullScreenIntent = false),
            PermissionGateRequest(FocusMode.TIMER),
        )
        assertTrue(manual.isFullyGranted)
    }

    @Test
    fun `snapshot counts full screen intent`() {
        assertEquals(8, snapshot().totalCount)
        assertEquals(8, snapshot().grantedCount)
        assertEquals(7, snapshot(fullScreenIntent = false).grantedCount)
    }
}

package com.focus.app.core.permissions

import com.focus.app.core.focus.FocusMode

/**
 * Pure decision logic for whether a focus session may start/resume as a
 * *shielded* session. Kept Android-free so it can be unit tested on the JVM.
 *
 * Required (hard gate): Accessibility, Usage Access, Display Over Apps.
 * Conditional: Notification Access when the session silences notifications;
 * Exact Alarms for timed / Pomodoro / scheduled sessions.
 * Warning only: Post Notifications, Unrestricted Battery, Full-Screen Intent
 * (scheduled alarms only). Warnings never block a start on their own.
 */
enum class FocusPermission(
    val label: String,
    val whyNeeded: String,
    val guidedType: GuidedPermissionType?,
) {
    ACCESSIBILITY(
        label = "Accessibility Shield",
        whyNeeded = "Blocks Shorts/Reels, distracting websites and bypass attempts during the session.",
        guidedType = GuidedPermissionType.ACCESSIBILITY,
    ),
    USAGE_ACCESS(
        label = "Usage Access",
        whyNeeded = "Detects which app is in the foreground so blocked apps can be shielded.",
        guidedType = GuidedPermissionType.USAGE_ACCESS,
    ),
    OVERLAY(
        label = "Display Over Apps",
        whyNeeded = "Shows the block / pause screen on top of distracting apps.",
        guidedType = GuidedPermissionType.OVERLAY,
    ),
    NOTIFICATION_LISTENER(
        label = "Notification Access",
        whyNeeded = "Needed because this session silences distracting notifications.",
        guidedType = GuidedPermissionType.NOTIFICATION_LISTENER,
    ),
    EXACT_ALARMS(
        label = "Alarms & Reminders",
        whyNeeded = "Ends timed phases and scheduled sessions at the exact time.",
        guidedType = GuidedPermissionType.EXACT_ALARMS,
    ),
    POST_NOTIFICATIONS(
        label = "Post Notifications",
        whyNeeded = "Shows the live focus timer and session alerts.",
        guidedType = null,
    ),
    BATTERY(
        label = "Unrestricted Battery",
        whyNeeded = "Stops Android/OEM battery savers from killing the shields in the background.",
        guidedType = GuidedPermissionType.BATTERY,
    ),
    FULL_SCREEN_INTENT(
        label = "Full-Screen Alarms",
        whyNeeded = "Lets scheduled focus alarms wake the screen like a real alarm.",
        guidedType = GuidedPermissionType.FULL_SCREEN_INTENT,
    ),
}

data class PermissionGateRequest(
    val mode: FocusMode,
    val isScheduled: Boolean = false,
    val notificationsBlocked: Boolean = false,
)

data class PermissionGateResult(
    val missingRequired: List<FocusPermission>,
    val missingWarnings: List<FocusPermission>,
) {
    val canStart: Boolean get() = missingRequired.isEmpty()
    val hasWarnings: Boolean get() = missingWarnings.isNotEmpty()
    val isFullyGranted: Boolean get() = missingRequired.isEmpty() && missingWarnings.isEmpty()
}

object FocusPermissionGate {

    fun evaluate(
        snapshot: PermissionSnapshot,
        request: PermissionGateRequest,
    ): PermissionGateResult {
        val required = mutableListOf<FocusPermission>()
        if (!snapshot.accessibility) required += FocusPermission.ACCESSIBILITY
        if (!snapshot.usageAccess) required += FocusPermission.USAGE_ACCESS
        if (!snapshot.overlay) required += FocusPermission.OVERLAY
        if (request.notificationsBlocked && !snapshot.notificationListener) {
            required += FocusPermission.NOTIFICATION_LISTENER
        }
        val needsExactAlarms = request.isScheduled ||
            request.mode == FocusMode.TIMER ||
            request.mode == FocusMode.POMODORO
        if (needsExactAlarms && !snapshot.exactAlarms) {
            required += FocusPermission.EXACT_ALARMS
        }

        val warnings = mutableListOf<FocusPermission>()
        if (!snapshot.postNotifications) warnings += FocusPermission.POST_NOTIFICATIONS
        if (!snapshot.batteryOptimizationIgnored) warnings += FocusPermission.BATTERY
        if (request.isScheduled && !snapshot.fullScreenIntent) {
            warnings += FocusPermission.FULL_SCREEN_INTENT
        }

        return PermissionGateResult(
            missingRequired = required,
            missingWarnings = warnings,
        )
    }
}

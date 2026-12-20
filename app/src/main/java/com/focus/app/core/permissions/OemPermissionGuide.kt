package com.focus.app.core.permissions

import android.os.Build

enum class GuidedPermissionType(val label: String) {
    USAGE_ACCESS("Usage Access"),
    OVERLAY("Display Over Apps"),
    ACCESSIBILITY("Accessibility Shield"),
    NOTIFICATION_LISTENER("Notification Access"),
    EXACT_ALARMS("Alarms & Reminders"),
    BATTERY("Battery Settings"),
    FULL_SCREEN_INTENT("Full-Screen Alarms"),
}

data class OemGuideSpec(
    val deviceLabel: String,
    val steps: List<String>,
    val restrictedSettingsHint: String? = null,
    val miuiExtraSteps: List<String> = emptyList(),
)

/**
 * Generates manufacturer-tailored step-by-step instructions (Samsung, Xiaomi/Redmi/Poco,
 * OnePlus/Oppo/Realme, Vivo/iQOO, and Stock Android) matching Regain's permission guides.
 */
object OemPermissionGuide {

    fun stepsFor(
        type: GuidedPermissionType,
        manufacturer: String = Build.MANUFACTURER,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): OemGuideSpec {
        val brand = manufacturer.trim().lowercase()
        val deviceLabel = when {
            brand.contains("samsung") -> "Samsung"
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> "Xiaomi / MIUI"
            brand.contains("oneplus") -> "OnePlus"
            brand.contains("realme") -> "Realme"
            brand.contains("oppo") -> "Oppo / ColorOS"
            brand.contains("vivo") || brand.contains("iqoo") -> "Vivo / iQOO"
            else -> manufacturer.ifBlank { "Android" }
        }

        val restrictedHint = if (sdkInt >= 33 &&
            (type == GuidedPermissionType.ACCESSIBILITY || type == GuidedPermissionType.NOTIFICATION_LISTENER)
        ) {
            "On Android 13+, if the toggle says 'Restricted setting', tap Open App Info -> top-right ⋮ menu -> Allow restricted settings."
        } else {
            null
        }

        val steps = when (type) {
            GuidedPermissionType.ACCESSIBILITY -> when {
                brand.contains("samsung") -> listOf(
                    "Tap 'Installed apps'",
                    "Select 'Focus'",
                    "Turn on the toggle & tap 'Allow'",
                )
                else -> listOf(
                    "Tap 'Downloaded apps' (or 'Downloaded services')",
                    "Select 'Focus'",
                    "Turn on 'Use Focus' & tap 'Allow'",
                )
            }

            GuidedPermissionType.OVERLAY -> when {
                brand.contains("samsung") -> listOf(
                    "Find 'Focus' in the list",
                    "Turn on the 'Focus' toggle",
                )
                brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> listOf(
                    "Select 'Focus'",
                    "Enable 'Allow display over other apps'",
                )
                else -> listOf(
                    "Scroll down and tap on 'Focus'",
                    "Turn on the 'Allow display over apps' toggle",
                )
            }

            GuidedPermissionType.USAGE_ACCESS -> listOf(
                "Find and tap 'Focus'",
                "Turn on 'Permit usage access'",
            )

            GuidedPermissionType.NOTIFICATION_LISTENER -> listOf(
                "Select 'Focus Notification Batching'",
                "Turn on 'Allow notification access' & tap 'Allow'",
            )

            GuidedPermissionType.EXACT_ALARMS -> listOf(
                "Turn on 'Allow setting alarms and reminders'",
            )

            GuidedPermissionType.BATTERY -> listOf(
                "Find 'Focus' (switch filter to 'All apps')",
                "Select 'Unrestricted' or 'Don't optimize'",
            )

            GuidedPermissionType.FULL_SCREEN_INTENT -> listOf(
                "Find 'Focus' in the list",
                "Turn on 'Allow full-screen notifications'",
            )
        }

        val miuiSteps = if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) {
            listOf(
                "Security app -> Permissions -> Autostart -> Enable 'Focus'",
                "App Info -> Other permissions -> Enable 'Display pop-up windows while running in the background'",
            )
        } else {
            emptyList()
        }

        return OemGuideSpec(
            deviceLabel = deviceLabel,
            steps = steps,
            restrictedSettingsHint = restrictedHint,
            miuiExtraSteps = miuiSteps,
        )
    }
}

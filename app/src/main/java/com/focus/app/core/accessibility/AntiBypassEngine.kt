package com.focus.app.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

enum class WindowBypassType {
    NONE,
    SPLIT_SCREEN,
    FLOATING_WINDOW,
}

data class SimpleWindowBounds(
    val packageName: String?,
    val windowType: Int, // 1 = TYPE_APPLICATION
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Pure Kotlin port of Regain's Anti-Bypass & Strict Mode Protections:
 * - 17 OEM security/permission packages (c.s) + com.android.settings + packageinstaller
 * - isRegainAppInfoPage (uninstall / app info / force stop)
 * - isRegainDeviceAdminPage (device admin / device administrator / deactivate)
 * - checkSplitScreenAndFloatingWindowProtection (0.85f screen size threshold, >=2 app windows)
 */
@Singleton
class AntiBypassEngine @Inject constructor() {

    companion object {
        const val FEATURE_UNINSTALL_PROTECTION = "UP"
        const val FEATURE_BLOCK_SPLIT_SCREEN = "BSS"
        const val FEATURE_BLOCK_FLOATING_WINDOW = "BFW"
        const val TYPE_APPLICATION_WINDOW = 1
        const val FLOATING_SIZE_THRESHOLD = 0.85f

        val PROTECTED_SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.oplus.securitypermission",
            "com.coloros.securitypermission",
            "com.coloros.safecenter",
            "com.oplus.safecenter",
            "com.coloros.phonemanager",
            "com.oplus.phonemanager",
            "com.miui.securitycenter",
            "com.miui.securitycore",
            "com.lbe.security.miui",
            "com.samsung.android.sm",
            "com.samsung.android.sm_cn",
            "com.vivo.permissionmanager",
            "com.iqoo.secure",
            "com.vivo.abe",
            "com.huawei.systemmanager",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
        )

        private val APP_INFO_TOKENS = listOf("uninstall", "app info", "force stop")
        private val DEVICE_ADMIN_TOKENS = listOf("device admin", "device administrator", "deactivate")
    }

    fun isProtectedSettingsPackage(packageName: String): Boolean {
        return packageName in PROTECTED_SETTINGS_PACKAGES
    }

    fun isAppInfoProtectionPage(texts: List<String>, appName: String = "focus"): Boolean {
        val joined = texts.joinToString(" ").lowercase()
        val hasAppName = joined.contains(appName.lowercase())
        return hasAppName && APP_INFO_TOKENS.any { joined.contains(it) }
    }

    fun isDeviceAdminProtectionPage(texts: List<String>, appName: String = "focus"): Boolean {
        val joined = texts.joinToString(" ").lowercase()
        val hasAppName = joined.contains(appName.lowercase())
        return hasAppName && DEVICE_ADMIN_TOKENS.any { joined.contains(it) }
    }

    fun detectWindowBypass(
        windows: List<SimpleWindowBounds>,
        screenWidthPx: Int,
        screenHeightPx: Int,
        ownPackageName: String,
    ): WindowBypassType {
        if (screenWidthPx <= 0 || screenHeightPx <= 0) return WindowBypassType.NONE
        val appWindows = windows.filter {
            it.windowType == TYPE_APPLICATION_WINDOW &&
                it.packageName != "com.android.systemui" &&
                it.packageName != "com.oplus.pscanvas" &&
                it.packageName != ownPackageName
        }

        if (appWindows.size >= 2) {
            return WindowBypassType.SPLIT_SCREEN
        }

        val hasFloating = appWindows.any { w ->
            w.width > 0 && w.height > 0 &&
                w.width < screenWidthPx * FLOATING_SIZE_THRESHOLD &&
                w.height < screenHeightPx * FLOATING_SIZE_THRESHOLD
        }
        if (hasFloating) {
            return WindowBypassType.FLOATING_WINDOW
        }

        return WindowBypassType.NONE
    }
}

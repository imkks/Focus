package com.focus.app.core.permissions

import android.content.Context
import android.content.Intent
import com.focus.app.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches a target Android system permission at 500ms intervals while the user is in System Settings.
 * The moment the permission flips to granted, it brings Focus back to the foreground automatically.
 */
@Singleton
class PermissionGrantWatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var watchJob: Job? = null

    private val _lastGrantedPermission = MutableStateFlow<GuidedPermissionType?>(null)
    val lastGrantedPermission: StateFlow<GuidedPermissionType?> = _lastGrantedPermission.asStateFlow()

    fun isGranted(type: GuidedPermissionType): Boolean {
        return when (type) {
            GuidedPermissionType.USAGE_ACCESS -> permissionManager.hasUsageStatsPermission()
            GuidedPermissionType.OVERLAY -> permissionManager.hasOverlayPermission()
            GuidedPermissionType.ACCESSIBILITY -> permissionManager.isAccessibilityEnabled()
            GuidedPermissionType.NOTIFICATION_LISTENER -> permissionManager.isNotificationListenerEnabled()
            GuidedPermissionType.EXACT_ALARMS -> permissionManager.hasExactAlarmPermission()
            GuidedPermissionType.BATTERY -> permissionManager.isIgnoringBatteryOptimizations()
            GuidedPermissionType.FULL_SCREEN_INTENT -> permissionManager.canUseFullScreenIntent()
        }
    }

    fun startWatching(type: GuidedPermissionType) {
        watchJob?.cancel()
        _lastGrantedPermission.value = null
        if (isGranted(type)) return

        watchJob = scope.launch {
            repeat(180) { // up to 90s
                if (!isActive) return@launch
                delay(500L)
                if (isGranted(type)) {
                    _lastGrantedPermission.value = type
                    val returnIntent = Intent(context, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP,
                        )
                    }
                    runCatching { context.startActivity(returnIntent) }
                    watchJob = null
                    return@launch
                }
            }
            watchJob = null
        }
    }

    fun stopWatching() {
        watchJob?.cancel()
        watchJob = null
    }

    fun clearLastGranted() {
        _lastGrantedPermission.value = null
    }
}

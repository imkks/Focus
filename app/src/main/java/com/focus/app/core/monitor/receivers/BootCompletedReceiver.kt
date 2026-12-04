package com.focus.app.core.monitor.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.permissions.PermissionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var permissionManager: PermissionManager
    @Inject lateinit var monitorStateHolder: MonitorStateHolder

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!permissionManager.hasUsageStatsPermission()) return
        if (!monitorStateHolder.isMonitorServiceRunning) {
            CheckServiceWorker.enqueueExpedited(context)
        }
    }
}

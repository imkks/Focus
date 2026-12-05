package com.focus.app.core.monitor.receivers

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.permissions.PermissionManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Ports Regain's CheckServiceWorker: checks if FocusMonitorService is running;
 * if down and Usage Access is granted, promotes to foreground and restarts it.
 */
@HiltWorker
class CheckServiceWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val permissionManager: PermissionManager,
    private val monitorStateHolder: MonitorStateHolder,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!permissionManager.hasUsageStatsPermission()) {
            return Result.success()
        }
        val pollStale = (System.currentTimeMillis() - monitorStateHolder.lastPollAt) > 15_000L
        if (monitorStateHolder.isMonitorServiceRunning && !pollStale) {
            return Result.success()
        }

        runCatching {
            setForeground(createForegroundInfo())
        }

        runCatching {
            FocusMonitorService.start(applicationContext)
        }.onFailure {
            return Result.success()
        }

        val deadline = System.currentTimeMillis() + 5_000L
        while (!monitorStateHolder.isMonitorServiceRunning && System.currentTimeMillis() < deadline) {
            delay(100L)
        }
        return Result.success()
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, FocusMonitorService.CHANNEL_ID)
            .setContentTitle("Restoring Focus Monitor")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                102,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            ForegroundInfo(102, notification)
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "CHECK_SERVICE_WORKER"
        private const val FIXING_WORK_NAME = "CHECK_SERVICE_FIXING_WORKER"
        private const val ONE_TIME_WORK_NAME = "check_service_worker_one_time"

        fun schedulePeriodic(context: Context) {
            val interval = maxOf(15L, FocusDefaults.SERVICE_CHECK_INTERVAL_MINUTES)
            val request = PeriodicWorkRequestBuilder<CheckServiceWorker>(
                interval,
                TimeUnit.MINUTES,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )

            val fixingRequest = PeriodicWorkRequestBuilder<CheckServiceWorker>(
                maxOf(15L, FocusDefaults.SERVICE_FIXING_CHECK_INTERVAL_MINUTES),
                TimeUnit.MINUTES,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                FIXING_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                fixingRequest,
            )
        }

        fun enqueueExpedited(context: Context) {
            val request = OneTimeWorkRequestBuilder<CheckServiceWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}

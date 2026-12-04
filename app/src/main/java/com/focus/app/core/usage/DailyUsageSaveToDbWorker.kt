package com.focus.app.core.usage

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Periodic worker syncing UsageEvents, refreshing installed app metadata,
 * saving daily AppUsage + user_total_usage rows, and purging >30d EventData.
 */
@HiltWorker
class DailyUsageSaveToDbWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val seedImporter: SeedImporter,
    private val usageSyncManager: UsageSyncManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            seedImporter.ensureSeededAndRefreshInstalledApps()
            usageSyncManager.syncEvents(deleteOld = true)
            usageSyncManager.savePastDaysUsage()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "DAILY_USAGE_SAVE_TO_DB_WORKER"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyUsageSaveToDbWorker>(
                12L,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}

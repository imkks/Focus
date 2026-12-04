package com.focus.app.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.NotificationDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Port of Regain's DailyNBClearOldDataWorker:
 * - Deletes notification_meta_data older than 2 days EXCEPT NB_KEY_LEVEL_TAGGING_CONFIG apps
 * - Deletes notification_history_data & notification_current_tag_data older than 30 days
 */
@HiltWorker
class DailyNBClearOldDataWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val notificationDao: NotificationDao,
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val WORK_NAME = "focus_nb_clear_old_data"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyNBClearOldDataWorker>(
                24L,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    override suspend fun doWork(): Result {
        val now = System.currentTimeMillis()
        val inboxCutoff = now - FocusDefaults.NB_INBOX_EXPIRY_DAYS * FocusDefaults.MILLIS_IN_DAY
        val historyCutoff = now - FocusDefaults.NB_HISTORY_EXPIRY_DAYS * FocusDefaults.MILLIS_IN_DAY

        notificationDao.deleteMetaOlderThanExcluding(
            cutoffMs = inboxCutoff,
            exemptPackages = NotificationTagEngine.KEY_LEVEL_EXEMPT_PACKAGES,
        )
        notificationDao.deleteHistoryOlderThan(historyCutoff)
        notificationDao.deleteCurrentTagsOlderThan(historyCutoff)
        return Result.success()
    }
}

package com.focus.app.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.focus.app.MainActivity
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.focus.FocusRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Port of Regain's DailyNotificationSendWorker:
 * - Skips digest during active Focus sessions
 * - Posts batched digest notification (ID = 2) when undismissed scheduled notifications exist
 * - Posts listener health alert (ID = 0x515) if count == 0 and no notifications recorded in last 24h
 */
@HiltWorker
class DailyNotificationSendWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val notificationDao: NotificationDao,
    private val featureStatusDao: FeatureStatusDao,
    private val focusRepository: FocusRepository,
    private val tagEngine: NotificationTagEngine,
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val WORK_NAME = "focus_nb_daily_digest"
        private const val EXACT_WORK_NAME = "focus_nb_exact_digest"
        private const val CHANNEL_ID = "focus_nb_digest_channel"
        private const val DIGEST_NOTIF_ID = 2
        private const val LISTENER_HEALTH_NOTIF_ID = 0x515
        const val KEY_NB_SCHEDULE_SLOTS = "nb_schedule_slots_csv"

        fun schedule(context: Context) {
            scheduleExactNext(context)
        }

        fun scheduleExactNext(context: Context) {
            val prefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
            val customCsv = prefs.getString(KEY_NB_SCHEDULE_SLOTS, null)
            val delayMs = NotificationTagEngine().delayMillisUntilNextDigest(
                nowMs = System.currentTimeMillis(),
                customSlotsCsv = customCsv,
            )
            val exactRequest = androidx.work.OneTimeWorkRequestBuilder<DailyNotificationSendWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                EXACT_WORK_NAME,
                androidx.work.ExistingWorkPolicy.REPLACE,
                exactRequest,
            )
        }
    }

    override suspend fun doWork(): Result {
        val nbEnabled = featureStatusDao.getById(NotificationTagEngine.FEATURE_NOTIFICATION_BATCHING)
            ?.isEnabled == true
        if (!nbEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val activeFocus = focusRepository.getActiveFocusSessionSnapshot(now)
        if (!activeFocus.isActive) {
            val count = notificationDao.getUndismissedCount()
            if (count > 0) {
                postNotification(
                    id = DIGEST_NOTIF_ID,
                    title = "Focus Inbox Digest",
                    text = "You have $count batched notification${if (count == 1) "" else "s"} ready to review.",
                )
            } else {
                val latestTs = notificationDao.getLatestHistoryTimestamp()
                if (tagEngine.isListenerLikelyDead(latestTs, now)) {
                    postNotification(
                        id = LISTENER_HEALTH_NOTIF_ID,
                        title = "Notification Batching Needs Attention",
                        text = "No notifications captured recently. Re-check Notification Access in Permissions.",
                    )
                }
            }
        }
        scheduleExactNext(applicationContext)
        return Result.success()
    }

    private fun postNotification(id: Int, title: String, text: String) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            nm.getNotificationChannel(CHANNEL_ID) == null
        ) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Notification Batching Digest",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            id,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(id, notif) }
    }
}

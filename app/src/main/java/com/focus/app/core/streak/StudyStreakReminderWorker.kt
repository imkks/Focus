package com.focus.app.core.streak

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
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.GrowthDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Daily evening reminder to protect active study streaks if less than 5 minutes were focused today.
 */
@HiltWorker
class StudyStreakReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val focusDao: FocusDao,
    private val growthDao: GrowthDao,
    private val backfillEngine: StudyGoalBackfillEngine,
    private val streakEngine: StudyStreakEngine,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val UNIQUE_WORK_NAME = "focus_streak_reminder_periodic"
        private const val CHANNEL_ID = "focus_streak_reminder_channel"
        private const val NOTIFICATION_ID = 1091

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StudyStreakReminderWorker>(
                6,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("streak_reminders_enabled", true)) {
            return Result.success()
        }

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour !in 21..23) return Result.success()

        val now = System.currentTimeMillis()
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        if (prefs.getString("last_streak_reminder_day", null) == todayKey) {
            return Result.success()
        }
        if (focusDao.getActiveSession() != null) {
            return Result.success()
        }
        val todayFocusMs = focusDao.getTotalNetFocusForDate(todayKey)
        if (todayFocusMs >= FocusDefaults.STREAK_MIN_SESSION_MS) {
            return Result.success()
        }

        val rows = growthDao.getCompletedDailySessionStats()
        val grouped = mutableMapOf<Long, MutableMap<Long, Long>>()
        for (row in rows) {
            val d = backfillEngine.epochDayFromMillis(row.dayStartMs)
            val m = grouped.getOrPut(d) { mutableMapOf() }
            m[row.sessionId] = (m[row.sessionId] ?: 0L) + row.netFocusMs
        }
        val summaries = grouped.mapValues { (d, sessions) ->
            DailyFocusSummary(d, sessions.values.maxOrNull() ?: 0L, sessions.values.sum())
        }
        val todayEpoch = backfillEngine.epochDayFromMillis(now)
        val streak = streakEngine.computeStreak(summaries, todayEpoch).currentStreak
        if (streak <= 0) return Result.success()

        prefs.edit().putString("last_streak_reminder_day", todayKey).apply()
        postReminder(streak)
        return Result.success()
    }

    private fun postReminder(streakDays: Int) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Study Streak Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
        val openPi = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Protect your ${streakDays}-day study streak")
            .setContentText("Complete at least 5 minutes of focused study before midnight to keep your streak alive.")
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        nm.notify(NOTIFICATION_ID, notif)
    }
}

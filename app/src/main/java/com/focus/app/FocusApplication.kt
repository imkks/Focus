package com.focus.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.focus.app.core.monitor.receivers.CheckServiceWorker
import com.focus.app.core.notifications.DailyNBClearOldDataWorker
import com.focus.app.core.notifications.DailyNotificationSendWorker
import com.focus.app.core.streak.StreakIconManager
import com.focus.app.core.streak.StudyStreakReminderWorker
import com.focus.app.core.usage.DailyUsageSaveToDbWorker
import com.focus.app.core.usage.PhoneLockUnlockReceiver
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point configuring Hilt DI, Hilt-backed WorkManager,
 * dynamic screen lock/unlock tracking, periodic daily usage sync, and background icon swapping.
 */
@HiltAndroidApp
class FocusApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var phoneLockUnlockReceiver: PhoneLockUnlockReceiver

    @Inject
    lateinit var streakIconManager: StreakIconManager

    private var startedActivityCount = 0

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        phoneLockUnlockReceiver.register(this)
        DailyUsageSaveToDbWorker.schedule(this)
        CheckServiceWorker.schedulePeriodic(this)
        DailyNotificationSendWorker.schedule(this)
        DailyNBClearOldDataWorker.schedule(this)
        StudyStreakReminderWorker.schedule(this)

        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    startedActivityCount += 1
                    streakIconManager.setForeground(startedActivityCount > 0)
                }

                override fun onActivityStopped(activity: Activity) {
                    startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                    streakIconManager.setForeground(startedActivityCount > 0)
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }
}

package com.focus.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.focus.app.core.monitor.receivers.CheckServiceWorker
import com.focus.app.core.usage.DailyUsageSaveToDbWorker
import com.focus.app.core.usage.PhoneLockUnlockReceiver
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point configuring Hilt DI, Hilt-backed WorkManager,
 * dynamic screen lock/unlock tracking, and periodic daily usage sync.
 */
@HiltAndroidApp
class FocusApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var phoneLockUnlockReceiver: PhoneLockUnlockReceiver

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        phoneLockUnlockReceiver.register(this)
        DailyUsageSaveToDbWorker.schedule(this)
        CheckServiceWorker.schedulePeriodic(this)
    }
}

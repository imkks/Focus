package com.focus.app.core.monitor.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.focus.app.core.focus.FocusAlarmScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Marks usage cache for refresh on timezone change and reschedules Focus Timer & Schedule alarms.
 */
@AndroidEntryPoint
class TimeZoneChangedReceiver : BroadcastReceiver() {

    @Inject lateinit var prefs: SharedPreferences
    @Inject lateinit var alarmScheduler: FocusAlarmScheduler

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_TIMEZONE_CHANGED) return
        prefs.edit().putLong("TODAY_EVENT_SYNC_RESET_EXPIRY_TIME", 0L).apply()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                alarmScheduler.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}

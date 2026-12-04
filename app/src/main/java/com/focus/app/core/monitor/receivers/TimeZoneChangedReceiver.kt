package com.focus.app.core.monitor.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Marks usage cache for refresh on timezone change; M4 adds Focus Schedule alarm rescheduling.
 */
@AndroidEntryPoint
class TimeZoneChangedReceiver : BroadcastReceiver() {

    @Inject lateinit var prefs: SharedPreferences

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_TIMEZONE_CHANGED) return
        prefs.edit().putLong("TODAY_EVENT_SYNC_RESET_EXPIRY_TIME", 0L).apply()
    }
}

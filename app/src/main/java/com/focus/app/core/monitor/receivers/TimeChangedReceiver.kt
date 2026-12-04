package com.focus.app.core.monitor.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Anti-tamper guard on manual clock change (TIME_SET).
 * Resets usage sync baseline; M4 adds active Focus session termination.
 */
@AndroidEntryPoint
class TimeChangedReceiver : BroadcastReceiver() {

    @Inject lateinit var prefs: SharedPreferences

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_TIME_CHANGED) return
        prefs.edit().putBoolean("EVENT_SYNC_RESET_V1", true).apply()
    }
}

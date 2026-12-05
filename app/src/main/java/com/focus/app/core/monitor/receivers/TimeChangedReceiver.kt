package com.focus.app.core.monitor.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.focus.app.core.focus.FocusAlarmReceiver
import com.focus.app.core.focus.FocusRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Anti-tamper guard on manual clock change (TIME_SET).
 * Resets usage sync baseline and ends any active Focus session cleanly.
 */
@AndroidEntryPoint
class TimeChangedReceiver : BroadcastReceiver() {

    @Inject lateinit var prefs: SharedPreferences
    @Inject lateinit var focusRepository: FocusRepository

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_TIME_CHANGED) return
        prefs.edit().putBoolean("EVENT_SYNC_RESET_V1", true).apply()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (focusRepository.endActiveSessionOnClockTamper()) {
                    FocusAlarmReceiver.postAlertNotification(
                        context = context,
                        title = "Focus Session Ended",
                        message = "Your Focus session ended since the clock time was changed.",
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}

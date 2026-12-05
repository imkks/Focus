package com.focus.app.core.usage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.entity.PhoneLockUnlockEventEntity
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.receivers.CheckServiceWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dynamic BroadcastReceiver porting Regain's Ld/H:
 * - ACTION_USER_PRESENT -> isScreenOff = false + insert UNLOCK
 * - ACTION_SCREEN_OFF -> isScreenOff = true + insert LOCK
 * - ACTION_SCREEN_ON -> isScreenOff = false (no DB write)
 */
@Singleton
class PhoneLockUnlockReceiver @Inject constructor(
    private val phoneUnlockDao: PhoneUnlockDao,
    private val monitorStateHolder: MonitorStateHolder,
) : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    @Volatile
    var isScreenOff: Boolean = false
        private set

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val now = System.currentTimeMillis()
        when (action) {
            Intent.ACTION_USER_PRESENT -> {
                isScreenOff = false
                recordEvent(now, "UNLOCK")
                com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
                if (!monitorStateHolder.isMonitorServiceRunning) {
                    CheckServiceWorker.enqueueExpedited(context)
                }
            }
            Intent.ACTION_SCREEN_OFF -> {
                isScreenOff = true
                recordEvent(now, "LOCK")
            }
            Intent.ACTION_SCREEN_ON -> {
                isScreenOff = false
            }
        }
    }

    private fun recordEvent(timestamp: Long, type: String) {
        val dateStr = synchronized(dateFormat) { dateFormat.format(Date(timestamp)) }
        scope.launch {
            runCatching {
                phoneUnlockDao.insertEvent(
                    PhoneLockUnlockEventEntity(
                        eventTimestamp = timestamp,
                        eventType = type,
                        eventDate = dateStr,
                    ),
                )
            }
        }
    }

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            context,
            this,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
    }
}

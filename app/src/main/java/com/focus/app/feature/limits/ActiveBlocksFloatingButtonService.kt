package com.focus.app.feature.limits

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.view.Gravity
import com.focus.app.core.limits.LimitRepository
import com.focus.app.core.monitor.ForegroundAppDetector
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.OverlayWindowManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Floating pill shown when an app has < 60 seconds remaining before its daily limit,
 * offering an instant "+1m" mindful grace tap matching Regain's ActiveBlocksFloatingButtonService.
 */
@AndroidEntryPoint
class ActiveBlocksFloatingButtonService : Service() {

    @Inject lateinit var overlayWindowManager: OverlayWindowManager
    @Inject lateinit var limitRepository: LimitRepository
    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector
    @Inject lateinit var monitorStateHolder: MonitorStateHolder

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val PILL_KEY = "active_block_1m_pill"
        private const val EXTRA_APP_ID = "extra_app_id"
        private const val ACTION_SHOW = "ACTION_SHOW_ACTIVE_BLOCK_PILL"
        private const val ACTION_HIDE = "ACTION_HIDE_ACTIVE_BLOCK_PILL"

        fun show(context: Context, appId: String) {
            val intent = Intent(context, ActiveBlocksFloatingButtonService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_APP_ID, appId)
            }
            runCatching { context.startService(intent) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, ActiveBlocksFloatingButtonService::class.java).apply {
                action = ACTION_HIDE
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                overlayWindowManager.dismissFloatingPill(PILL_KEY)
                stopSelf()
            }
            ACTION_SHOW -> {
                val appId = intent.getStringExtra(EXTRA_APP_ID).orEmpty()
                if (appId.isNotBlank()) {
                    val shortName = appId.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                    overlayWindowManager.showFloatingPill(
                        key = PILL_KEY,
                        title = "1m left · $shortName",
                        subtitle = "Tap +1 More Min",
                        accentColorHex = "#FBBF24",
                        gravity = Gravity.TOP or Gravity.END,
                        yOffsetDp = 120,
                        onTap = {
                            scope.launch {
                                limitRepository.applyOneMoreMin(appId)
                                monitorStateHolder.oneMoreMinNotifiedAppId = null
                                foregroundAppDetector.invalidateCache()
                                overlayWindowManager.dismissFloatingPill(PILL_KEY)
                                stopSelf()
                            }
                        },
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        overlayWindowManager.dismissFloatingPill(PILL_KEY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

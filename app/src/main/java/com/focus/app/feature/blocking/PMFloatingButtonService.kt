package com.focus.app.feature.blocking

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.view.Gravity
import com.focus.app.core.monitor.OverlayWindowManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Floating "Study Mode · Tag" pill displayed while Study Mode is evaluating YouTube/Browsers.
 */
@AndroidEntryPoint
class PMFloatingButtonService : Service() {

    @Inject lateinit var overlayWindowManager: OverlayWindowManager

    companion object {
        private const val PILL_KEY = "pm_floating_tag_pill"
        private const val EXTRA_APP_ID = "extra_app_id"
        private const val EXTRA_CHANNEL = "extra_channel"
        private const val EXTRA_DOMAIN = "extra_domain"
        private const val ACTION_SHOW = "ACTION_SHOW_PM_PILL"
        private const val ACTION_HIDE = "ACTION_HIDE_PM_PILL"

        fun show(context: Context, appId: String, channelName: String?, domain: String?) {
            val intent = Intent(context, PMFloatingButtonService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_APP_ID, appId)
                putExtra(EXTRA_CHANNEL, channelName.orEmpty())
                putExtra(EXTRA_DOMAIN, domain.orEmpty())
            }
            runCatching { context.startService(intent) }
        }

        fun hide(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, PMFloatingButtonService::class.java).apply { action = ACTION_HIDE },
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            overlayWindowManager.dismissFloatingPill(PILL_KEY)
            stopSelf()
            return START_NOT_STICKY
        }

        val appId = intent?.getStringExtra(EXTRA_APP_ID).orEmpty()
        val channel = intent?.getStringExtra(EXTRA_CHANNEL).orEmpty()
        val domain = intent?.getStringExtra(EXTRA_DOMAIN).orEmpty()
        val contextLabel = channel.ifBlank { domain }.ifBlank { "Study Mode" }

        overlayWindowManager.showFloatingPill(
            key = PILL_KEY,
            title = "Study Mode · $contextLabel",
            subtitle = "Tap to tag Productive / Keyword",
            accentColorHex = "#34D399",
            gravity = Gravity.BOTTOM or Gravity.END,
            yOffsetDp = 96,
            onTap = {
                val activityIntent = PMTagOverlayActivity.createIntent(
                    context = this,
                    appId = appId,
                    channelName = channel,
                    domain = domain,
                )
                runCatching { startActivity(activityIntent) }
            },
        )
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        overlayWindowManager.dismissFloatingPill(PILL_KEY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

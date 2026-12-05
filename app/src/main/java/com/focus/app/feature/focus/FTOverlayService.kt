package com.focus.app.feature.focus

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.view.Gravity
import com.focus.app.MainActivity
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.FocusSessionStatsEngine
import com.focus.app.core.focus.PomodoroEngine
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.core.monitor.OverlayWindowManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Floating minimized Focus timer badge shown while using allowed apps during active Focus Mode.
 */
@AndroidEntryPoint
class FTOverlayService : Service() {

    @Inject lateinit var overlayWindowManager: OverlayWindowManager
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var statsEngine: FocusSessionStatsEngine
    @Inject lateinit var pomodoroEngine: PomodoroEngine

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickJob: Job? = null

    companion object {
        private const val PILL_KEY = "ft_minimized_timer_pill"
        private const val ACTION_SHOW = "ACTION_SHOW_FT_PILL"
        private const val ACTION_HIDE = "ACTION_HIDE_FT_PILL"

        fun show(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, FTOverlayService::class.java).apply { action = ACTION_SHOW },
                )
            }
        }

        fun hide(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, FTOverlayService::class.java).apply { action = ACTION_HIDE },
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            tickJob?.cancel()
            overlayWindowManager.dismissFloatingPill(PILL_KEY)
            stopSelf()
            return START_NOT_STICKY
        }

        if (tickJob?.isActive != true) {
            tickJob = scope.launch {
                while (isActive) {
                    val active = focusRepository.getActiveSession()
                    if (active == null) {
                        overlayWindowManager.dismissFloatingPill(PILL_KEY)
                        stopSelf()
                        break
                    }
                    val now = System.currentTimeMillis()
                    val events = focusRepository.getEventsForSession(active.id)
                    val timing = statsEngine.computeLiveTiming(active, events, now)
                    val pom = pomodoroEngine.evaluateCurrentPhase(active, events, now)
                    val mode = FocusMode.fromString(active.mode)
                    val timeLabel = when (mode) {
                        FocusMode.STOPWATCH -> formatDurationMillis(timing.elapsedFocusMs)
                        FocusMode.POMODORO -> formatDurationMillis(pom.remainingPhaseMs)
                        FocusMode.TIMER -> formatDurationMillis(timing.remainingMs)
                    }
                    val subLabel = when {
                        timing.isOnBreak -> "Break active"
                        timing.isPaused -> "Paused"
                        else -> "Tap to return"
                    }
                    overlayWindowManager.showFloatingPill(
                        key = PILL_KEY,
                        title = "Focus · $timeLabel",
                        subtitle = subLabel,
                        accentColorHex = "#22D3EE",
                        gravity = Gravity.TOP or Gravity.START,
                        yOffsetDp = 120,
                        onTap = {
                            runCatching {
                                startActivity(
                                    Intent(this@FTOverlayService, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                    },
                                )
                            }
                        },
                    )
                    delay(1_000L)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        tickJob?.cancel()
        overlayWindowManager.dismissFloatingPill(PILL_KEY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

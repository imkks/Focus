package com.focus.app.feature.focus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.focus.app.MainActivity
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.FocusSessionStatsEngine
import com.focus.app.core.focus.PomodoroEngine
import com.focus.app.core.focus.PomodoroPhase
import com.focus.app.core.monitor.ForegroundAppDetector
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.usage.formatDurationMillis
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Full-screen Focus Mode lock overlay shown when the user opens a blocked app, launcher, or recents
 * during an active Focus Timer / Pomodoro / Schedule session.
 */
@AndroidEntryPoint
class FTOverlayActivity : ComponentActivity() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var statsEngine: FocusSessionStatsEngine
    @Inject lateinit var pomodoroEngine: PomodoroEngine
    @Inject lateinit var monitorStateHolder: MonitorStateHolder
    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector

    companion object {
        private const val EXTRA_APP_ID = "extra_app_id"

        fun createIntent(context: Context, appId: String): Intent {
            return Intent(context, FTOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_APP_ID, appId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            returnToFocusApp()
        }
        renderUi(intent)
    }

    override fun onResume() {
        super.onResume()
        monitorStateHolder.isOverlayCurrentlyVisible = true
    }

    override fun onPause() {
        monitorStateHolder.isOverlayCurrentlyVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        monitorStateHolder.isOverlayCurrentlyVisible = false
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderUi(intent)
    }

    private fun renderUi(intent: Intent) {
        val blockedPkg = intent.getStringExtra(EXTRA_APP_ID).orEmpty()
        setContent {
            MaterialTheme {
                var modeLabel by remember { mutableStateOf("FOCUS") }
                var timeLabel by remember { mutableStateOf("Stay Focused") }
                var isStrict by remember { mutableStateOf(false) }
                var activeSessionId by remember { mutableLongStateOf(-1L) }

                LaunchedEffect(Unit) {
                    while (true) {
                        val session = focusRepository.getActiveSession()
                        if (session == null) {
                            modeLabel = "Focus Schedule Active"
                            timeLabel = "Scheduled deep work window is active."
                            isStrict = false
                            activeSessionId = -1L
                        } else {
                            activeSessionId = session.id
                            isStrict = session.isStrictMode
                            val now = System.currentTimeMillis()
                            val events = focusRepository.getEventsForSession(session.id)
                            val timing = statsEngine.computeLiveTiming(session, events, now)
                            val pomState = pomodoroEngine.evaluateCurrentPhase(session, events, now)
                            modeLabel = "${session.mode} · ${pomState.phase.name}"
                            timeLabel = if (FocusMode.fromString(session.mode) == FocusMode.STOPWATCH &&
                                pomState.phase == PomodoroPhase.FOCUS
                            ) {
                                "Elapsed: ${formatDurationMillis(timing.elapsedFocusMs)}"
                            } else {
                                "Remaining: ${formatDurationMillis(pomState.remainingPhaseMs)}"
                            }
                        }
                        delay(1_000L)
                    }
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = "Blocked During Focus",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "App: $blockedPkg",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { returnToFocusApp() },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Return to Focus")
                                }
                                if (!isStrict && activeSessionId > 0L) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = {
                                            lifecycleScope.launch {
                                                focusRepository.endSession(activeSessionId, markDeleted = false)
                                                finish()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("End Focus Session")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun returnToFocusApp() {
        foregroundAppDetector.invalidateCache()
        monitorStateHolder.lastOverlayLaunchTs = System.currentTimeMillis()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
        finish()
    }
}

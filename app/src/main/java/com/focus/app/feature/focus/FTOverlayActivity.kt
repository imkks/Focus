package com.focus.app.feature.focus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.DesaturatedAppIconTile
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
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
            FocusTheme {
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

                val shortAppName = blockedPkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { "App" }
                val auroraGlow = Brush.radialGradient(
                    colors = listOf(FocusPalette.Indigo.copy(alpha = 0.2f), FocusPalette.Canvas),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FocusPalette.Canvas)
                        .background(auroraGlow)
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    StatusPillBadge(
                        text = if (isStrict) "STRICT FOCUS LOCK" else "FOCUS SANCTUARY ACTIVE",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        leadingIcon = Icons.Rounded.Shield,
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    DesaturatedAppIconTile(
                        packageName = blockedPkg.ifBlank { null },
                        size = 72.dp,
                        iconSize = 34.dp,
                        cornerRadius = 20.dp,
                        showLockBadge = true,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    BentoCard(
                        containerColor = FocusPalette.ElevatedSurface,
                        borderColor = FocusPalette.BorderHairline,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Text(
                            text = "$shortAppName is blocked during focus",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = modeLabel,
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = timeLabel,
                            color = FocusPalette.Cyan,
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    SilkAlabasterButton(
                        text = "Return to Focus",
                        onClick = { returnToFocusApp() },
                    )
                    if (!isStrict && activeSessionId > 0L) {
                        var showEndConfirm by remember { mutableStateOf(false) }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "End Focus Session",
                            color = FocusPalette.Coral,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showEndConfirm = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        if (showEndConfirm) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { showEndConfirm = false },
                                containerColor = FocusPalette.CardSurface,
                                titleContentColor = FocusPalette.TextPrimary,
                                textContentColor = FocusPalette.TextSecondary,
                                title = { Text("End Focus Session?") },
                                text = {
                                    Text("You'll lose your active focus momentum and streak if you stop focusing early.")
                                },
                                confirmButton = {
                                    androidx.compose.material3.TextButton(
                                        onClick = {
                                            showEndConfirm = false
                                            lifecycleScope.launch {
                                                focusRepository.endSession(activeSessionId, markDeleted = false)
                                                finish()
                                            }
                                        },
                                    ) {
                                        Text("End Session", color = FocusPalette.Coral)
                                    }
                                },
                                dismissButton = {
                                    androidx.compose.material3.TextButton(onClick = { showEndConfirm = false }) {
                                        Text("Keep Focusing", color = FocusPalette.Cyan)
                                    }
                                },
                            )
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

package com.focus.app.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.focus.app.core.focus.AfterSessionResult
import com.focus.app.core.focus.AppAccessControl
import com.focus.app.core.focus.AppRestrictionType
import com.focus.app.core.focus.CelebrationTier
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.PomodoroPhase
import com.focus.app.core.usage.formatDurationMillis

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    val active = uiState.activeSession
    val cfg = uiState.config
    val goalMs = cfg.dailyStudyGoalMins.coerceAtLeast(1) * 60_000L
    val goalProgress = (uiState.todayNetFocusMs.toFloat() / goalMs.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Today's Focus: ${formatDurationMillis(uiState.todayNetFocusMs)} / ${cfg.dailyStudyGoalMins}m",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (active != null) {
            item {
                ActiveSessionCard(uiState = uiState, viewModel = viewModel)
            }
        } else {
            item {
                TimerSetupCard(uiState = uiState, viewModel = viewModel)
            }
        }

        item {
            FocusMusicCard(uiState = uiState, viewModel = viewModel)
        }

        item {
            RestrictionsCard(uiState = uiState, viewModel = viewModel)
        }

        if (uiState.recentSessions.isNotEmpty()) {
            item {
                Text("Recent Sessions", style = MaterialTheme.typography.titleSmall)
            }
            items(uiState.recentSessions.take(8), key = { it.id }) { session ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("${session.mode} (${session.status})", style = MaterialTheme.typography.bodyMedium)
                            val elapsed = (session.endTime ?: System.currentTimeMillis()) - session.startTime
                            Text("Span: ${formatDurationMillis(elapsed.coerceAtLeast(0L))}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (session.scheduleId != null) {
                            Text("Scheduled", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    val afterResult = uiState.afterSessionResult
    if (afterResult != null) {
        AfterSessionDialog(
            result = afterResult,
            onDismiss = viewModel::dismissAfterSessionDialog,
        )
    }
}

@Composable
private fun ActiveSessionCard(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
) {
    val active = uiState.activeSession ?: return
    val pomState = uiState.pomodoroState
    val timing = uiState.liveTiming
    val mode = FocusMode.fromString(active.mode)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            val phaseText = pomState?.phase?.name ?: "FOCUS"
            Text(
                text = if (mode == FocusMode.POMODORO && pomState != null) {
                    "POMODORO · Round ${pomState.currentRound} (${phaseText})"
                } else {
                    "${mode.name} · $phaseText"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            val timeLabel = if (mode == FocusMode.STOPWATCH && pomState?.phase == PomodoroPhase.FOCUS) {
                "Elapsed: ${formatDurationMillis(timing?.elapsedFocusMs ?: 0L)}"
            } else {
                "Remaining: ${formatDurationMillis(pomState?.remainingPhaseMs ?: 0L)}"
            }
            Text(timeLabel, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Net focused: ${formatDurationMillis(timing?.elapsedFocusMs ?: 0L)}",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pomState?.phase == PomodoroPhase.PAUSED ||
                    pomState?.phase == PomodoroPhase.SHORT_BREAK ||
                    pomState?.phase == PomodoroPhase.LONG_BREAK
                ) {
                    Button(onClick = viewModel::resumeSession) {
                        Text("Resume Focus")
                    }
                } else {
                    OutlinedButton(onClick = viewModel::pauseSession) {
                        Text("Pause")
                    }
                    OutlinedButton(onClick = { viewModel.takeBreak(isLongBreak = false) }) {
                        Text("Short Break")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::finishSession) {
                    Text("Finish & Save")
                }
                if (!active.isStrictMode) {
                    TextButton(onClick = viewModel::giveUpSession) {
                        Text("Give Up")
                    }
                } else {
                    Text("Strict Mode Active", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerSetupCard(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
) {
    val cfg = uiState.config
    val selectedMode = FocusMode.fromString(cfg.defaultMode)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Start a Focus Session", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { viewModel.setMode(mode) },
                        label = { Text(mode.name) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Tag", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.tags.forEach { tag ->
                    FilterChip(
                        selected = cfg.selectedTagId == tag.id,
                        onClick = { viewModel.selectTag(tag.id) },
                        label = { Text(tag.tagName) },
                    )
                }
            }

            if (selectedMode != FocusMode.STOPWATCH) {
                Spacer(modifier = Modifier.height(8.dp))
                StepperRow(
                    label = "Focus Duration",
                    valueText = "${cfg.timerDurationMs / 60_000L} min",
                    onMinus = { viewModel.adjustTimerMinutes(-5) },
                    onPlus = { viewModel.adjustTimerMinutes(5) },
                )
            }

            if (selectedMode == FocusMode.POMODORO) {
                StepperRow(
                    label = "Short Break",
                    valueText = "${cfg.breakDurationMs / 60_000L} min",
                    onMinus = { viewModel.adjustBreakMinutes(-1) },
                    onPlus = { viewModel.adjustBreakMinutes(1) },
                )
                StepperRow(
                    label = "Long Break",
                    valueText = "${cfg.longBreakDurationMs / 60_000L} min",
                    onMinus = { viewModel.adjustLongBreakMinutes(-5) },
                    onPlus = { viewModel.adjustLongBreakMinutes(5) },
                )
                StepperRow(
                    label = "Rounds / Cycle",
                    valueText = "${cfg.pomodoroRoundsPerCycle}",
                    onMinus = { viewModel.adjustPomodoroRounds(-1) },
                    onPlus = { viewModel.adjustPomodoroRounds(1) },
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow("Strict Mode (lock Give Up)", cfg.isStrictMode, viewModel::setStrictMode)
            ToggleRow("Block Launcher & Recents", cfg.isLauncherBlocked, viewModel::setLauncherBlocked)
            ToggleRow("Uninstall Guard", cfg.isUninstallBlocked, viewModel::setUninstallBlocked)
            ToggleRow("Block Notifications", cfg.isNotificationsBlocked, viewModel::setNotificationsBlocked)

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = viewModel::startSession,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start ${selectedMode.name}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusMusicCard(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Focus Music", style = MaterialTheme.typography.titleSmall)
                if (uiState.musicPlayback.isPlaying) {
                    TextButton(onClick = viewModel::stopMusic) {
                        Text("Stop")
                    }
                }
            }
            Text(uiState.musicPlayback.statusMessage, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.musicCatalog.forEach { track ->
                    FilterChip(
                        selected = uiState.config.selectedMusicId == track.id,
                        onClick = { viewModel.selectMusicTrack(track) },
                        label = { Text(track.title) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestrictionsCard(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
) {
    val enabledYtTypes = uiState.restrictions
        .filter { it.isEnabled }
        .mapNotNull { AppRestrictionType.fromString(it.restrictionType) }
        .toSet()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Focus Mode App & YouTube Rules", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            ToggleRow(
                label = "YouTube Shorts Blocked",
                checked = AppRestrictionType.YOUTUBE_SHORTS in enabledYtTypes ||
                    AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS in enabledYtTypes,
                onCheckedChange = { viewModel.toggleYouTubeRestriction(AppRestrictionType.YOUTUBE_SHORTS, it) },
            )
            ToggleRow(
                label = "YouTube Homepage Hidden",
                checked = AppRestrictionType.YOUTUBE_HOMEPAGE in enabledYtTypes,
                onCheckedChange = { viewModel.toggleYouTubeRestriction(AppRestrictionType.YOUTUBE_HOMEPAGE, it) },
            )
            ToggleRow(
                label = "YouTube Distracting Channels Blocked",
                checked = AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS in enabledYtTypes,
                onCheckedChange = {
                    viewModel.toggleYouTubeRestriction(AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS, it)
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Tap app chip to cycle BLOCKED → RESTRICTED → ALLOWED:", style = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.allowedApps.take(12).forEach { app ->
                    val ctrl = AppAccessControl.fromString(app.accessControl)
                    val shortName = app.appId.substringAfterLast('.')
                    FilterChip(
                        selected = ctrl == AppAccessControl.BLOCKED,
                        onClick = { viewModel.cycleAppAccess(app.appId, ctrl) },
                        label = { Text("$shortName: ${ctrl.name}") },
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onMinus) { Text("-") }
            Text(valueText, modifier = Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AfterSessionDialog(
    result: AfterSessionResult,
    onDismiss: () -> Unit,
) {
    val badge = when (result.celebrationTier) {
        CelebrationTier.GOAL_COMPLETE -> "Goal 100% Celebration!"
        CelebrationTier.MILESTONE_CONFETTI -> "Milestone ${result.crossedMilestone}% Confetti!"
        CelebrationTier.NONE -> "Session Saved"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${result.percentOfGoal}% of Daily Goal · $badge") },
        text = {
            Column {
                Text(result.headline, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(result.subtext, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
    )
}

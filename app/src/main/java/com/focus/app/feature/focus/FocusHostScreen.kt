package com.focus.app.feature.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.permissions.FocusPermissionGateDialog
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusHostScreen(
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher? = null,
    modifier: Modifier = Modifier,
    initialSubTab: Int = 0,
    autoStartToken: Int = 0,
    autoStartScheduleId: Long? = null,
    autoStartOverrideDurationMs: Long? = null,
    onConsumedScheduleStart: () -> Unit = {},
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var subTabIndex by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 1)) }
    // Start at 0, not autoStartToken: if Planner first composes after Home
    // already incremented the token, the start request must still fire.
    var lastHandledStartToken by rememberSaveable { mutableIntStateOf(0) }
    var showMusicPicker by remember { mutableStateOf(false) }

    LaunchedEffect(initialSubTab) {
        subTabIndex = initialSubTab.coerceIn(0, 1)
    }

    LaunchedEffect(autoStartToken) {
        if (autoStartToken > lastHandledStartToken) {
            lastHandledStartToken = autoStartToken
            // ViewModel re-checks for a live session and applies the
            // permission gate; uiState may not have emitted yet here.
            viewModel.startSession(autoStartScheduleId, autoStartOverrideDurationMs)
            onConsumedScheduleStart()
        }
    }

    // Returning from Settings (or re-entering the app): continue a pending
    // start/resume if permissions were granted, otherwise refresh the gate
    // dialog / surface degraded protection for a live session.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // If a focus session is actively running, immerse directly in the Focus Sanctuary
    if (uiState.activeSession != null) {
        FocusTimerScreen(
            uiState = uiState,
            viewModel = viewModel,
            modifier = modifier,
        )
        PermissionGateHost(viewModel, permissionManager, permissionGrantWatcher)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Planner",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineLarge,
                )

                val selectedTrackName = uiState.musicCatalog
                    .firstOrNull { it.id == uiState.config.selectedMusicId }
                    ?.title ?: "No Sound"

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showMusicPicker = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = FocusPalette.Indigo,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = selectedTrackName,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }

            SegmentedPillTabs(
                options = listOf("Rhythms", "Quick Focus"),
                selectedIndex = subTabIndex,
                onSelect = { subTabIndex = it },
                activeColor = FocusPalette.SilkAlabaster,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        when (subTabIndex) {
            0 -> SchedulesScreen(
                uiState = uiState,
                viewModel = viewModel,
                onOpenQuickFocus = { subTabIndex = 1 },
            )
            1 -> FocusTimerScreen(
                uiState = uiState,
                viewModel = viewModel,
            )
        }
    }

    if (showMusicPicker && uiState.musicCatalog.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showMusicPicker = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Ambient Soundscape") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.musicCatalog.forEach { track ->
                        val selected = track.id == uiState.config.selectedMusicId
                        StatusPillBadge(
                            text = track.title,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Cyan else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Cyan else FocusPalette.BorderHairline,
                            onClick = {
                                viewModel.selectMusicTrack(track)
                                showMusicPicker = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMusicPicker = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    PermissionGateHost(viewModel, permissionManager, permissionGrantWatcher)
}

@Composable
private fun PermissionGateHost(
    viewModel: FocusViewModel,
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher?,
) {
    val gate by viewModel.permissionGateState.collectAsStateWithLifecycle()
    val currentGate = gate ?: return
    FocusPermissionGateDialog(
        gate = currentGate,
        permissionManager = permissionManager,
        permissionGrantWatcher = permissionGrantWatcher,
        onContinueAnyway = { viewModel.continuePastPermissionGate() },
        onDismiss = { viewModel.dismissPermissionGate() },
        onEndSession = { viewModel.endSessionFromPermissionGate() },
        onRecheck = { viewModel.refreshPermissionsOnResume() },
    )
}

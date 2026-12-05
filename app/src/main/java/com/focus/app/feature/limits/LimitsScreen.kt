package com.focus.app.feature.limits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import com.focus.app.ui.components.TintedAppIconBox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.core.limits.AppLimitWithUsage
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun LimitsScreen(
    modifier: Modifier = Modifier,
    viewModel: LimitsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshServiceStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Monitor & Proxy Launcher Status Card
        item {
            BentoCard(
                contentPadding = PaddingValues(16.dp),
                ambientGlowColor = if (state.isMonitorRunning) FocusPalette.Mint else FocusPalette.Gold,
                ambientGlowAlignment = Alignment.TopEnd,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TintedAppIconBox(
                            icon = Icons.Rounded.Shield,
                            tint = if (state.isMonitorRunning) FocusPalette.Mint else FocusPalette.Gold,
                            containerColor = if (state.isMonitorRunning) FocusPalette.MintContainer else FocusPalette.GoldContainer,
                            borderColor = if (state.isMonitorRunning) FocusPalette.MintBorder else FocusPalette.GoldBorder,
                            size = 40.dp,
                            iconSize = 18.dp,
                        )
                        Column {
                            Text(
                                text = "Guardrail Shield",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (state.isMonitorRunning) {
                                    "Real-time protection active" + if (state.isProxyLauncherActive) " · Launcher synced" else ""
                                } else {
                                    "Paused · Tap Start to protect limits"
                                },
                                color = FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    StatusPillBadge(
                        text = if (state.isMonitorRunning) "Active" else "Start",
                        accentColor = if (state.isMonitorRunning) FocusPalette.Mint else FocusPalette.Gold,
                        containerColor = if (state.isMonitorRunning) FocusPalette.MintContainer else FocusPalette.GoldContainer,
                        borderColor = if (state.isMonitorRunning) FocusPalette.MintBorder else FocusPalette.GoldBorder,
                        showDot = state.isMonitorRunning,
                        onClick = viewModel::toggleMonitorService,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                StatusPillBadge(
                    text = if (state.isProxyLauncherActive) "Proxy Launcher Active" else "Enable Proxy Launcher",
                    accentColor = FocusPalette.Indigo,
                    containerColor = FocusPalette.IndigoContainer,
                    borderColor = FocusPalette.IndigoBorder,
                    onClick = viewModel::openProxyLauncherChooser,
                )
            }
        }

        // Section Header + Add Limit
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "App Limits (${state.limits.size})",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showAddDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = FocusPalette.Mint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Add limit",
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (state.limits.isEmpty()) {
            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        text = "No app limits configured",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap + Add limit to set daily quotas with mindful breathing delays and strict emergency limits.",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            items(state.limits, key = { it.limit.appId }) { item ->
                AppLimitRow(
                    item = item,
                    onTogglePause = {
                        val paused = (item.limit.pauseExpiryTime ?: 0L) > System.currentTimeMillis()
                        viewModel.togglePause(item.limit.appId, paused)
                    },
                    onDelete = { viewModel.deleteLimit(item.limit.appId) },
                )
            }
        }
    }

    if (showAddDialog) {
        AddLimitDialog(
            apps = state.installedApps,
            suggestedMins = state.suggestedLimitMins,
            onAppPicked = viewModel::loadSuggestedLimit,
            onDismiss = { showAddDialog = false },
            onSave = { appId, mins, diff, strict ->
                viewModel.saveLimit(appId, mins, diff, strict)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun AppLimitRow(
    item: AppLimitWithUsage,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit,
) {
    val paused = (item.limit.pauseExpiryTime ?: 0L) > System.currentTimeMillis()
    val limitMs = (item.limit.appLimitMins.coerceAtLeast(1) * 60_000f)
    val ratio = (item.todayUsageMs / limitMs).coerceIn(0f, 1f)
    val pct = (ratio * 100f).toInt()
    val isWarning = pct >= 75 || item.limit.isStrictModeEnabled

    BentoCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TintedAppIconBox(
                    icon = Icons.Rounded.Apps,
                    tint = if (isWarning) FocusPalette.Coral else FocusPalette.Mint,
                    containerColor = if (isWarning) FocusPalette.CoralContainer else FocusPalette.MintContainer,
                    borderColor = if (isWarning) FocusPalette.CoralBorder else FocusPalette.MintBorder,
                )
                Column {
                    Text(
                        text = item.appName,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.limit.isStrictModeEnabled) {
                            StatusPillBadge(
                                text = "Strict · ${item.euLeftToday} uses left",
                                accentColor = FocusPalette.Coral,
                                containerColor = FocusPalette.CoralContainer,
                                borderColor = FocusPalette.CoralBorder,
                            )
                        } else {
                            StatusPillBadge(
                                text = "${item.limit.difficulty} mode",
                                accentColor = FocusPalette.Mint,
                                containerColor = FocusPalette.MintContainer,
                                borderColor = FocusPalette.MintBorder,
                            )
                        }
                        if (paused) {
                            StatusPillBadge(
                                text = "Paused 30m",
                                accentColor = FocusPalette.Gold,
                                containerColor = FocusPalette.GoldContainer,
                                borderColor = FocusPalette.GoldBorder,
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePause),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (paused) "Resume" else "Pause 30m",
                            tint = FocusPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = FocusPalette.Coral,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${formatDurationMillis(item.todayUsageMs)} / ${item.limit.appLimitMins}m daily limit",
                color = FocusPalette.TextSecondary,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            )
            Text(
                text = "$pct%",
                color = if (isWarning) FocusPalette.Coral else FocusPalette.Mint,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(FocusPalette.ElevatedSurface),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceAtLeast(0.03f))
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isWarning) {
                            Brush.horizontalGradient(listOf(FocusPalette.Coral, FocusPalette.Gold))
                        } else {
                            Brush.horizontalGradient(listOf(FocusPalette.Mint, FocusPalette.MintBright))
                        },
                    ),
            )
        }
    }
}

@Composable
private fun AddLimitDialog(
    apps: List<InstalledAppMetaEntity>,
    suggestedMins: Int,
    onAppPicked: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, Int, AppLimitDifficulty, Boolean) -> Unit,
) {
    var selectedApp by remember { mutableStateOf(apps.firstOrNull()) }
    var search by remember { mutableStateOf("") }
    var limitText by remember(suggestedMins) { mutableStateOf(suggestedMins.toString()) }
    var difficulty by remember { mutableStateOf(AppLimitDifficulty.NORMAL) }
    var strictMode by remember { mutableStateOf(false) }

    val filteredApps = remember(apps, search) {
        val q = search.trim()
        if (q.isEmpty()) apps.take(25)
        else apps.filter { it.appName.contains(q, true) || it.appId.contains(q, true) }.take(25)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FocusPalette.CardSurface,
        titleContentColor = FocusPalette.TextPrimary,
        textContentColor = FocusPalette.TextSecondary,
        title = { Text("Add App Limit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search installed apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.height(140.dp)) {
                    items(filteredApps, key = { it.appId }) { app ->
                        val isSelected = selectedApp?.appId == app.appId
                        Text(
                            text = (if (isSelected) "✓ " else "") + app.appName,
                            color = if (isSelected) FocusPalette.Mint else FocusPalette.TextPrimary,
                            style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedApp = app
                                    onAppPicked(app.appId)
                                }
                                .padding(vertical = 6.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter(Char::isDigit) },
                    label = { Text("Daily limit (mins, suggested $suggestedMins)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLimitDifficulty.entries.forEach { d ->
                        val selected = difficulty == d
                        StatusPillBadge(
                            text = d.raw,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Mint else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                            onClick = { difficulty = d },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { strictMode = !strictMode },
                ) {
                    Checkbox(checked = strictMode, onCheckedChange = { strictMode = it })
                    Text("Strict Mode", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkg = selectedApp?.appId ?: return@Button
                    val mins = limitText.toIntOrNull()?.coerceAtLeast(1) ?: suggestedMins
                    onSave(pkg, mins, difficulty, strictMode)
                },
                enabled = selectedApp != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FocusPalette.SilkAlabaster,
                    contentColor = FocusPalette.SilkAlabasterInk,
                ),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = FocusPalette.TextSecondary)
            }
        },
    )
}

package com.focus.app.feature.limits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Foreground Monitor & Proxy Launcher", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Monitor Service: ${if (state.isMonitorRunning) "Running (900ms)" else "Stopped"} · " +
                            "Proxy Launcher: ${if (state.isProxyLauncherActive) "Active" else "Off"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::toggleMonitorService) {
                            Text(if (state.isMonitorRunning) "Stop Monitor" else "Start Monitor")
                        }
                        OutlinedButton(onClick = viewModel::openProxyLauncherChooser) {
                            Text("Proxy Launcher")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("App Limits (${state.limits.size})", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showAddDialog = true }) {
                    Text("+ Add Limit")
                }
            }
        }

        if (state.limits.isEmpty()) {
            item {
                Text(
                    text = "No app limits yet. Tap + Add Limit to set a daily limit with snooze & doom-scroll guards.",
                    style = MaterialTheme.typography.bodyMedium,
                )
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
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(item.appName, style = MaterialTheme.typography.titleSmall)
                Text("${item.limit.appLimitMins}m/day", style = MaterialTheme.typography.labelLarge)
            }
            Text(
                text = "Today: ${formatDurationMillis(item.todayUsageMs)} · " +
                    "Mode: ${item.limit.difficulty} · EU left: ${item.euLeftToday}/${item.limit.euTotal}" +
                    (if (item.limit.isStrictModeEnabled) " · Strict" else "") +
                    (if (paused) " · Paused 30m" else ""),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTogglePause) {
                    Text(if (paused) "Resume" else "Pause 30m")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete")
                }
            }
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
                            style = if (isSelected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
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
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d.raw) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { strictMode = !strictMode },
                ) {
                    Checkbox(checked = strictMode, onCheckedChange = { strictMode = it })
                    Text("Strict Mode", style = MaterialTheme.typography.bodyMedium)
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
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

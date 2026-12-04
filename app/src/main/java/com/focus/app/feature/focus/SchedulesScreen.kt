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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.focus.app.core.focus.ScheduleConfigStatus
import com.focus.app.core.focus.ScheduleType

@Composable
fun SchedulesScreen(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("+ New Focus Schedule")
            }
        }

        if (uiState.schedules.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("No Focus Schedules Yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Create repeating or one-time deep work windows with automatic app blocking and schedule streaks.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else {
            items(uiState.schedules, key = { it.id }) { schedule ->
                val enabled = ScheduleConfigStatus.fromString(schedule.configStatus) == ScheduleConfigStatus.ACTIVE
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(schedule.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${viewModel.formatStartTime(schedule.startMinutesOfDay)} · ${schedule.durationMinutes}m · ${schedule.scheduleType}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = "Days: ${formatDaysLabel(schedule.daysCsv)} · Streak: ${schedule.streakCount}d" +
                                        if (schedule.isStrictMode) " · Strict" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { viewModel.toggleScheduleEnabled(schedule.id, it) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { viewModel.deleteSchedule(schedule.id) }) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateScheduleDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, type, startMins, durationMins, daysCsv, strict, blockLauncher ->
                viewModel.createSchedule(
                    name = name,
                    scheduleType = type,
                    startMinutesOfDay = startMins,
                    durationMinutes = durationMins,
                    daysCsv = daysCsv,
                    isStrictMode = strict,
                    isLauncherBlocked = blockLauncher,
                )
                showCreateDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateScheduleDialog(
    onDismiss: () -> Unit,
    onCreate: (String, ScheduleType, Int, Int, String, Boolean, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("Morning Deep Work") }
    var scheduleType by remember { mutableStateOf(ScheduleType.REPEAT) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMin by remember { mutableIntStateOf(0) }
    var durationMins by remember { mutableIntStateOf(60) }
    var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
    var strict by remember { mutableStateOf(false) }
    var blockLauncher by remember { mutableStateOf(false) }

    val dayNames = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Focus Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduleType.entries.forEach { t ->
                        FilterChip(
                            selected = scheduleType == t,
                            onClick = { scheduleType = t },
                            label = { Text(t.name) },
                        )
                    }
                }
                if (scheduleType == ScheduleType.REPEAT) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        dayNames.forEach { (num, label) ->
                            FilterChip(
                                selected = num in selectedDays,
                                onClick = {
                                    selectedDays = if (num in selectedDays) selectedDays - num else selectedDays + num
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Start: %02d:%02d".format(startHour, startMin))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour + 23) % 24 }) { Text("-1h") }
                        OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                        OutlinedButton(onClick = { startMin = (startMin + 15) % 60 }) { Text("+15m") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Duration: ${durationMins}m")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { durationMins = (durationMins - 15).coerceAtLeast(15) }) { Text("-15m") }
                        OutlinedButton(onClick = { durationMins = (durationMins + 15).coerceAtMost(360) }) { Text("+15m") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Strict Mode")
                    Switch(checked = strict, onCheckedChange = { strict = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Block Launcher")
                    Switch(checked = blockLauncher, onCheckedChange = { blockLauncher = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val csv = selectedDays.sorted().joinToString(",")
                    onCreate(name, scheduleType, startHour * 60 + startMin, durationMins, csv, strict, blockLauncher)
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatDaysLabel(csv: String): String {
    val map = mapOf(1 to "Mo", 2 to "Tu", 3 to "We", 4 to "Th", 5 to "Fr", 6 to "Sa", 7 to "Su")
    return csv.split(",").mapNotNull { it.trim().toIntOrNull()?.let { d -> map[d] } }.joinToString(" ")
}

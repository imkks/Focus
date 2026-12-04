package com.focus.app.feature.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.focus.app.core.notifications.NotificationTagEngine

@Composable
fun NotificationInboxSection(
    uiState: ToolsUiState,
    viewModel: ToolsViewModel,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification Batching", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Digests: ${uiState.digestSlotsFormatted} (Next: ${uiState.nextDigestSlot})",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = uiState.nbEnabled,
                            onCheckedChange = viewModel::setNotificationBatchingEnabled,
                        )
                    }
                    if (uiState.inboxItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = viewModel::clearAllInbox) {
                            Text("Clear All (${uiState.inboxItems.size})")
                        }
                    }
                }
            }
        }

        if (uiState.inboxItems.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Scheduled Inbox Empty", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Grant Notification Access in Permissions and toggle Notification Batching on to catch scheduled notifications here.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else {
            items(uiState.inboxItems, key = { it.key }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = item.title ?: item.packageName,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (!item.text.isNullOrBlank()) {
                            Text(item.text, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = "${item.packageName} · tag=${item.tag ?: NotificationTagEngine.TAG_SCHEDULED}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { viewModel.openAndDismissNotification(item.key) }) {
                                Text("Open")
                            }
                            TextButton(onClick = { viewModel.setAppTag(item.packageName, NotificationTagEngine.TAG_INSTANT) }) {
                                Text("Always Instant")
                            }
                            TextButton(onClick = { viewModel.dismissNotification(item.key) }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingExamSection(
    uiState: ToolsUiState,
    viewModel: ToolsViewModel,
) {
    var goalMins by remember { mutableIntStateOf(120) }
    val screenBuckets = listOf(
        "lt3" to "< 3h",
        "h3_6" to "3–6h",
        "h6_9" to "6–9h",
        "h9_12" to "9–12h",
        "h12p" to "12h+",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Exam Onboarding Search (${uiState.totalExamCount} exams)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.examQuery,
                        onValueChange = viewModel::setExamQuery,
                        label = { Text("Search exam (NEET, JEE, UPSC, SAT, GATE...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        uiState.examResults.take(12).forEach { exam ->
                            FilterChip(
                                selected = uiState.selectedExamStory?.exam?.id == exam.id,
                                onClick = { viewModel.selectExam(exam) },
                                label = { Text(exam.name) },
                            )
                        }
                    }
                }
            }
        }

        val story = uiState.selectedExamStory
        if (story != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(story.exam.fullName.ifBlank { story.exam.name }, style = MaterialTheme.typography.titleSmall)
                        Text("Category: ${story.exam.category}", style = MaterialTheme.typography.bodySmall)
                        if (story.chanceLabel != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Selection odds: ${story.chanceLabel} (${story.appearedText}, ${story.seatsText})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Daily Screen-Time Self-Report", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        screenBuckets.forEach { (key, label) ->
                            FilterChip(
                                selected = uiState.screenBucketKey == key,
                                onClick = { viewModel.selectScreenBucket(key) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Text(
                        text = "Estimated daily screen baseline: ~${uiState.projectedScreenHours}h/day",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Goal Commitment: ${goalMins}m/day")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { goalMins = (goalMins - 30).coerceAtLeast(30) }) { Text("-30m") }
                            OutlinedButton(onClick = { goalMins = (goalMins + 30).coerceAtMost(480) }) { Text("+30m") }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.saveExamCommitment(goalMins) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Study Profile & Commitment")
                    }
                    if (uiState.examSavedMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(uiState.examSavedMessage, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun BackupRestoreSection(
    uiState: ToolsUiState,
    viewModel: ToolsViewModel,
) {
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Local JSON/ZIP Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Exports & restores your App Limits, Blocked Websites, Productive Mode rules, Focus Timer Config, Focus Schedules, Study Goals, and Notification Tags strictly via Storage Access Framework (zero cloud upload).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { exportLauncher.launch("focus_backup.zip") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Export Local ZIP Backup")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Restore From Backup File")
                    }
                    if (uiState.backupStatusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(uiState.backupStatusMessage, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

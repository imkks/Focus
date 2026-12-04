package com.focus.app.feature.growth

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.stamps.StudyStampFilter
import com.focus.app.core.stamps.StudyStampShape
import com.focus.app.core.streak.StreakDayStatus
import com.focus.app.core.streak.StreakIconAlias
import com.focus.app.feature.tools.BackupRestoreSection
import com.focus.app.feature.tools.NotificationInboxSection
import com.focus.app.feature.tools.OnboardingExamSection
import com.focus.app.feature.tools.ToolsViewModel

@Composable
fun GrowthHostScreen(
    modifier: Modifier = Modifier,
    viewModel: GrowthViewModel = hiltViewModel(),
    toolsViewModel: ToolsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toolsState by toolsViewModel.uiState.collectAsStateWithLifecycle()
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Streaks", "Stamps", "Coach", "Inbox", "Exams", "Backup")

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    text = { Text(title) },
                )
            }
        }
        when (subTab) {
            0 -> StreaksTab(uiState = uiState, viewModel = viewModel)
            1 -> StampsTab(uiState = uiState, viewModel = viewModel)
            2 -> CoachTab(uiState = uiState, viewModel = viewModel)
            3 -> NotificationInboxSection(uiState = toolsState, viewModel = toolsViewModel)
            4 -> OnboardingExamSection(uiState = toolsState, viewModel = toolsViewModel)
            5 -> BackupRestoreSection(uiState = toolsState, viewModel = toolsViewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreaksTab(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
) {
    val streak = uiState.streakSnapshot
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Study Streak: ${streak.currentStreak} days (Best: ${streak.longestStreak}d)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Weekly Freezes: ${streak.freezesLeftThisWeek} / ${FocusDefaults.STREAK_FREEZES_PER_ISO_WEEK} left this ISO week · 5m min session",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (streak.pendingRepair != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Repair Window Open! Complete a 30m session to restore your ${streak.pendingRepair.lostStreak}-day streak.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Daily Study Goal", style = MaterialTheme.typography.titleSmall)
                        Text("${uiState.dailyGoalMinutes} min/day · ${uiState.recentGoals.size} recent days synced", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewModel.adjustDailyGoal(-15) }) { Text("-15m") }
                        OutlinedButton(onClick = { viewModel.adjustDailyGoal(15) }) { Text("+15m") }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Last 14 Days Status", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val today = uiState.todayEpochDay
                        for (offset in -13..0) {
                            val day = today + offset
                            val status = streak.dayStatuses[day] ?: StreakDayStatus.INACTIVE
                            val tag = when (status) {
                                StreakDayStatus.COMPLETED -> "Done"
                                StreakDayStatus.FROZEN -> "Frozen"
                                StreakDayStatus.REPAIRED -> "Repaired"
                                StreakDayStatus.OPEN_TODAY -> "Today"
                                StreakDayStatus.MISSED -> "Missed"
                                StreakDayStatus.INACTIVE -> "-"
                            }
                            FilterChip(
                                selected = status == StreakDayStatus.COMPLETED || status == StreakDayStatus.REPAIRED,
                                onClick = {},
                                label = { Text("${if (offset == 0) "D0" else "D$offset"}: $tag") },
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Dynamic Launcher Icon (${StreakIconAlias.entries.size} Aliases)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Current: ${uiState.activeIconAlias.displayName} (.StreakIcon_${uiState.activeIconAlias.aliasSuffix})",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (uiState.iconStatusMessage.isNotBlank()) {
                        Text(uiState.iconStatusMessage, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.evaluateDynamicIcon(0) }) {
                            Text("Auto-Evaluate")
                        }
                        OutlinedButton(onClick = { viewModel.applyIconNow(StreakIconAlias.DEFAULT) }) {
                            Text("Reset Default")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StampsTab(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
) {
    var caption by rememberSaveable { mutableStateOf("") }
    var selectedShape by remember { mutableStateOf(StudyStampShape.SCALLOPED) }
    var borderless by rememberSaveable { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(StudyStampFilter.ORIGINAL) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            viewModel.saveStampFromUri(uri, caption, selectedFilter, selectedShape, borderless)
            caption = ""
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            viewModel.saveStampFromBitmap(bmp, caption, selectedFilter, selectedShape, borderless)
            caption = ""
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Create Study Stamp (WebP 1080px / 256px)", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH) caption = it },
                        label = { Text("Caption (${caption.length}/${FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Shape", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudyStampShape.entries.forEach { shape ->
                            FilterChip(
                                selected = selectedShape == shape,
                                onClick = { selectedShape = shape },
                                label = { Text(shape.key) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Borderless", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = borderless, onCheckedChange = { borderless = it })
                    }
                    Text("Filter Preset", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudyStampFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.key) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { galleryLauncher.launch("image/*") }) {
                            Text("Pick Photo")
                        }
                        OutlinedButton(onClick = { cameraLauncher.launch(null) }) {
                            Text("Camera Snap")
                        }
                    }
                }
            }
        }

        items(uiState.stamps, key = { it.id }) { stamp ->
            val thumbBitmap = remember(stamp.id) {
                val f = viewModel.thumbFile(stamp.fileName)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = stamp.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stamp.caption.ifBlank { "Study Stamp" },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${stamp.shape} · ${stamp.filter}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    TextButton(onClick = { viewModel.deleteStamp(stamp.id) }) {
                        Text("Delete")
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachTab(
    uiState: GrowthUiState,
    viewModel: GrowthViewModel,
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
                    Text("Rega AI Coach (732-row Offline AICoach.db)", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Test context-aware coaching across usage & time buckets:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.previewCoach("com.instagram.android", 15, 9) }) {
                            Text("Morning Low")
                        }
                        OutlinedButton(onClick = { viewModel.previewCoach("com.instagram.android", 95, 22) }) {
                            Text("Night High (₹)")
                        }
                    }
                }
            }
        }

        val coach = uiState.coachPreview
        if (coach != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Category: ${coach.category}" + if (coach.isMoneyPrompt) " · Money Prompt" else "",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(coach.message, style = MaterialTheme.typography.bodyLarge)
                        val pkg = coach.action?.resolvedPackage
                        if (pkg != null && coach.action.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.launchPackage(pkg) }) {
                                Text(coach.action.text)
                            }
                        }
                        if (!coach.isMoneyPrompt && !coach.isWelcome) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.rateCoach(coach.message, true) }) {
                                    Text("Thumbs Up")
                                }
                                OutlinedButton(onClick = { viewModel.rateCoach(coach.message, false) }) {
                                    Text("Thumbs Down")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

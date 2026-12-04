package com.focus.app.feature.growth

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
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
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun GrowthHostScreen(
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    showHeaderTabs: Boolean = true,
    viewModel: GrowthViewModel = hiltViewModel(),
    toolsViewModel: ToolsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toolsState by toolsViewModel.uiState.collectAsStateWithLifecycle()
    var subTab by rememberSaveable { mutableIntStateOf(initialTab) }
    val tabs = listOf("Streaks", "Stamps", "Coach", "Inbox", "Exams", "Backup")

    LaunchedEffect(initialTab) {
        subTab = initialTab
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
    ) {
        if (showHeaderTabs) {
            ScrollableTabRow(selectedTabIndex = subTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        text = { Text(title) },
                    )
                }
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
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Hero Streak Card with clean top-right Rega Mascot
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = FocusPalette.Gold,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "${streak.currentStreak}",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "day streak · Best ${streak.longestStreak}d",
                            color = FocusPalette.Gold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    RegaMascotVector(
                        size = 64.dp,
                        mood = RegaMood.HAPPY,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                StatusPillBadge(
                    text = "${streak.freezesLeftThisWeek} of ${FocusDefaults.STREAK_FREEZES_PER_ISO_WEEK} freezes left this week",
                    accentColor = FocusPalette.Cyan,
                    containerColor = FocusPalette.CyanContainer,
                    borderColor = FocusPalette.CyanBorder,
                    leadingIcon = Icons.Rounded.AcUnit,
                )

                if (streak.pendingRepair != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    StatusPillBadge(
                        text = "Repair available · 30m session restores ${streak.pendingRepair.lostStreak}d streak",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        leadingIcon = Icons.Rounded.Bolt,
                    )
                }
            }
        }

        // 2. Daily Study Goal Stepper
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Daily Study Goal",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${uiState.dailyGoalMinutes} min/day · ${uiState.recentGoals.size} days synced",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = "-15m",
                            accentColor = FocusPalette.TextSecondary,
                            containerColor = FocusPalette.ElevatedSurface,
                            borderColor = FocusPalette.BorderHairline,
                            onClick = { viewModel.adjustDailyGoal(-15) },
                        )
                        StatusPillBadge(
                            text = "+15m",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                            onClick = { viewModel.adjustDailyGoal(15) },
                        )
                    }
                }
            }
        }

        // 3. Last 14 Days Calendar Rings
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Last 14 Days",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val today = uiState.todayEpochDay
                    for (offset in -13..0) {
                        val day = today + offset
                        val status = streak.dayStatuses[day] ?: StreakDayStatus.INACTIVE
                        val (ringColor, bgColor) = when (status) {
                            StreakDayStatus.COMPLETED -> FocusPalette.Mint to FocusPalette.MintContainer
                            StreakDayStatus.FROZEN -> FocusPalette.Cyan to FocusPalette.CyanContainer
                            StreakDayStatus.REPAIRED -> FocusPalette.Gold to FocusPalette.GoldContainer
                            StreakDayStatus.OPEN_TODAY -> FocusPalette.Indigo to FocusPalette.IndigoContainer
                            StreakDayStatus.MISSED -> FocusPalette.Coral to FocusPalette.CoralContainer
                            StreakDayStatus.INACTIVE -> FocusPalette.TextMuted to FocusPalette.ElevatedSurface
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(bgColor)
                                .border(1.5.dp, ringColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (offset == 0) "T" else "${14 + offset}",
                                color = ringColor,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        // 4. Dynamic Launcher Icon
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Dynamic Launcher Icon (${StreakIconAlias.entries.size} Aliases)",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Current: ${uiState.activeIconAlias.displayName}",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (uiState.iconStatusMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.iconStatusMessage,
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPillBadge(
                        text = "Auto-Evaluate",
                        accentColor = FocusPalette.SilkAlabasterInk,
                        containerColor = FocusPalette.SilkAlabaster,
                        borderColor = FocusPalette.SilkAlabaster,
                        onClick = { viewModel.evaluateDynamicIcon(0) },
                    )
                    StatusPillBadge(
                        text = "Reset Default",
                        accentColor = FocusPalette.TextSecondary,
                        containerColor = FocusPalette.ElevatedSurface,
                        borderColor = FocusPalette.BorderHairline,
                        onClick = { viewModel.applyIconNow(StreakIconAlias.DEFAULT) },
                    )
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

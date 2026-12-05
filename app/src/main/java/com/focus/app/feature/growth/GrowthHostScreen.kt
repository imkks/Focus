package com.focus.app.feature.growth

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.focus.app.ui.components.FocusTextField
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
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tabs.forEachIndexed { idx, title ->
                    val selected = subTab == idx
                    StatusPillBadge(
                        text = title,
                        accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                        containerColor = if (selected) FocusPalette.SilkAlabaster else FocusPalette.CardSurface,
                        borderColor = if (selected) FocusPalette.SilkAlabaster else FocusPalette.BorderHairline,
                        onClick = { subTab = idx },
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
                ambientGlowColor = FocusPalette.Indigo,
                ambientGlowAlignment = Alignment.TopStart,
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

        // 3. Monthly Streak Calendar Grid with Day Detail Modal
        item {
            var monthOffset by remember { mutableIntStateOf(0) }
            var selectedEpochDay by remember { mutableStateOf<Long?>(null) }

            val monthCal = remember(monthOffset) {
                java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    add(java.util.Calendar.MONTH, monthOffset)
                }
            }
            val monthTitle = remember(monthCal) {
                java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US).format(monthCal.time)
            }
            val daysInMonth = monthCal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            val firstDowMon1 = ((monthCal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7) // 0=Mon..6=Sun
            val firstDayEpoch = remember(monthCal) {
                val utc = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(
                        monthCal.get(java.util.Calendar.YEAR),
                        monthCal.get(java.util.Calendar.MONTH),
                        1,
                    )
                }
                utc.timeInMillis / FocusDefaults.MILLIS_IN_DAY
            }

            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = monthTitle,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = "< Prev",
                            accentColor = FocusPalette.TextSecondary,
                            containerColor = FocusPalette.ElevatedSurface,
                            borderColor = FocusPalette.BorderHairline,
                            onClick = { monthOffset -= 1 },
                        )
                        StatusPillBadge(
                            text = "Next >",
                            accentColor = FocusPalette.TextSecondary,
                            containerColor = FocusPalette.ElevatedSurface,
                            borderColor = FocusPalette.BorderHairline,
                            onClick = { if (monthOffset < 0) monthOffset += 1 },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(d, color = FocusPalette.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val totalCells = firstDowMon1 + daysInMonth
                val weeks = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (w in 0 until weeks) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            for (dow in 0 until 7) {
                                val cellIndex = w * 7 + dow
                                val dayNum = cellIndex - firstDowMon1 + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).height(34.dp))
                                } else {
                                    val epoch = firstDayEpoch + (dayNum - 1)
                                    val status = streak.dayStatuses[epoch] ?: StreakDayStatus.INACTIVE
                                    val isFuture = epoch > uiState.todayEpochDay
                                    val hasStamp = uiState.stamps.any { it.epochDay == epoch }
                                    val (ringColor, bgColor) = when {
                                        isFuture -> FocusPalette.TextMuted.copy(alpha = 0.4f) to FocusPalette.Canvas
                                        status == StreakDayStatus.COMPLETED -> FocusPalette.Mint to FocusPalette.MintContainer
                                        status == StreakDayStatus.FROZEN -> FocusPalette.Cyan to FocusPalette.CyanContainer
                                        status == StreakDayStatus.REPAIRED -> FocusPalette.Gold to FocusPalette.GoldContainer
                                        status == StreakDayStatus.OPEN_TODAY -> FocusPalette.Indigo to FocusPalette.IndigoContainer
                                        status == StreakDayStatus.MISSED -> FocusPalette.Coral to FocusPalette.CoralContainer
                                        else -> FocusPalette.TextMuted to FocusPalette.ElevatedSurface
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .padding(horizontal = 2.dp)
                                            .clip(CircleShape)
                                            .background(bgColor)
                                            .border(
                                                width = if (epoch == uiState.todayEpochDay) 2.dp else 1.dp,
                                                color = ringColor,
                                                shape = CircleShape,
                                            )
                                            .clickable(enabled = !isFuture) {
                                                selectedEpochDay = epoch
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (hasStamp) "$dayNum•" else "$dayNum",
                                            color = ringColor,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedEpochDay?.let { targetEpoch ->
                val dayStatus = streak.dayStatuses[targetEpoch] ?: StreakDayStatus.INACTIVE
                val dayGoalMins = uiState.recentGoals.firstOrNull { it.epochDay == targetEpoch }?.goalMinutes
                    ?: uiState.dailyGoalMinutes
                val dayStamps = uiState.stamps.filter { it.epochDay == targetEpoch }
                val dateLabel = java.text.SimpleDateFormat("EEE, MMM d, yyyy", java.util.Locale.US)
                    .format(java.util.Date(targetEpoch * FocusDefaults.MILLIS_IN_DAY))
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { selectedEpochDay = null },
                    containerColor = FocusPalette.CardSurface,
                    titleContentColor = FocusPalette.TextPrimary,
                    textContentColor = FocusPalette.TextSecondary,
                    title = { Text(dateLabel) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Streak status: ${dayStatus.name}")
                            Text("Daily Study Goal: ${dayGoalMins}m")
                            Text("Study Stamps captured: ${dayStamps.size}")
                            dayStamps.take(3).forEach { s ->
                                Text("• ${s.caption.ifBlank { "Untitled Stamp" }} (${s.filter})", color = FocusPalette.Cyan)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { selectedEpochDay = null }) {
                            Text("Close", color = FocusPalette.Mint)
                        }
                    },
                )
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
    var selectedStamp by remember { mutableStateOf<com.focus.app.core.database.entity.StudyStampEntity?>(null) }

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
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Study Stamp Book · ${uiState.stamps.size} snaps",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FocusTextField(
                    value = caption,
                    onValueChange = { if (it.length <= FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH) caption = it },
                    label = "Caption (${caption.length}/${FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH})",
                    placeholder = "Add a study milestone caption...",
                    accentColor = FocusPalette.Cyan,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Shape", color = FocusPalette.TextSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StudyStampShape.entries.forEach { shape ->
                        val selected = selectedShape == shape
                        StatusPillBadge(
                            text = shape.key,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Cyan else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Cyan else FocusPalette.BorderHairline,
                            onClick = { selectedShape = shape },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Borderless", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    NocturnalSwitch(checked = borderless, onCheckedChange = { borderless = it }, accentColor = FocusPalette.Cyan)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Filter Preset", color = FocusPalette.TextSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StudyStampFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        StatusPillBadge(
                            text = filter.key,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Gold else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Gold else FocusPalette.BorderHairline,
                            onClick = { selectedFilter = filter },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusPillBadge(
                        text = "Pick Photo",
                        accentColor = FocusPalette.SilkAlabasterInk,
                        containerColor = FocusPalette.SilkAlabaster,
                        borderColor = FocusPalette.SilkAlabaster,
                        onClick = { galleryLauncher.launch("image/*") },
                    )
                    StatusPillBadge(
                        text = "Camera Snap",
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        onClick = { cameraLauncher.launch(null) },
                    )
                }
            }
        }

        items(uiState.stamps, key = { it.id }) { stamp ->
            val (parsedShape, parsedBorderless) = StudyStampShape.parse(stamp.shape)
            val stampClip = when (parsedShape) {
                StudyStampShape.CIRCLE -> CircleShape
                StudyStampShape.SQUARE -> androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                StudyStampShape.TICKET -> androidx.compose.foundation.shape.CutCornerShape(10.dp)
                StudyStampShape.SCALLOPED -> androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            }
            val thumbBitmap = remember(stamp.id, stamp.updatedAt) {
                val f = viewModel.thumbFile(stamp.fileName)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
            BentoCard(
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.clickable { selectedStamp = stamp },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = stamp.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(stampClip)
                                .then(
                                    if (!parsedBorderless) Modifier.border(1.5.dp, FocusPalette.GoldBorder, stampClip)
                                    else Modifier,
                                ),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPillBadge(
                            text = "REGAIN · CERTIFIED",
                            accentColor = FocusPalette.Gold,
                            containerColor = FocusPalette.GoldContainer,
                            borderColor = FocusPalette.GoldBorder,
                        )
                        Text(
                            text = stamp.caption.ifBlank { "Study Stamp" },
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${stamp.shape} · ${stamp.filter}",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    StatusPillBadge(
                        text = "View",
                        accentColor = FocusPalette.Cyan,
                        containerColor = FocusPalette.CyanContainer,
                        borderColor = FocusPalette.CyanBorder,
                        onClick = { selectedStamp = stamp },
                    )
                }
            }
        }
    }

    selectedStamp?.let { activeStamp ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var editCaption by remember(activeStamp.id) { mutableStateOf(activeStamp.caption) }
        val (initShape, initBorderless) = StudyStampShape.parse(activeStamp.shape)
        var editShape by remember(activeStamp.id) { mutableStateOf(initShape) }
        var editBorderless by remember(activeStamp.id) { mutableStateOf(initBorderless) }
        val fullBitmap = remember(activeStamp.id) {
            val f = viewModel.fullFile(activeStamp.fileName)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { selectedStamp = null },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Study Stamp · ${activeStamp.filter}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (fullBitmap != null) {
                        Image(
                            bitmap = fullBitmap,
                            contentDescription = editCaption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
                        )
                    }
                    FocusTextField(
                        value = editCaption,
                        onValueChange = { if (it.length <= FocusDefaults.STUDY_STAMP_MAX_CAPTION_LENGTH) editCaption = it },
                        label = "Caption",
                        placeholder = "Add a reflection...",
                        accentColor = FocusPalette.Cyan,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudyStampShape.entries.forEach { shape ->
                            val isSel = editShape == shape
                            StatusPillBadge(
                                text = shape.key,
                                accentColor = if (isSel) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                containerColor = if (isSel) FocusPalette.Cyan else FocusPalette.ElevatedSurface,
                                borderColor = if (isSel) FocusPalette.Cyan else FocusPalette.BorderHairline,
                                onClick = { editShape = shape },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = "Share Stamp",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                            onClick = {
                                val fullFile = viewModel.fullFile(activeStamp.fileName)
                                if (fullFile.exists()) {
                                    val shareUri = androidx.core.content.FileProvider.getUriForFile(
                                        ctx,
                                        "${ctx.packageName}.fileprovider",
                                        fullFile,
                                    )
                                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "image/webp"
                                        putExtra(android.content.Intent.EXTRA_STREAM, shareUri)
                                        putExtra(android.content.Intent.EXTRA_TEXT, editCaption.ifBlank { "My Focus Study Stamp" })
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    ctx.startActivity(android.content.Intent.createChooser(shareIntent, "Share Study Stamp"))
                                }
                            },
                        )
                        StatusPillBadge(
                            text = "Delete",
                            accentColor = FocusPalette.Coral,
                            containerColor = FocusPalette.CoralContainer,
                            borderColor = FocusPalette.CoralBorder,
                            onClick = {
                                viewModel.deleteStamp(activeStamp.id)
                                selectedStamp = null
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateStamp(
                            id = activeStamp.id,
                            caption = editCaption,
                            filter = StudyStampFilter.fromKey(activeStamp.filter),
                            shape = editShape,
                            borderless = editBorderless,
                        )
                        selectedStamp = null
                    },
                ) {
                    Text("Save", color = FocusPalette.SilkAlabaster)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedStamp = null }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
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
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RegaMascotVector(size = 56.dp, mood = RegaMood.HAPPY, showHalo = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rega AI Coach",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "732-row offline AICoach.db · Context-aware prompts",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPillBadge(
                        text = "Morning Low",
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        onClick = { viewModel.previewCoach("com.instagram.android", 15, 9) },
                    )
                    StatusPillBadge(
                        text = "Night High (₹)",
                        accentColor = FocusPalette.Gold,
                        containerColor = FocusPalette.GoldContainer,
                        borderColor = FocusPalette.GoldBorder,
                        onClick = { viewModel.previewCoach("com.instagram.android", 95, 22) },
                    )
                }
            }
        }

        val coach = uiState.coachPreview
        if (coach != null) {
            item {
                BentoCard(
                    containerColor = FocusPalette.ElevatedSurface,
                    borderColor = FocusPalette.BorderHairline,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    StatusPillBadge(
                        text = coach.category + if (coach.isMoneyPrompt) " · Money Prompt" else "",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = coach.message,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    val pkg = coach.action?.resolvedPackage
                    if (pkg != null && coach.action.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        SilkAlabasterButton(
                            text = coach.action.text,
                            onClick = { viewModel.launchPackage(pkg) },
                        )
                    }
                    if (!coach.isMoneyPrompt && !coach.isWelcome) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPillBadge(
                                text = "Helpful",
                                accentColor = FocusPalette.Mint,
                                containerColor = FocusPalette.MintContainer,
                                borderColor = FocusPalette.MintBorder,
                                onClick = { viewModel.rateCoach(coach.message, true) },
                            )
                            StatusPillBadge(
                                text = "Not Helpful",
                                accentColor = FocusPalette.Coral,
                                containerColor = FocusPalette.CoralContainer,
                                borderColor = FocusPalette.CoralBorder,
                                onClick = { viewModel.rateCoach(coach.message, false) },
                            )
                        }
                    }
                }
            }
        }
    }
}

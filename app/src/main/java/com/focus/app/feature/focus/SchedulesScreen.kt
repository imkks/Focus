package com.focus.app.feature.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focus.app.core.focus.ScheduleConfigStatus
import com.focus.app.core.focus.ScheduleType
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun SchedulesScreen(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    onOpenQuickFocus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<com.focus.app.core.database.entity.FocusScheduleConfigEntity?>(null) }
    var deletingSchedule by remember { mutableStateOf<com.focus.app.core.database.entity.FocusScheduleConfigEntity?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Quick-start "Need focus right now?" BentoCard
            item {
                BentoCard(
                    contentPadding = PaddingValues(18.dp),
                    ambientGlowColor = FocusPalette.Indigo,
                    ambientGlowAlignment = Alignment.TopStart,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Need focus right now?",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPillBadge(
                                    text = "Tag",
                                    accentColor = FocusPalette.Mint,
                                    containerColor = FocusPalette.ElevatedSurface,
                                    borderColor = FocusPalette.BorderHairline,
                                    leadingIcon = Icons.Rounded.Tag,
                                    onClick = onOpenQuickFocus,
                                )
                                StatusPillBadge(
                                    text = "Music",
                                    accentColor = FocusPalette.Indigo,
                                    containerColor = FocusPalette.ElevatedSurface,
                                    borderColor = FocusPalette.BorderHairline,
                                    leadingIcon = Icons.Rounded.MusicNote,
                                    onClick = onOpenQuickFocus,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = FocusPalette.SilkAlabaster,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { viewModel.startSession() },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = FocusPalette.SilkAlabasterInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${uiState.config.timerDurationMs / 60_000L}m Focus",
                                    color = FocusPalette.SilkAlabasterInk,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Schedule List
            if (uiState.schedules.isEmpty()) {
                item {
                    BentoCard(contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = "No Focus Schedules Yet",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Create repeating or one-time deep work windows with automatic app blocking and schedule streaks.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                items(uiState.schedules, key = { it.id }) { schedule ->
                    val enabled = ScheduleConfigStatus.fromString(schedule.configStatus) == ScheduleConfigStatus.ACTIVE
                    val endMinutes = (schedule.startMinutesOfDay + schedule.durationMinutes) % 1440
                    val activeDays = schedule.daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

                    BentoCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (schedule.streakCount > 0) {
                                    StatusPillBadge(
                                        text = "${schedule.streakCount}d rhythm",
                                        accentColor = FocusPalette.Gold,
                                        containerColor = FocusPalette.GoldContainer,
                                        borderColor = FocusPalette.GoldBorder,
                                        leadingIcon = Icons.Rounded.LocalFireDepartment,
                                    )
                                }
                                if (schedule.isStrictMode) {
                                    StatusPillBadge(
                                        text = "Strict",
                                        accentColor = FocusPalette.Indigo,
                                        containerColor = FocusPalette.IndigoContainer,
                                        borderColor = FocusPalette.IndigoBorder,
                                    )
                                }
                            }

                            NocturnalSwitch(
                                checked = enabled,
                                onCheckedChange = { viewModel.toggleScheduleEnabled(schedule.id, it) },
                                accentColor = FocusPalette.Indigo,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = schedule.name,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // From -> To Dotted Time Connector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = viewModel.formatStartTime(schedule.startMinutesOfDay),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.dp),
                                ) {
                                    drawLine(
                                        color = FocusPalette.BorderSpecular,
                                        start = Offset(0f, size.height / 2f),
                                        end = Offset(size.width, size.height / 2f),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = FocusPalette.Indigo,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .size(16.dp),
                                )
                            }
                            Text(
                                text = viewModel.formatStartTime(endMinutes),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Refined V2 Weekday Pills (subtle Dusk Periwinkle borders, zero neon circles)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val labels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
                            labels.forEach { (dayNum, letter) ->
                                val active = activeDays.contains(dayNum)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) FocusPalette.IndigoContainer else FocusPalette.ElevatedSurface)
                                        .border(
                                            1.dp,
                                            if (active) FocusPalette.Indigo.copy(alpha = 0.65f) else FocusPalette.BorderSubtle,
                                            RoundedCornerShape(10.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = letter,
                                        color = if (active) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${schedule.emoji} ${schedule.durationMinutes}m · ${schedule.scheduleType}",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit schedule",
                                    tint = FocusPalette.TextSecondary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { editingSchedule = schedule },
                                )
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete schedule",
                                    tint = FocusPalette.TextMuted,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { deletingSchedule = schedule },
                                )
                                StatusPillBadge(
                                    text = "Start now",
                                    accentColor = FocusPalette.Mint,
                                    containerColor = FocusPalette.MintContainer,
                                    borderColor = FocusPalette.MintBorder,
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    onClick = { viewModel.startSession(schedule.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Floating Silk Alabaster "+ Create Schedule" Pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = FocusPalette.SilkAlabaster,
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { showCreateDialog = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = FocusPalette.SilkAlabasterInk,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "New Rhythm",
                    color = FocusPalette.SilkAlabasterInk,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    if (showCreateDialog || editingSchedule != null) {
        CreateOrEditScheduleDialog(
            initial = editingSchedule,
            onDismiss = {
                showCreateDialog = false
                editingSchedule = null
            },
            onSave = { name, type, startMins, durationMins, daysCsv, strict, blockLauncher, colorHex, emoji, breakMins, breaksAllowed, alarmEnabled ->
                viewModel.createSchedule(
                    name = name,
                    scheduleType = type,
                    startMinutesOfDay = startMins,
                    durationMinutes = durationMins,
                    daysCsv = daysCsv,
                    isStrictMode = strict,
                    isLauncherBlocked = blockLauncher,
                    scheduleId = editingSchedule?.id ?: 0L,
                    colorHex = colorHex,
                    emoji = emoji,
                    breakDurationMs = breakMins * 60_000L,
                    breaksAllowed = breaksAllowed,
                    alarmEnabled = alarmEnabled,
                )
                showCreateDialog = false
                editingSchedule = null
            },
        )
    }

    deletingSchedule?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSchedule = null },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Remove ${target.emoji} ${target.name}?") },
            text = {
                Text("Skip just today's occurrence (keeps your streak intact), or permanently delete this schedule.")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            viewModel.skipScheduleToday(target.id)
                            deletingSchedule = null
                        },
                    ) {
                        Text("Skip Today", color = FocusPalette.Cyan)
                    }
                    TextButton(
                        onClick = {
                            viewModel.deleteSchedule(target.id)
                            deletingSchedule = null
                        },
                    ) {
                        Text("Delete All", color = FocusPalette.Coral)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSchedule = null }) {
                    Text("Cancel", color = FocusPalette.TextSecondary)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateOrEditScheduleDialog(
    initial: com.focus.app.core.database.entity.FocusScheduleConfigEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, ScheduleType, Int, Int, String, Boolean, Boolean, String, String, Int, Int, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "Morning Deep Work") }
    var scheduleType by remember { mutableStateOf(initial?.let { ScheduleType.valueOf(it.scheduleType) } ?: ScheduleType.REPEAT) }
    var startHour by remember { mutableIntStateOf((initial?.startMinutesOfDay ?: 540) / 60) }
    var startMin by remember { mutableIntStateOf((initial?.startMinutesOfDay ?: 540) % 60) }
    var durationMins by remember { mutableIntStateOf(initial?.durationMinutes ?: 60) }
    var selectedDays by remember {
        mutableStateOf(
            (initial?.daysCsv ?: "1,2,3,4,5")
                .split(',')
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()
                .ifEmpty { setOf(1, 2, 3, 4, 5) },
        )
    }
    var strictMode by remember { mutableStateOf(initial?.isStrictMode ?: true) }
    var blockLauncher by remember { mutableStateOf(initial?.isLauncherBlocked ?: true) }
    var selectedColor by remember { mutableStateOf(initial?.colorHex ?: "#818CF8") }
    var selectedEmoji by remember { mutableStateOf(initial?.emoji ?: "\uD83D\uDCDA") }
    var breakMins by remember { mutableIntStateOf(((initial?.breakDurationMs ?: 300_000L) / 60_000L).toInt().coerceIn(1, 30)) }
    var breaksAllowed by remember { mutableIntStateOf(initial?.breaksAllowed ?: 1) }
    var alarmEnabled by remember { mutableStateOf(initial?.alarmEnabled ?: true) }

    val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")
    val emojiOptions = listOf("\uD83D\uDCDA", "\uD83D\uDCBB", "\u270D\uFE0F", "\uD83E\uDDE0", "\uD83C\uDFAF", "\uD83D\uDD2C")
    val colorOptions = listOf("#818CF8", "#34D399", "#22D3EE", "#FBBF24", "#FB7185")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FocusPalette.CardSurface,
        titleContentColor = FocusPalette.TextPrimary,
        textContentColor = FocusPalette.TextSecondary,
        title = { Text(if (initial == null) "Create Focus Schedule" else "Edit Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FocusPalette.Indigo,
                        unfocusedBorderColor = FocusPalette.BorderHairline,
                        focusedTextColor = FocusPalette.TextPrimary,
                        unfocusedTextColor = FocusPalette.TextPrimary,
                    ),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    emojiOptions.forEach { emoji ->
                        val active = emoji == selectedEmoji
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) FocusPalette.IndigoContainer else FocusPalette.ElevatedSurface,
                            border = BorderStroke(1.dp, if (active) FocusPalette.Indigo else FocusPalette.BorderHairline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedEmoji = emoji },
                        ) {
                            Text(emoji, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                    colorOptions.forEach { hex ->
                        val active = hex == selectedColor
                        val tint = runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)) }
                            .getOrDefault(FocusPalette.Indigo)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(tint)
                                .then(
                                    if (active) Modifier.border(2.dp, FocusPalette.TextPrimary, androidx.compose.foundation.shape.CircleShape)
                                    else Modifier,
                                )
                                .clickable { selectedColor = hex },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScheduleType.entries.forEach { t ->
                        val selected = scheduleType == t
                        StatusPillBadge(
                            text = t.name,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Indigo else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Indigo else FocusPalette.BorderHairline,
                            onClick = { scheduleType = t },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = "%02d".format(startHour),
                        onValueChange = { startHour = (it.toIntOrNull() ?: 0).coerceIn(0, 23) },
                        label = { Text("Hour") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = "%02d".format(startMin),
                        onValueChange = { startMin = (it.toIntOrNull() ?: 0).coerceIn(0, 59) },
                        label = { Text("Min") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = durationMins.toString(),
                        onValueChange = { durationMins = (it.toIntOrNull() ?: 60).coerceIn(5, 720) },
                        label = { Text("Dur(m)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                if (scheduleType == ScheduleType.REPEAT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        dayLabels.forEach { (dayNum, label) ->
                            val isSelected = selectedDays.contains(dayNum)
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = if (isSelected) FocusPalette.Indigo else FocusPalette.ElevatedSurface,
                                border = BorderStroke(1.dp, if (isSelected) FocusPalette.Indigo else FocusPalette.BorderHairline),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .clickable {
                                        val next = if (isSelected && selectedDays.size > 1) selectedDays - dayNum else selectedDays + dayNum
                                        selectedDays = next
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Breaks ($breaksAllowed × ${breakMins}m)", color = FocusPalette.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { breaksAllowed = (breaksAllowed - 1).coerceAtLeast(0) }) { Text("-Cnt") }
                        TextButton(onClick = { breaksAllowed = (breaksAllowed + 1).coerceAtMost(10) }) { Text("+Cnt") }
                        TextButton(onClick = { breakMins = (breakMins + 5).let { if (it > 20) 5 else it } }) { Text("${breakMins}m") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Strict Mode", color = FocusPalette.TextPrimary)
                    NocturnalSwitch(checked = strictMode, onCheckedChange = { strictMode = it }, accentColor = FocusPalette.Indigo)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Block Launcher", color = FocusPalette.TextPrimary)
                    NocturnalSwitch(checked = blockLauncher, onCheckedChange = { blockLauncher = it }, accentColor = FocusPalette.Indigo)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pre-start Alarm", color = FocusPalette.TextPrimary)
                    NocturnalSwitch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it }, accentColor = FocusPalette.Mint)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        scheduleType,
                        startHour * 60 + startMin,
                        durationMins,
                        selectedDays.sorted().joinToString(","),
                        strictMode,
                        blockLauncher,
                        selectedColor,
                        selectedEmoji,
                        breakMins,
                        breaksAllowed,
                        alarmEnabled,
                    )
                },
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

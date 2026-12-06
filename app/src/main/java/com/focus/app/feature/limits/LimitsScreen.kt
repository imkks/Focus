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
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.unit.sp
import com.focus.app.ui.components.DesaturatedAppIconTile
import com.focus.app.ui.components.NocturnalSwitch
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

data class ShortFormSummaryItem(
    val id: String,
    val label: String,
    val enabled: Boolean,
    val difficulty: AppLimitDifficulty,
)

@Composable
fun LimitsScreen(
    blockedWebsiteCount: Int = 0,
    adultFilterEnabled: Boolean = false,
    allowedStudyCount: Int = 0,
    shortFormFeatures: List<ShortFormSummaryItem> = emptyList(),
    onToggleShortForm: (String, String, Boolean, AppLimitDifficulty) -> Unit = { _, _, _, _ -> },
    onOpenWebBlocker: () -> Unit = {},
    onOpenStudyMode: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: LimitsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf<AppLimitWithUsage?>(null) }
    var pausingLimit by remember { mutableStateOf<AppLimitWithUsage?>(null) }
    var strictNotice by remember { mutableStateOf<String?>(null) }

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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Section Header + Add Limit (Exact Stitch 05: 14sp SemiBold + 12sp Mint "+ Add limit")
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "App Limits",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showAddDialog = true }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    )
                }
            }
        }

        if (state.limits.isEmpty()) {
            item {
                BentoCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = "No app limits configured",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap + Add limit to set daily quotas with 4-second breathing pauses and strict guardrails.",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            items(state.limits, key = { it.limit.appId }) { item ->
                val now = System.currentTimeMillis()
                val isStrictActive = item.limit.isStrictModeEnabled &&
                    (item.limit.strictModeExpiryTime == null || item.limit.strictModeExpiryTime > now)
                AppLimitRow(
                    item = item,
                    isStrictActive = isStrictActive,
                    onEdit = { editingLimit = item },
                    onTogglePause = {
                        if (isStrictActive) {
                            strictNotice = "Strict Mode is active for ${item.appName}. It cannot be paused until Strict Mode expires."
                        } else {
                            val paused = (item.limit.pauseExpiryTime ?: 0L) > now
                            if (paused) {
                                viewModel.togglePause(item.limit.appId, currentlyPaused = true)
                            } else {
                                pausingLimit = item
                            }
                        }
                    },
                )
            }
        }

        // 2. Unified V2 Short-Form Loops Card (Exact Stitch 05: full-bleed hairline dividers + 40x24 toggles)
        if (shortFormFeatures.isNotEmpty()) {
            item {
                val activeShortCount = shortFormFeatures.count { it.enabled }
                BentoCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Short-Form Loops",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(FocusPalette.GoldContainer)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (activeShortCount > 0) "$activeShortCount active" else "Off",
                                color = FocusPalette.Gold,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                    shortFormFeatures.forEach { feat ->
                        HorizontalDivider(
                            color = FocusPalette.BorderSubtle,
                            thickness = 1.dp,
                        )
                        val modeLabel = when {
                            !feat.enabled -> "Off"
                            feat.difficulty == AppLimitDifficulty.NORMAL -> "Block 1st"
                            else -> "Allow 1st"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${feat.label} · $modeLabel",
                                color = if (feat.enabled) FocusPalette.TextPrimary else FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                            )
                            NocturnalSwitch(
                                checked = feat.enabled,
                                onCheckedChange = { checked ->
                                    onToggleShortForm(feat.id, feat.label, checked, feat.difficulty)
                                },
                                accentColor = if (feat.difficulty == AppLimitDifficulty.NORMAL) FocusPalette.Mint else FocusPalette.Gold,
                            )
                        }
                    }
                }
            }
        }

        // 3. Exact Stitch 05 Bottom 2-Up Bento Row (Website Blocker + YouTube Study Mode)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BentoCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenWebBlocker,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(FocusPalette.IndigoFixed.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            tint = FocusPalette.IndigoFixed,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Website Blocker",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$blockedWebsiteCount sites · Adult filter ${if (adultFilterEnabled) "ON" else "OFF"}",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    )
                }

                BentoCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenStudyMode,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(FocusPalette.Mint.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = FocusPalette.Mint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "YouTube Study Mode",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$allowedStudyCount channels allowed",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    )
                }
            }
        }
    }

    if (showAddDialog || editingLimit != null) {
        AddOrEditLimitDialog(
            apps = state.installedApps,
            initialLimit = editingLimit,
            suggestedMins = state.suggestedLimitMins,
            onAppPicked = viewModel::loadSuggestedLimit,
            onDismiss = {
                showAddDialog = false
                editingLimit = null
            },
            onDelete = { target ->
                val now = System.currentTimeMillis()
                val isStrictLocked = target.limit.isStrictModeEnabled &&
                    (target.limit.strictModeExpiryTime == null || target.limit.strictModeExpiryTime > now)
                if (isStrictLocked) {
                    editingLimit = null
                    strictNotice = "Strict Mode is active for ${target.appName}. You cannot delete this limit while Strict Mode is locked."
                } else {
                    viewModel.deleteLimit(target.limit.appId)
                    editingLimit = null
                }
            },
            onSave = { appId, mins, diff, strict, strictDays ->
                viewModel.saveLimit(appId, mins, diff, strict, strictDays)
                showAddDialog = false
                editingLimit = null
            },
        )
    }

    pausingLimit?.let { target ->
        PauseLimitDurationDialog(
            appName = target.appName,
            onDismiss = { pausingLimit = null },
            onSelectDuration = { durationMs ->
                viewModel.togglePause(target.limit.appId, currentlyPaused = false, pauseDurationMs = durationMs)
                pausingLimit = null
            },
        )
    }

    strictNotice?.let { msg ->
        AlertDialog(
            onDismissRequest = { strictNotice = null },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Locked in Strict Mode") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { strictNotice = null }) {
                    Text("Got it", color = FocusPalette.Mint)
                }
            },
        )
    }
}

@Composable
private fun AppLimitRow(
    item: AppLimitWithUsage,
    isStrictActive: Boolean,
    onEdit: () -> Unit,
    onTogglePause: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val pauseExpiry = item.limit.pauseExpiryTime ?: 0L
    val paused = pauseExpiry > now
    val limitMs = (item.limit.appLimitMins.coerceAtLeast(1) * 60_000f)
    val ratio = (item.todayUsageMs / limitMs).coerceIn(0f, 1f)
    val pct = (ratio * 100f).toInt()
    val isWarning = pct >= 75 || isStrictActive

    BentoCard(
        contentPadding = PaddingValues(16.dp),
        cornerRadius = 22.dp,
        onClick = onEdit,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DesaturatedAppIconTile(
                    packageName = item.limit.appId,
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = item.appName,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val pillBg = if (isStrictActive) FocusPalette.CoralContainer else FocusPalette.MintContainer
                        val pillFg = if (isStrictActive) FocusPalette.Coral else FocusPalette.Mint
                        val pillText = if (isStrictActive) {
                            "Strict · 4s breath · ${item.euLeftToday} left"
                        } else {
                            "Mindful · 4s breath"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillBg)
                                .padding(horizontal = 8.dp, vertical = 2.5.dp),
                        ) {
                            Text(
                                text = pillText,
                                color = pillFg,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        }
                        if (paused) {
                            val minsLeft = ((pauseExpiry - now) / 60_000L).coerceAtLeast(1L)
                            val pauseLabel = when {
                                minsLeft >= 1440L -> "Paused ${(minsLeft / 1440L)}d"
                                minsLeft >= 60L -> "Paused ${(minsLeft / 60L)}h"
                                else -> "Paused ${minsLeft}m"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(FocusPalette.GoldContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp),
                            ) {
                                Text(
                                    text = pauseLabel,
                                    color = FocusPalette.Gold,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = CircleShape,
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderSubtle),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePause),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (paused) "Resume" else "Pause limit",
                            tint = FocusPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderSubtle),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onEdit),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit limit",
                            tint = FocusPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val limitFormatted = if (item.limit.appLimitMins >= 60 && item.limit.appLimitMins % 60 == 0) {
                "${item.limit.appLimitMins / 60}h"
            } else {
                formatDurationMillis(item.limit.appLimitMins * 60_000L)
            }
            Text(
                text = "${formatDurationMillis(item.todayUsageMs)} / $limitFormatted daily",
                color = FocusPalette.TextSecondary,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = "$pct%",
                color = if (isWarning) FocusPalette.Coral else FocusPalette.Mint,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(FocusPalette.ElevatedSurface),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceAtLeast(0.03f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isWarning) FocusPalette.Coral else FocusPalette.Mint),
            )
        }
    }
}

@Composable
private fun PauseLimitDurationDialog(
    appName: String,
    onDismiss: () -> Unit,
    onSelectDuration: (Long) -> Unit,
) {
    val options = listOf(
        "30 minutes" to 30 * 60_000L,
        "Rest of today" to 0L,
        "Until tomorrow (24h)" to 86_400_000L,
        "3 days" to 3 * 86_400_000L,
        "7 days" to 7 * 86_400_000L,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FocusPalette.CardSurface,
        titleContentColor = FocusPalette.TextPrimary,
        textContentColor = FocusPalette.TextSecondary,
        title = { Text("Pause limit for $appName?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Note: Pausing resets your limit streak to 0. Choose how long to pause:",
                    style = MaterialTheme.typography.bodySmall,
                )
                options.forEach { (label, durationMs) ->
                    StatusPillBadge(
                        text = label,
                        accentColor = FocusPalette.Gold,
                        containerColor = FocusPalette.GoldContainer,
                        borderColor = FocusPalette.GoldBorder,
                        onClick = { onSelectDuration(durationMs) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = FocusPalette.TextSecondary)
            }
        },
    )
}

@Composable
private fun AddOrEditLimitDialog(
    apps: List<InstalledAppMetaEntity>,
    initialLimit: AppLimitWithUsage?,
    suggestedMins: Int,
    onAppPicked: (String) -> Unit,
    onDismiss: () -> Unit,
    onDelete: ((AppLimitWithUsage) -> Unit)? = null,
    onSave: (String, Int, AppLimitDifficulty, Boolean, Int?) -> Unit,
) {
    val isEditing = initialLimit != null
    val now = System.currentTimeMillis()
    val isStrictLocked = initialLimit != null &&
        initialLimit.limit.isStrictModeEnabled &&
        (initialLimit.limit.strictModeExpiryTime == null || initialLimit.limit.strictModeExpiryTime > now)

    var selectedAppId by remember(initialLimit, apps) {
        mutableStateOf(initialLimit?.limit?.appId ?: apps.firstOrNull()?.appId)
    }
    var search by remember { mutableStateOf("") }
    var limitText by remember(initialLimit, suggestedMins) {
        mutableStateOf((initialLimit?.limit?.appLimitMins ?: suggestedMins).toString())
    }
    var difficulty by remember(initialLimit) {
        mutableStateOf(
            initialLimit?.limit?.let { AppLimitDifficulty.fromRaw(it.difficulty) }
                ?: AppLimitDifficulty.NORMAL,
        )
    }
    var strictMode by remember(initialLimit) {
        mutableStateOf(initialLimit?.limit?.isStrictModeEnabled ?: false)
    }
    var strictDurationDays by remember { mutableStateOf<Int?>(null) }

    val filteredApps = remember(apps, search) {
        val q = search.trim()
        if (q.isEmpty()) apps
        else apps.filter { it.appName.contains(q, true) || it.appId.contains(q, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FocusPalette.CardSurface,
        titleContentColor = FocusPalette.TextPrimary,
        textContentColor = FocusPalette.TextSecondary,
        title = {
            Text(
                if (isEditing) "Edit ${initialLimit?.appName} Limit" else "Add App Limit",
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isEditing) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Search installed apps (${apps.size})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(modifier = Modifier.height(140.dp)) {
                        items(filteredApps, key = { it.appId }) { app ->
                            val isSelected = selectedAppId == app.appId
                            Text(
                                text = (if (isSelected) "✓ " else "") + app.appName,
                                color = if (isSelected) FocusPalette.Mint else FocusPalette.TextPrimary,
                                style = if (isSelected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedAppId = app.appId
                                        onAppPicked(app.appId)
                                    }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter(Char::isDigit) },
                    label = {
                        Text(
                            if (isStrictLocked) {
                                "Daily limit (mins, max ${initialLimit?.limit?.appLimitMins}m in Strict)"
                            } else {
                                "Daily limit (mins, suggested $suggestedMins)"
                            },
                        )
                    },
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
                            onClick = { if (!isStrictLocked) difficulty = d },
                        )
                    }
                }
                Text(
                    text = if (difficulty == AppLimitDifficulty.NORMAL) {
                        "NORMAL: Mindful prompt before opening + limit lock"
                    } else {
                        "EASY: Only alerts once daily limit is reached"
                    },
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(enabled = !isStrictLocked) { strictMode = !strictMode },
                ) {
                    Checkbox(
                        checked = strictMode,
                        enabled = !isStrictLocked,
                        onCheckedChange = { if (!isStrictLocked) strictMode = it },
                    )
                    Text(
                        text = if (isStrictLocked) "Strict Mode (Locked)" else "Strict Mode",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (strictMode && !isStrictLocked) {
                    val strictDurations = listOf(
                        "Today" to 0,
                        "1d" to 1,
                        "3d" to 3,
                        "7d" to 7,
                        "Perm" to null,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        strictDurations.forEach { (label, days) ->
                            val selected = strictDurationDays == days
                            StatusPillBadge(
                                text = label,
                                accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                containerColor = if (selected) FocusPalette.Coral else FocusPalette.ElevatedSurface,
                                borderColor = if (selected) FocusPalette.Coral else FocusPalette.BorderHairline,
                                onClick = { strictDurationDays = days },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkg = selectedAppId ?: return@Button
                    val mins = limitText.toIntOrNull()?.coerceAtLeast(1) ?: suggestedMins
                    onSave(pkg, mins, difficulty, strictMode, strictDurationDays)
                },
                enabled = selectedAppId != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FocusPalette.SilkAlabaster,
                    contentColor = FocusPalette.SilkAlabasterInk,
                ),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialLimit != null && onDelete != null) {
                    TextButton(onClick = { onDelete(initialLimit) }) {
                        Text("Delete", color = FocusPalette.Coral)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = FocusPalette.TextSecondary)
                }
            }
        },
    )
}

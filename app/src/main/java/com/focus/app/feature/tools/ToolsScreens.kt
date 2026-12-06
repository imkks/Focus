package com.focus.app.feature.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import com.focus.app.ui.components.FocusTextField
import com.focus.app.ui.components.TintedAppIconBox
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.notifications.NotificationTagEngine
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun NotificationInboxScreen(
    onBack: () -> Unit,
    onManageBlocks: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ToolsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.clickable(onClick = onBack),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBackIosNew,
                    contentDescription = "Back",
                    tint = FocusPalette.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Digest Inbox",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            StatusPillBadge(
                text = if (uiState.nbEnabled) "Pause batching" else "Resume batching",
                accentColor = if (uiState.nbEnabled) FocusPalette.Gold else FocusPalette.Mint,
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                onClick = { viewModel.setNotificationBatchingEnabled(!uiState.nbEnabled) },
            )
        }

        NotificationInboxSection(
            uiState = uiState,
            viewModel = viewModel,
            onManageBlocks = null,
            modifier = Modifier.weight(1f),
        )

        // Sticky V2 Balanced Dual Bottom Action Bar (1:1 with Stitch 09)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FocusPalette.Canvas)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = FocusPalette.CardSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onManageBlocks),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Manage Apps",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            SilkAlabasterButton(
                text = "Clear All (${uiState.inboxItems.size})",
                enabled = uiState.inboxItems.isNotEmpty(),
                onClick = viewModel::clearAllInbox,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun NotificationInboxSection(
    uiState: ToolsUiState,
    viewModel: ToolsViewModel,
    onManageBlocks: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Saved Count + Digest Slots Card (V2 Mist Ice -> Sage hairline)
        item {
            BentoCard(
                contentPadding = PaddingValues(18.dp),
                topAccentBrush = Brush.horizontalGradient(
                    colors = listOf(FocusPalette.Cyan, FocusPalette.Mint),
                ),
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
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .background(FocusPalette.CyanContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = FocusPalette.Cyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "${uiState.inboxItems.size} interruptions silenced today",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            val minsPreserved = (uiState.inboxItems.size * 0.5).toInt().coerceAtLeast(if (uiState.inboxItems.isNotEmpty()) 1 else 0)
                            Text(
                                text = if (minsPreserved > 0) {
                                    "~${minsPreserved} min of uninterrupted flow preserved"
                                } else {
                                    "Next delivery: ${uiState.nextDigestSlot}"
                                },
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    NocturnalSwitch(
                        checked = uiState.nbEnabled,
                        onCheckedChange = viewModel::setNotificationBatchingEnabled,
                        accentColor = FocusPalette.Indigo,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                var showSlotsDialog by remember { mutableStateOf(false) }
                var showChannelsDialog by remember { mutableStateOf(false) }
                val slotTokens = uiState.digestSlotsFormatted
                    .split(",", "·", "|")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .ifEmpty { listOf("09:00", "13:00", "17:00", "22:00") }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    slotTokens.take(4).forEach { slot ->
                        val isNext = uiState.nextDigestSlot.contains(slot, ignoreCase = true)
                        StatusPillBadge(
                            text = slot,
                            accentColor = if (isNext) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (isNext) FocusPalette.Indigo else FocusPalette.ElevatedSurface,
                            borderColor = if (isNext) FocusPalette.Indigo else FocusPalette.BorderHairline,
                            onClick = { showSlotsDialog = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPillBadge(
                        text = "Edit Digest Times",
                        accentColor = FocusPalette.Cyan,
                        containerColor = FocusPalette.CyanContainer,
                        borderColor = FocusPalette.CyanBorder,
                        onClick = { showSlotsDialog = true },
                    )
                    StatusPillBadge(
                        text = "Channel Rules (${uiState.channelMetaList.size})",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        onClick = { showChannelsDialog = true },
                    )
                }

                if (showSlotsDialog) {
                    var slotsText by remember { mutableStateOf(uiState.digestSlotsFormatted) }
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showSlotsDialog = false },
                        containerColor = FocusPalette.CardSurface,
                        titleContentColor = FocusPalette.TextPrimary,
                        textContentColor = FocusPalette.TextSecondary,
                        title = { Text("Edit Digest Schedule") },
                        text = {
                            FocusTextField(
                                value = slotsText,
                                onValueChange = { slotsText = it },
                                label = "24h HH:MM times (comma separated)",
                                placeholder = "09:00, 13:00, 17:00, 22:00",
                                accentColor = FocusPalette.Cyan,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.updateDigestSlots(slotsText)
                                    showSlotsDialog = false
                                },
                            ) {
                                Text("Save", color = FocusPalette.Mint)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showSlotsDialog = false }) {
                                Text("Cancel", color = FocusPalette.TextSecondary)
                            }
                        },
                    )
                }

                if (showChannelsDialog) {
                    var chQuery by remember { mutableStateOf("") }
                    val filteredChannels = remember(uiState.channelMetaList, chQuery) {
                        val q = chQuery.trim()
                        val list = if (q.isEmpty()) uiState.channelMetaList else {
                            uiState.channelMetaList.filter {
                                it.appId.contains(q, true) || it.channelName.contains(q, true) || it.channelId.contains(q, true)
                            }
                        }
                        list.take(40)
                    }
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showChannelsDialog = false },
                        containerColor = FocusPalette.CardSurface,
                        titleContentColor = FocusPalette.TextPrimary,
                        textContentColor = FocusPalette.TextSecondary,
                        title = { Text("App & Channel Rules") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FocusTextField(
                                    value = chQuery,
                                    onValueChange = { chQuery = it },
                                    label = "Search package or channel",
                                    placeholder = "e.g. instagram, whatsapp",
                                    accentColor = FocusPalette.Indigo,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                LazyColumn(modifier = Modifier.height(220.dp)) {
                                    items(filteredChannels, key = { it.id }) { ch ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ch.channelName, color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                                Text(ch.appId, color = FocusPalette.TextMuted, style = MaterialTheme.typography.labelSmall)
                                            }
                                            StatusPillBadge(
                                                text = "Instant",
                                                accentColor = FocusPalette.Mint,
                                                containerColor = FocusPalette.MintContainer,
                                                borderColor = FocusPalette.MintBorder,
                                                onClick = {
                                                    viewModel.setRuleTag(ch.appId, ch.channelId, "", NotificationTagEngine.TAG_INSTANT)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showChannelsDialog = false }) {
                                Text("Close", color = FocusPalette.TextSecondary)
                            }
                        },
                    )
                }
            }
        }

        // 2. Local Privacy Banner
        item {
            BentoCard(
                containerColor = FocusPalette.MintContainer.copy(alpha = 0.4f),
                borderColor = FocusPalette.MintBorder,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = FocusPalette.Mint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Processed 100% locally on your phone · Zero cloud sync",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // 3. Grouped Expandable App Drawers
        if (uiState.inboxItems.isEmpty()) {
            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        text = "Scheduled Inbox Empty",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Grant Notification Access in Permissions and enable Notification Batching to catch distracting alerts here.",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            val grouped = uiState.inboxItems.groupBy { item ->
                if (item.packageName == "com.google.android.gm" && !item.subText.isNullOrBlank()) {
                    "${item.packageName}|${item.subText}"
                } else {
                    item.packageName
                }
            }.entries.toList()
            item {
                val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
                val showAllMap = remember { mutableStateMapOf<String, Boolean>() }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    grouped.forEachIndexed { idx, (groupId, itemsForPkg) ->
                        val pkg = itemsForPkg.first().packageName
                        val sub = itemsForPkg.first().subText
                        val isExpanded = expandedMap[groupId] ?: (idx == 0)
                        val showAll = showAllMap[groupId] == true
                        val visibleItems = if (showAll || itemsForPkg.size <= 4) itemsForPkg else itemsForPkg.take(4)
                        val remainingHidden = itemsForPkg.size - visibleItems.size
                        val baseLabel = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { pkg }
                        val appLabel = if (pkg == "com.google.android.gm" && !sub.isNullOrBlank()) "$baseLabel ($sub)" else baseLabel

                        BentoCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedMap[groupId] = !isExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TintedAppIconBox(
                                        icon = Icons.Rounded.Apps,
                                        tint = FocusPalette.TextSecondary,
                                        containerColor = FocusPalette.ElevatedSurface,
                                        borderColor = FocusPalette.BorderHairline,
                                        size = 38.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = 11.dp,
                                    )
                                    Column {
                                        Text(
                                            text = "$appLabel · ${itemsForPkg.size}",
                                            color = FocusPalette.TextPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = "${itemsForPkg.size} batched",
                                            color = FocusPalette.TextMuted,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatusPillBadge(
                                        text = "Always allow",
                                        accentColor = FocusPalette.TextSecondary,
                                        containerColor = FocusPalette.ElevatedSurface,
                                        borderColor = FocusPalette.BorderHairline,
                                        onClick = { viewModel.setAppTag(pkg, NotificationTagEngine.TAG_INSTANT) },
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = FocusPalette.TextSecondary,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier.padding(top = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    visibleItems.forEach { item ->
                                        BentoCard(
                                            containerColor = FocusPalette.ElevatedSurface,
                                            borderColor = FocusPalette.BorderHairline,
                                            cornerRadius = 16.dp,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                    Text(
                                                        text = item.title ?: appLabel,
                                                        color = FocusPalette.TextPrimary,
                                                        style = MaterialTheme.typography.titleMedium,
                                                    )
                                                    if (!item.text.isNullOrBlank()) {
                                                        Text(
                                                            text = item.text,
                                                            color = FocusPalette.TextSecondary,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                    }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    if (pkg in NotificationTagEngine.KEY_LEVEL_EXEMPT_PACKAGES || !item.channelId.isNullOrBlank()) {
                                                        StatusPillBadge(
                                                            text = "Instant",
                                                            accentColor = FocusPalette.Indigo,
                                                            containerColor = FocusPalette.IndigoContainer,
                                                            borderColor = FocusPalette.IndigoBorder,
                                                            onClick = {
                                                                viewModel.setRuleTag(
                                                                    packageName = pkg,
                                                                    channelId = item.channelId.orEmpty(),
                                                                    notificationKey = if (pkg == "com.google.android.gm" && !item.subText.isNullOrBlank()) item.subText else item.key,
                                                                    tag = NotificationTagEngine.TAG_INSTANT,
                                                                )
                                                                viewModel.dismissNotification(item.key)
                                                            },
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircleOutline,
                                                        contentDescription = "Open",
                                                        tint = FocusPalette.Mint,
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clickable { viewModel.openAndDismissNotification(item.key) },
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Dismiss",
                                                        tint = FocusPalette.Coral,
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clickable { viewModel.dismissNotification(item.key) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (remainingHidden > 0) {
                                        TextButton(onClick = { showAllMap[groupId] = true }) {
                                            Text("See $remainingHidden more", color = FocusPalette.Cyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Bottom Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onManageBlocks != null) {
                    StatusPillBadge(
                        text = "Manage Blocks",
                        accentColor = FocusPalette.TextPrimary,
                        containerColor = FocusPalette.CardSurface,
                        borderColor = FocusPalette.BorderHairline,
                        onClick = onManageBlocks,
                    )
                }
                if (uiState.inboxItems.isNotEmpty()) {
                    SilkAlabasterButton(
                        text = "Clear All Batched (${uiState.inboxItems.size})",
                        onClick = viewModel::clearAllInbox,
                        modifier = Modifier.weight(1f),
                    )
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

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import com.focus.app.ui.components.DesaturatedAppIconTile
import com.focus.app.ui.components.FocusTextField
import com.focus.app.ui.components.TintedAppIconBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    var showChannelsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        // V2 Calm Digest Top App Bar (1:1 with Stitch 09)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = FocusPalette.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Digest Inbox",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { viewModel.setNotificationBatchingEnabled(!uiState.nbEnabled) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (uiState.nbEnabled) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (uiState.nbEnabled) FocusPalette.Gold else FocusPalette.Mint,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (uiState.nbEnabled) "Pause 30m" else "Resume",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { showChannelsDialog = true },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Channel Rules",
                            tint = FocusPalette.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        NotificationInboxSection(
            uiState = uiState,
            viewModel = viewModel,
            onManageBlocks = null,
            showInlineBottomActions = false,
            openChannelsTrigger = showChannelsDialog,
            onDismissChannelsDialog = { showChannelsDialog = false },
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
    showInlineBottomActions: Boolean = true,
    openChannelsTrigger: Boolean = false,
    onDismissChannelsDialog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showSlotsDialog by remember { mutableStateOf(false) }
    var showChannelsDialogInternal by remember { mutableStateOf(false) }
    val showChannelsDialog = openChannelsTrigger || showChannelsDialogInternal

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Saved Count + Digest Slots Card (Exact Stitch 09: bg-surface, 2dp Indigo->Mint->MintBright top gradient)
        item {
            BentoCard(
                containerColor = FocusPalette.SurfaceBase,
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(20.dp),
                topAccentBrush = Brush.horizontalGradient(
                    colors = listOf(FocusPalette.Indigo, FocusPalette.Mint, FocusPalette.MintBright),
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FocusPalette.IndigoContainer,
                        border = BorderStroke(1.dp, FocusPalette.IndigoBorder),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = FocusPalette.Indigo,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val silencedHeading = buildAnnotatedString {
                            withStyle(SpanStyle(color = FocusPalette.Indigo, fontWeight = FontWeight.Bold)) {
                                append("${uiState.inboxItems.size}")
                            }
                            withStyle(SpanStyle(color = FocusPalette.TextPrimary, fontWeight = FontWeight.SemiBold)) {
                                append(" interruptions silenced today")
                            }
                        }
                        Text(
                            text = silencedHeading,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val minsPreserved = (uiState.inboxItems.size * 0.5).toInt()
                            .coerceAtLeast(if (uiState.inboxItems.isNotEmpty()) 1 else 0)
                        Text(
                            text = if (minsPreserved > 0) {
                                "~$minsPreserved min of uninterrupted flow preserved"
                            } else {
                                "Quiet sanctuary · zero interruptions buffered"
                            },
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = FocusPalette.BorderHairline)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(FocusPalette.Indigo),
                        )
                        Text(
                            text = "Next delivery · ${uiState.nextDigestSlot}",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Text(
                        text = "Daily schedule",
                        color = FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showSlotsDialog = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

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
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showSlotsDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isNext) FocusPalette.IndigoContainer else FocusPalette.ElevatedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isNext) FocusPalette.Indigo else Color.White.copy(alpha = 0.06f),
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = slot,
                                    color = if (isNext) FocusPalette.TextPrimary else FocusPalette.TextSecondary,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Local Privacy Banner (matte obsidian hairline pill — 1:1 Stitch 09)
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
            val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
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

                        BentoCard(
                            containerColor = FocusPalette.SurfaceBase,
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedMap[groupId] = !isExpanded }
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    DesaturatedAppIconTile(
                                        packageName = pkg,
                                        size = 40.dp,
                                        iconSize = 20.dp,
                                        cornerRadius = 12.dp,
                                    )
                                    Column {
                                        Text(
                                            text = "$appLabel · ${itemsForPkg.size}",
                                            color = FocusPalette.TextPrimary,
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        )
                                        Text(
                                            text = "${itemsForPkg.size} batched",
                                            color = FocusPalette.TextSecondary,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (isExpanded) {
                                        StatusPillBadge(
                                            text = "Always allow",
                                            accentColor = FocusPalette.TextSecondary,
                                            containerColor = Color.Transparent,
                                            borderColor = FocusPalette.OutlineVariant.copy(alpha = 0.30f),
                                            onClick = { viewModel.setAppTag(pkg, NotificationTagEngine.TAG_INSTANT) },
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = FocusPalette.TextSecondary,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column {
                                    visibleItems.forEach { item ->
                                        HorizontalDivider(
                                            color = FocusPalette.BorderSubtle,
                                            thickness = 1.dp,
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                val headline = buildString {
                                                    append(item.title ?: appLabel)
                                                    if (!item.text.isNullOrBlank()) {
                                                        append(": ")
                                                        append(item.text)
                                                    }
                                                }
                                                Text(
                                                    text = headline,
                                                    color = FocusPalette.TextPrimary,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 2,
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = timeFmt.format(Date(item.postTime)),
                                                    color = FocusPalette.TextSecondary.copy(alpha = 0.75f),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(FocusPalette.Mint.copy(alpha = 0.12f))
                                                        .clickable { viewModel.openAndDismissNotification(item.key) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = "Open",
                                                        tint = FocusPalette.Mint,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(FocusPalette.CardSurface)
                                                        .clickable { viewModel.dismissNotification(item.key) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Dismiss",
                                                        tint = FocusPalette.TextSecondary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (remainingHidden > 0) {
                                        TextButton(
                                            onClick = { showAllMap[groupId] = true },
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        ) {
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

        // 4. Inline Bottom Actions (only when embedded outside NotificationInboxScreen)
        if (showInlineBottomActions) {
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
                            text = "Clear All (${uiState.inboxItems.size})",
                            onClick = viewModel::clearAllInbox,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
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
                    accentColor = FocusPalette.Indigo,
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
            onDismissRequest = {
                showChannelsDialogInternal = false
                onDismissChannelsDialog()
            },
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
                TextButton(
                    onClick = {
                        showChannelsDialogInternal = false
                        onDismissChannelsDialog()
                    },
                ) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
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
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "Exam Onboarding Search (${uiState.totalExamCount} exams)",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FocusTextField(
                    value = uiState.examQuery,
                    onValueChange = viewModel::setExamQuery,
                    placeholder = "Search exam (NEET, JEE, UPSC, SAT, GATE...)",
                    accentColor = FocusPalette.Indigo,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.examResults.take(12).forEach { exam ->
                        val selected = uiState.selectedExamStory?.exam?.id == exam.id
                        StatusPillBadge(
                            text = exam.name,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Mint else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                            onClick = { viewModel.selectExam(exam) },
                        )
                    }
                }
            }
        }

        val story = uiState.selectedExamStory
        if (story != null) {
            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        text = story.exam.fullName.ifBlank { story.exam.name },
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Category: ${story.exam.category}",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (story.chanceLabel != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPillBadge(
                            text = "${story.appearedText} preparing · ${story.seatsText} seats",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                        )
                    }
                }
            }
        }

        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "Daily Screen-Time Baseline",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    screenBuckets.forEach { (key, label) ->
                        val selected = uiState.screenBucketKey == key
                        StatusPillBadge(
                            text = label,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Indigo else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Indigo else FocusPalette.BorderHairline,
                            onClick = { viewModel.selectScreenBucket(key) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Estimated daily screen baseline: ~${uiState.projectedScreenHours}h/day",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily Anchor: ${goalMins}m/day",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = "-30m",
                            accentColor = FocusPalette.TextSecondary,
                            containerColor = FocusPalette.ElevatedSurface,
                            borderColor = FocusPalette.BorderHairline,
                            onClick = { goalMins = (goalMins - 30).coerceAtLeast(30) },
                        )
                        StatusPillBadge(
                            text = "+30m",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                            onClick = { goalMins = (goalMins + 30).coerceAtMost(480) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                SilkAlabasterButton(
                    text = "Save Study Profile & Commitment",
                    onClick = { viewModel.saveExamCommitment(goalMins) },
                )
                if (uiState.examSavedMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.examSavedMessage,
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelMedium,
                    )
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
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "Local JSON/ZIP Backup & Restore",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Exports & restores your App Limits, Blocked Websites, Study Mode rules, Focus Rhythms, Study Goals, and Digest Tags strictly on-device via Storage Access Framework.",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(14.dp))
                SilkAlabasterButton(
                    text = "Export Local ZIP Backup",
                    onClick = { exportLauncher.launch("focus_backup.zip") },
                )
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { importLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Restore From Backup File",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (uiState.backupStatusMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = uiState.backupStatusMessage,
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

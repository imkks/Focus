package com.focus.app.feature.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.core.usage.AppCategory
import com.focus.app.core.usage.ResolvedAppUsageItem
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.feature.growth.GrowthHostScreen
import com.focus.app.feature.limits.LimitsViewModel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun ProgressHostScreen(
    initialSubTab: Int = 0,
    onOpenPermissions: () -> Unit = {},
    onOpenInbox: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var subTab by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) }

    LaunchedEffect(initialSubTab) {
        subTab = initialSubTab.coerceIn(0, 3)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenPermissions),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = "Permissions",
                            tint = FocusPalette.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = "Progress",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                Surface(
                    shape = CircleShape,
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenInbox),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Inbox",
                            tint = FocusPalette.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            SegmentedPillTabs(
                options = listOf("Screen Time", "Streaks", "Stamps", "Tools"),
                selectedIndex = subTab.coerceIn(0, 3),
                onSelect = { subTab = it },
                activeColor = FocusPalette.SilkAlabaster,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        when (subTab) {
            0 -> UsageScreen(modifier = Modifier.fillMaxSize())
            1 -> GrowthHostScreen(initialTab = 0, showHeaderTabs = false, modifier = Modifier.fillMaxSize())
            2 -> GrowthHostScreen(initialTab = 1, showHeaderTabs = false, modifier = Modifier.fillMaxSize())
            else -> GrowthHostScreen(initialTab = 2, showHeaderTabs = true, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun UsageScreen(
    modifier: Modifier = Modifier,
    viewModel: UsageViewModel = hiltViewModel(),
    limitsViewModel: LimitsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val limitsState by limitsViewModel.uiState.collectAsStateWithLifecycle()
    val limitMap = remember(limitsState.limits) { limitsState.limits.associateBy { it.limit.appId } }
    var editingLimitApp by remember { mutableStateOf<ResolvedAppUsageItem?>(null) }
    val totalMs = state.summary.totalUsageMillis.coerceAtLeast(1L)
    val distractingRatio = (state.summary.distractingUsageMillis.toFloat() / totalMs).coerceIn(0f, 1f)
    val productiveRatio = (state.summary.productiveUsageMillis.toFloat() / totalMs).coerceIn(0f, 1f)
    val otherRatio = (1f - distractingRatio - productiveRatio).coerceAtLeast(0f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 0. Today | 7 Days | 30 Days Toggle + Saved Time Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UsageWindowRange.entries.forEach { range ->
                        val selected = state.range == range
                        StatusPillBadge(
                            text = range.label,
                            accentColor = if (selected) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                            containerColor = if (selected) FocusPalette.ElevatedSurface else FocusPalette.CardSurface,
                            borderColor = if (selected) FocusPalette.IndigoBorder else FocusPalette.BorderHairline,
                            onClick = { viewModel.selectRange(range) },
                        )
                    }
                }

                val savedLabel = if (state.impact.hasData && state.impact.timeSavedDailyMins >= 0) {
                    "${state.impact.timeSavedDailyMins}m saved vs avg"
                } else {
                    "Sync"
                }
                StatusPillBadge(
                    text = savedLabel,
                    accentColor = FocusPalette.Mint,
                    containerColor = FocusPalette.MintContainer,
                    borderColor = FocusPalette.MintBorder,
                    leadingIcon = Icons.Rounded.Sync,
                    onClick = { viewModel.refresh() },
                )
            }
        }

        // 1. Total Screen Time + Phone Unlocks Bento Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BentoCard(
                    modifier = Modifier.weight(1.75f),
                    ambientGlowColor = FocusPalette.Mint,
                    ambientGlowAlignment = Alignment.TopStart,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Text(
                        text = formatDurationMillis(state.summary.totalUsageMillis),
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = when (state.range) {
                            UsageWindowRange.TODAY -> "Total screen time"
                            UsageWindowRange.SEVEN_DAYS -> "7d screen time · Focus ${formatDurationMillis(state.windowFocusTotalMs)} (${state.averageDailyFocusMins}m/day)"
                            UsageWindowRange.THIRTY_DAYS -> "30d screen time · Focus ${formatDurationMillis(state.windowFocusTotalMs)} (${state.averageDailyFocusMins}m/day)"
                        },
                        color = FocusPalette.TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(FocusPalette.ElevatedSurface),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (distractingRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(distractingRatio.coerceAtLeast(0.05f))
                                    .height(8.dp)
                                    .background(FocusPalette.Coral),
                            )
                        }
                        if (productiveRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(productiveRatio.coerceAtLeast(0.05f))
                                    .height(8.dp)
                                    .background(FocusPalette.Mint),
                            )
                        }
                        if (otherRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(otherRatio.coerceAtLeast(0.05f))
                                    .height(8.dp)
                                    .background(FocusPalette.TextMuted),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        LegendDotColumn("Distracting", formatDurationMillis(state.summary.distractingUsageMillis), FocusPalette.Coral)
                        LegendDotColumn("Productive", formatDurationMillis(state.summary.productiveUsageMillis), FocusPalette.Mint)
                    }
                }

                BentoCard(
                    modifier = Modifier.weight(1f),
                    ambientGlowColor = FocusPalette.Indigo,
                    ambientGlowAlignment = Alignment.TopCenter,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(FocusPalette.IndigoContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = FocusPalette.Indigo,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "${state.unlockCount}",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = "Phone unlocks",
                        color = FocusPalette.TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // 1b. Focus vs Distracting Bar Breakdown
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when (state.range) {
                            UsageWindowRange.TODAY -> "Recent 7-Day Focus"
                            UsageWindowRange.SEVEN_DAYS -> "Weekly Focus Breakdown"
                            UsageWindowRange.THIRTY_DAYS -> "Monthly Study Stats (30 Days)"
                        },
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("● Focus", color = FocusPalette.Mint, style = MaterialTheme.typography.labelSmall)
                        Text("Target 30m+", color = FocusPalette.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                val maxMins = (state.trendBars.maxOfOrNull { it.focusMinutes } ?: 60).coerceAtLeast(60)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    state.trendBars.forEach { bar ->
                        val frac = (bar.focusMinutes.toFloat() / maxMins.toFloat()).coerceIn(0.08f, 1f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 12.dp, height = (60f * frac).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (bar.focusMinutes > 0) FocusPalette.Mint else FocusPalette.ElevatedSurface),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bar.label,
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }

        // 1c. Weekly Comparison Report Card
        if (state.range != UsageWindowRange.TODAY) {
            item {
                val cmp = state.weeklyComparison
                val deltaText = when {
                    cmp.deltaPercent > 0 -> "+${cmp.deltaPercent}% vs last week"
                    cmp.deltaPercent < 0 -> "${cmp.deltaPercent}% vs last week"
                    else -> "No change vs last week"
                }
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Weekly Screen Time Report",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        StatusPillBadge(
                            text = deltaText,
                            accentColor = if (cmp.deltaPercent <= 0) FocusPalette.Mint else FocusPalette.Coral,
                            containerColor = if (cmp.deltaPercent <= 0) FocusPalette.MintContainer else FocusPalette.CoralContainer,
                            borderColor = if (cmp.deltaPercent <= 0) FocusPalette.MintBorder else FocusPalette.CoralBorder,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        LegendDotColumn("This week", formatDurationMillis(cmp.thisWeekTotalMs), FocusPalette.Cyan)
                        LegendDotColumn("Last week", formatDurationMillis(cmp.prevWeekTotalMs), FocusPalette.TextMuted)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    cmp.topDistractingApp?.let { topDist ->
                        Text(
                            text = "Most distracting: ${topDist.appName} (${formatDurationMillis(topDist.usageInMillis)})",
                            color = FocusPalette.Coral,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    cmp.topProductiveApp?.let { topProd ->
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Top study app: ${topProd.appName} (${formatDurationMillis(topProd.usageInMillis)})",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // 2. Search Bar
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::updateQuery,
                placeholder = { Text("Search installed apps...", color = FocusPalette.TextMuted) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = FocusPalette.TextMuted,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FocusPalette.Indigo,
                    unfocusedBorderColor = FocusPalette.BorderHairline,
                    focusedContainerColor = FocusPalette.CardSurface,
                    unfocusedContainerColor = FocusPalette.CardSurface,
                    focusedTextColor = FocusPalette.TextPrimary,
                    unfocusedTextColor = FocusPalette.TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 3. Category Filter Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val allSelected = state.selectedCategory == null
                StatusPillBadge(
                    text = "All",
                    accentColor = if (allSelected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                    containerColor = if (allSelected) FocusPalette.Mint else FocusPalette.CardSurface,
                    borderColor = if (allSelected) FocusPalette.Mint else FocusPalette.BorderHairline,
                    onClick = { viewModel.selectCategory(null) },
                )
                AppCategory.entries.forEach { cat ->
                    val selected = state.selectedCategory == cat
                    StatusPillBadge(
                        text = cat.label,
                        accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                        containerColor = if (selected) FocusPalette.Mint else FocusPalette.CardSurface,
                        borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                        onClick = { viewModel.selectCategory(cat) },
                    )
                }
            }
        }

        // 4. App Breakdown List
        if (state.filteredItems.isEmpty()) {
            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = FocusPalette.Indigo,
                        )
                        Text(
                            text = "No usage data yet. Grant Usage Access and tap Refresh.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        } else {
            items(state.filteredItems, key = { it.appId }) { item ->
                val existingLimit = limitMap[item.appId]
                UsageAppRow(
                    item = item,
                    limitMins = existingLimit?.limit?.appLimitMins,
                    onEditLimit = { editingLimitApp = item },
                    onSelectCategory = { cat -> viewModel.setAppCategory(item.appId, cat) },
                )
            }
        }
    }

    val targetApp = editingLimitApp
    if (targetApp != null) {
        var minsText by remember(targetApp.appId) {
            mutableStateOf((limitMap[targetApp.appId]?.limit?.appLimitMins ?: 30).toString())
        }
        AlertDialog(
            onDismissRequest = { editingLimitApp = null },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Daily Limit · ${targetApp.appName}") },
            text = {
                OutlinedTextField(
                    value = minsText,
                    onValueChange = { minsText = it.filter(Char::isDigit) },
                    label = { Text("Minutes per day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val mins = minsText.toIntOrNull()?.coerceIn(1, 720) ?: 30
                        limitsViewModel.saveLimit(targetApp.appId, mins, AppLimitDifficulty.NORMAL, false)
                        editingLimitApp = null
                    },
                ) {
                    Text("Save", color = FocusPalette.Mint)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingLimitApp = null }) {
                    Text("Cancel", color = FocusPalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun LegendDotColumn(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Text(
                text = label,
                color = FocusPalette.TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = FocusPalette.TextPrimary,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun UsageAppRow(
    item: ResolvedAppUsageItem,
    limitMins: Int?,
    onEditLimit: () -> Unit,
    onSelectCategory: (AppCategory) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val (catColor, catBg, catBorder) = when (item.category) {
        AppCategory.DISTRACTING -> Triple(FocusPalette.Coral, FocusPalette.CoralContainer, FocusPalette.CoralBorder)
        AppCategory.PRODUCTIVE -> Triple(FocusPalette.Mint, FocusPalette.MintContainer, FocusPalette.MintBorder)
        AppCategory.NON_DISTRACTING, AppCategory.IGNORE_APP_USAGE ->
            Triple(FocusPalette.TextSecondary, FocusPalette.ElevatedSurface, FocusPalette.BorderHairline)
    }

    BentoCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.appName,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "· ${formatDurationMillis(item.usageInMillis)}",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPillBadge(
                        text = item.category.label,
                        accentColor = catColor,
                        containerColor = catBg,
                        borderColor = catBorder,
                        onClick = { expanded = true },
                    )
                    if (item.pmUsageInMillis > 0L) {
                        Text(
                            text = "Study: ${formatDurationMillis(item.pmUsageInMillis)}",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPillBadge(
                        text = if (limitMins != null) "${limitMins}m" else "+ Limit",
                        accentColor = if (limitMins != null) FocusPalette.Gold else FocusPalette.Indigo,
                        containerColor = if (limitMins != null) FocusPalette.GoldContainer else FocusPalette.IndigoContainer,
                        borderColor = if (limitMins != null) FocusPalette.GoldBorder else FocusPalette.IndigoBorder,
                        onClick = onEditLimit,
                    )
                    if (item.category == AppCategory.PRODUCTIVE) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Change Category",
                            tint = FocusPalette.Mint,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { expanded = true },
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    AppCategory.entries.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.label) },
                            onClick = {
                                expanded = false
                                onSelectCategory(cat)
                            },
                        )
                    }
                }
            }
        }
    }
}

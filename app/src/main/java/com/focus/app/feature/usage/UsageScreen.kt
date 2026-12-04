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
import com.focus.app.core.usage.AppCategory
import com.focus.app.core.usage.ResolvedAppUsageItem
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.feature.growth.GrowthHostScreen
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
    var subTab by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }

    LaunchedEffect(initialSubTab) {
        subTab = initialSubTab.coerceIn(0, 2)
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
                options = listOf("Screen Time", "Streaks", "Stamps"),
                selectedIndex = subTab,
                onSelect = { subTab = it },
                activeColor = FocusPalette.SilkAlabaster,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        when (subTab) {
            0 -> UsageScreen(modifier = Modifier.fillMaxSize())
            1 -> GrowthHostScreen(initialTab = 0, showHeaderTabs = false, modifier = Modifier.fillMaxSize())
            else -> GrowthHostScreen(initialTab = 1, showHeaderTabs = false, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun UsageScreen(
    modifier: Modifier = Modifier,
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
        // 1. Total Screen Time + Balance Bar + Refresh Pill
        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = formatDurationMillis(state.summary.totalUsageMillis),
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "Total screen time today",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    StatusPillBadge(
                        text = "Refresh",
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        leadingIcon = Icons.Rounded.Sync,
                        onClick = { viewModel.refresh() },
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Stacked Coral / Mint / Slate Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FocusPalette.ElevatedSurface),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (distractingRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(distractingRatio.coerceAtLeast(0.05f))
                                .height(10.dp)
                                .background(FocusPalette.Coral),
                        )
                    }
                    if (productiveRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(productiveRatio.coerceAtLeast(0.05f))
                                .height(10.dp)
                                .background(FocusPalette.Mint),
                        )
                    }
                    if (otherRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(otherRatio.coerceAtLeast(0.05f))
                                .height(10.dp)
                                .background(FocusPalette.TextMuted),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LegendDotColumn("Distracting", formatDurationMillis(state.summary.distractingUsageMillis), FocusPalette.Coral)
                    LegendDotColumn("Productive", formatDurationMillis(state.summary.productiveUsageMillis), FocusPalette.Mint)
                    LegendDotColumn(
                        "Others",
                        formatDurationMillis(
                            (state.summary.totalUsageMillis -
                                state.summary.distractingUsageMillis -
                                state.summary.productiveUsageMillis).coerceAtLeast(0L),
                        ),
                        FocusPalette.TextMuted,
                    )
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
                UsageAppRow(
                    item = item,
                    onSelectCategory = { cat -> viewModel.setAppCategory(item.appId, cat) },
                )
            }
        }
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
                if (item.category == AppCategory.PRODUCTIVE) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Change Category",
                        tint = FocusPalette.Mint,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { expanded = true },
                    )
                } else {
                    StatusPillBadge(
                        text = "Category",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        onClick = { expanded = true },
                    )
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

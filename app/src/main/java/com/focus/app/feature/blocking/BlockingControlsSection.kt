package com.focus.app.feature.blocking

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.ui.unit.sp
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.feature.limits.LimitsScreen
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.FocusTextField
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun BlocksHostScreen(
    modifier: Modifier = Modifier,
    blockingViewModel: BlockingViewModel = hiltViewModel(),
    limitsViewModel: com.focus.app.feature.limits.LimitsViewModel = hiltViewModel(),
) {
    var subTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val subTabs = listOf("App Limits", "Dopamine Traps", "Study Mode")
    val blockingState by blockingViewModel.uiState.collectAsStateWithLifecycle()
    val limitsState by limitsViewModel.uiState.collectAsStateWithLifecycle()
    val activeShieldCount = blockingState.featureMap.values.count { it.isEnabled } + limitsState.limits.size
    var showGuardrailsHelp by remember { mutableStateOf(false) }
    var showShieldStatusDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Exact Stitch 05 Header ("Blocks" | "• 4 active" + "?" circle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Blocks",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp, lineHeight = 30.sp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPillBadge(
                        text = if (limitsState.isMonitorRunning) "$activeShieldCount active" else "Shield paused",
                        accentColor = FocusPalette.TextPrimary,
                        dotColor = if (limitsState.isMonitorRunning) FocusPalette.Mint else FocusPalette.Gold,
                        containerColor = FocusPalette.CardSurface,
                        borderColor = FocusPalette.BorderHairline,
                        showDot = true,
                        onClick = { showShieldStatusDialog = true },
                    )
                    Surface(
                        shape = CircleShape,
                        color = FocusPalette.CardSurface,
                        border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { showGuardrailsHelp = true },
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "How Guardrails Work",
                                tint = FocusPalette.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // 2. Exact Stitch 05 Always-On Guardrails Banner (rounded-2xl, border-secondary/30, 28dp bg-secondary/10 tile)
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.IndigoBorder,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(FocusPalette.IndigoSoftContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = FocusPalette.Indigo,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "Always-on guardrails — active even outside focus sessions",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.labelMedium.copy(lineHeight = 18.sp),
                    )
                }
            }

            // 3. Exact Stitch 05 3-Tab Segmented Control (App Limits | Dopamine Traps | Study Mode)
            SegmentedPillTabs(
                options = subTabs,
                selectedIndex = subTabIndex,
                onSelect = { subTabIndex = it },
                activeColor = FocusPalette.SilkAlabaster,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        when (subTabIndex) {
            0 -> LimitsScreen(
                blockedWebsiteCount = blockingState.blockedDomains.size,
                adultFilterEnabled = blockingState.websiteConfigs["adult"] == true,
                allowedStudyCount = blockingState.allowedKeywords.size + blockingState.allowedWebsites.size,
                shortFormFeatures = BlockingViewModel.SHORTS_FEATURES.map { (id, label) ->
                    val fs = blockingState.featureMap[id]
                    com.focus.app.feature.limits.ShortFormSummaryItem(
                        id = id,
                        label = label,
                        enabled = fs?.isEnabled == true,
                        difficulty = AppLimitDifficulty.fromRaw(fs?.difficultyLevel),
                    )
                },
                onToggleShortForm = { id, label, enabled, diff ->
                    blockingViewModel.toggleFeature(id, label, enabled, diff)
                },
                onOpenWebBlocker = { subTabIndex = 1 },
                onOpenStudyMode = { subTabIndex = 2 },
                modifier = Modifier.fillMaxSize(),
                viewModel = limitsViewModel,
            )
            1 -> ShortsAndWebTab(viewModel = blockingViewModel)
            else -> StudyAndStrictTab(viewModel = blockingViewModel)
        }
    }

    if (showShieldStatusDialog) {
        AlertDialog(
            onDismissRequest = { showShieldStatusDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Real-Time Shield Engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (limitsState.isMonitorRunning) "Foreground monitor active" else "Foreground monitor paused",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        NocturnalSwitch(
                            checked = limitsState.isMonitorRunning,
                            onCheckedChange = { limitsViewModel.toggleMonitorService() },
                            accentColor = FocusPalette.Mint,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (limitsState.isProxyLauncherActive) "Proxy launcher synced" else "Proxy launcher not active",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = limitsViewModel::openProxyLauncherChooser) {
                            Text("Configure", color = FocusPalette.Indigo)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShieldStatusDialog = false }) {
                    Text("Done", color = FocusPalette.Mint)
                }
            },
        )
    }

    if (showGuardrailsHelp) {
        AlertDialog(
            onDismissRequest = { showGuardrailsHelp = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Graduated Friction Guardrails") },
            text = {
                Text(
                    "App Limits pause distracting apps with a 4-second physiological breath before letting you decide. Reels & Web blocks infinite short-form feeds and distracting sites even outside focus sessions.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showGuardrailsHelp = false }) {
                    Text("Got it", color = FocusPalette.Mint)
                }
            },
        )
    }
}

@Composable
private fun ShortsAndWebTab(viewModel: BlockingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var domainInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (state.isStrictFocusLocked) {
                StatusPillBadge(
                    text = "Strict Focus Active · Blockers locked",
                    accentColor = FocusPalette.Coral,
                    containerColor = FocusPalette.CoralContainer,
                    borderColor = FocusPalette.CoralBorder,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Short-Form Loops",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val activeShortCount = BlockingViewModel.SHORTS_FEATURES.count { (id, _) ->
                        state.featureMap[id]?.isEnabled == true
                    }
                    StatusPillBadge(
                        text = "$activeShortCount active",
                        accentColor = FocusPalette.Gold,
                        containerColor = FocusPalette.GoldContainer,
                        borderColor = FocusPalette.GoldBorder,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                BlockingViewModel.SHORTS_FEATURES.forEachIndexed { idx, (id, label) ->
                    val fs = state.featureMap[id]
                    val enabled = fs?.isEnabled == true
                    val diff = AppLimitDifficulty.fromRaw(fs?.difficultyLevel)
                    if (idx > 0) {
                        androidx.compose.material3.HorizontalDivider(
                            color = FocusPalette.BorderHairline,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "$label · ${if (!enabled) "Off" else if (diff == AppLimitDifficulty.NORMAL) "Block 1st" else "Allow 1st"}",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppLimitDifficulty.entries.forEach { d ->
                                    val selected = diff == d
                                    StatusPillBadge(
                                        text = if (d == AppLimitDifficulty.NORMAL) "Block 1st" else "Allow 1st",
                                        accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                        containerColor = if (selected) {
                                            if (d == AppLimitDifficulty.NORMAL) FocusPalette.Mint else FocusPalette.Gold
                                        } else {
                                            FocusPalette.ElevatedSurface
                                        },
                                        borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                                        onClick = { viewModel.setFeatureDifficulty(id, label, d) },
                                    )
                                }
                            }
                        }
                        NocturnalSwitch(
                            checked = enabled,
                            onCheckedChange = { viewModel.toggleFeature(id, label, it, diff) },
                            accentColor = if (diff == AppLimitDifficulty.NORMAL) FocusPalette.Mint else FocusPalette.Gold,
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Website Blocker (8 Browsers)",
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
        }

        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Block Adult Websites",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    NocturnalSwitch(
                        checked = state.websiteConfigs["adult"] == true,
                        onCheckedChange = { viewModel.toggleWebsiteConfig("adult", it) },
                        accentColor = FocusPalette.Cyan,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Block Distracting Seed Websites",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    NocturnalSwitch(
                        checked = state.websiteConfigs["distracting"] == true,
                        onCheckedChange = { viewModel.toggleWebsiteConfig("distracting", it) },
                        accentColor = FocusPalette.Cyan,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        placeholder = "Add domain (e.g. reddit.com)",
                        accentColor = FocusPalette.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPillBadge(
                        text = "Block",
                        accentColor = FocusPalette.SilkAlabasterInk,
                        containerColor = FocusPalette.SilkAlabaster,
                        borderColor = FocusPalette.SilkAlabaster,
                        onClick = {
                            viewModel.addBlockedDomain(domainInput)
                            domainInput = ""
                        },
                    )
                }
            }
        }

        items(state.blockedDomains, key = { it.domainName }) { entry ->
            BentoCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.domainName,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    StatusPillBadge(
                        text = "Remove",
                        accentColor = FocusPalette.Coral,
                        containerColor = FocusPalette.CoralContainer,
                        borderColor = FocusPalette.CoralBorder,
                        onClick = { viewModel.removeBlockedDomain(entry.domainName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyAndStrictTab(viewModel: BlockingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var keywordInput by remember { mutableStateOf("") }
    var allowedSiteInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Productive (Study) Mode",
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
        }

        items(BlockingViewModel.PM_FEATURES, key = { it.first }) { (id, label) ->
            val enabled = state.featureMap[id]?.isEnabled == true
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                    )
                    NocturnalSwitch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleFeature(id, label, it) },
                        accentColor = FocusPalette.Mint,
                    )
                }
            }
        }

        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Allowed Study Keywords (${state.allowedKeywords.size})",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        placeholder = "Keyword (e.g. physics, neet)",
                        accentColor = FocusPalette.Mint,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPillBadge(
                        text = "Add",
                        accentColor = FocusPalette.SilkAlabasterInk,
                        containerColor = FocusPalette.SilkAlabaster,
                        borderColor = FocusPalette.SilkAlabaster,
                        onClick = {
                            viewModel.addAllowedKeyword(keywordInput)
                            keywordInput = ""
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                state.allowedKeywords.forEach { kw ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(kw.keyWord, color = FocusPalette.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { viewModel.removeAllowedKeyword(kw.keyWord) }) {
                            Text("Remove", color = FocusPalette.Coral)
                        }
                    }
                }
            }
        }

        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Allowed Study Websites (${state.allowedWebsites.size})",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusTextField(
                        value = allowedSiteInput,
                        onValueChange = { allowedSiteInput = it },
                        placeholder = "Domain (e.g. khanacademy.org)",
                        accentColor = FocusPalette.Mint,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPillBadge(
                        text = "Allow",
                        accentColor = FocusPalette.SilkAlabasterInk,
                        containerColor = FocusPalette.SilkAlabaster,
                        borderColor = FocusPalette.SilkAlabaster,
                        onClick = {
                            viewModel.addAllowedWebsite(allowedSiteInput)
                            allowedSiteInput = ""
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                state.allowedWebsites.forEach { site ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(site.domainName, color = FocusPalette.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { viewModel.removeAllowedWebsite(site.domainName) }) {
                            Text("Remove", color = FocusPalette.Coral)
                        }
                    }
                }
            }
        }

        item {
            var channelSearch by remember { mutableStateOf("") }
            var siteSearch by remember { mutableStateOf("") }
            var confirmingChannel by remember { mutableStateOf<com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity?>(null) }
            var confirmTypedText by remember { mutableStateOf("") }

            val filteredChannels = remember(state.channelMetaList, channelSearch) {
                val q = channelSearch.trim()
                if (q.isEmpty()) state.channelMetaList.take(25)
                else state.channelMetaList.filter {
                    it.keyWord.contains(q, true) || it.channelHandle.contains(q, true)
                }.take(25)
            }
            val filteredSites = remember(state.websiteMetaList, siteSearch) {
                val q = siteSearch.trim()
                if (q.isEmpty()) state.websiteMetaList.take(25)
                else state.websiteMetaList.filter { it.domainName.contains(q, true) }.take(25)
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "YouTube Channel Browser (${state.channelMetaList.size})",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FocusTextField(
                        value = channelSearch,
                        onValueChange = { channelSearch = it },
                        placeholder = "Search channels or @handles...",
                        accentColor = FocusPalette.Mint,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    filteredChannels.forEach { ch ->
                        val isProd = ch.isProductive == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(ch.keyWord, color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                if (ch.channelHandle.isNotBlank()) {
                                    Text(ch.channelHandle, color = FocusPalette.TextMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            StatusPillBadge(
                                text = if (isProd) "Productive ✓" else if (ch.isProductive == false) "Distracting" else "Neutral",
                                accentColor = if (isProd) FocusPalette.Mint else if (ch.isProductive == false) FocusPalette.Coral else FocusPalette.TextSecondary,
                                containerColor = if (isProd) FocusPalette.MintContainer else if (ch.isProductive == false) FocusPalette.CoralContainer else FocusPalette.ElevatedSurface,
                                borderColor = if (isProd) FocusPalette.MintBorder else if (ch.isProductive == false) FocusPalette.CoralBorder else FocusPalette.BorderHairline,
                                onClick = {
                                    if (!isProd && ch.isProductive == false) {
                                        confirmingChannel = ch
                                        confirmTypedText = ""
                                    } else {
                                        viewModel.setChannelProductive(ch, !isProd)
                                    }
                                },
                            )
                        }
                    }
                }

                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Seeded Websites Browser (${state.websiteMetaList.size})",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FocusTextField(
                        value = siteSearch,
                        onValueChange = { siteSearch = it },
                        placeholder = "Search domains (e.g. coursera, khan)...",
                        accentColor = FocusPalette.Cyan,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    filteredSites.forEach { site ->
                        val isAllowed = state.allowedWebsites.any { it.domainName == site.domainName }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(site.domainName, color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(site.category.orEmpty(), color = FocusPalette.TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                            StatusPillBadge(
                                text = if (isAllowed) "Study Allowed" else "Allow Study",
                                accentColor = if (isAllowed) FocusPalette.Mint else FocusPalette.Indigo,
                                containerColor = if (isAllowed) FocusPalette.MintContainer else FocusPalette.IndigoContainer,
                                borderColor = if (isAllowed) FocusPalette.MintBorder else FocusPalette.IndigoBorder,
                                onClick = {
                                    if (isAllowed) viewModel.removeAllowedWebsite(site.domainName)
                                    else viewModel.addAllowedWebsite(site.domainName)
                                },
                            )
                        }
                    }
                }
            }

            confirmingChannel?.let { targetCh ->
                val expectedPhrase = targetCh.keyWord.take(18)
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmingChannel = null },
                    containerColor = FocusPalette.CardSurface,
                    titleContentColor = FocusPalette.TextPrimary,
                    textContentColor = FocusPalette.TextSecondary,
                    title = { Text("Allow distracting channel?") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Type \"$expectedPhrase\" to allow ${targetCh.keyWord} in Study Mode:")
                            OutlinedTextField(
                                value = confirmTypedText,
                                onValueChange = { confirmTypedText = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = confirmTypedText.trim().equals(expectedPhrase, ignoreCase = true),
                            onClick = {
                                viewModel.setChannelProductive(targetCh, true)
                                confirmingChannel = null
                            },
                        ) {
                            Text("Allow", color = FocusPalette.Mint)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmingChannel = null }) {
                            Text("Cancel", color = FocusPalette.TextSecondary)
                        }
                    },
                )
            }
        }

        item {
            Text(
                text = "Strict Protections",
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
        }

        items(BlockingViewModel.STRICT_FEATURES, key = { it.first }) { (id, label) ->
            val enabled = state.featureMap[id]?.isEnabled == true
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                    )
                    NocturnalSwitch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleFeature(id, label, it) },
                        accentColor = FocusPalette.Indigo,
                    )
                }
            }
        }

        item {
            SilkAlabasterButton(
                text = if (state.isDeviceAdminEnabled) {
                    "Device Admin Active (Uninstall Protection)"
                } else {
                    "Activate Device Admin for Uninstall Protection"
                },
                onClick = {
                    runCatching {
                        context.startActivity(viewModel.deviceAdminIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
        }
    }
}

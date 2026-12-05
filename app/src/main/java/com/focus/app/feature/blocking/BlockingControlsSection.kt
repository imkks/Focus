package com.focus.app.feature.blocking

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Shield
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
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@Composable
fun BlocksHostScreen(
    modifier: Modifier = Modifier,
    blockingViewModel: BlockingViewModel = hiltViewModel(),
) {
    var subTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val subTabs = listOf("App Limits", "Shorts & Web", "Study Mode")
    val blockingState by blockingViewModel.uiState.collectAsStateWithLifecycle()
    val activeShieldCount = blockingState.featureMap.values.count { it.isEnabled }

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
                Text(
                    text = "Blocks",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineLarge,
                )

                StatusPillBadge(
                    text = "$activeShieldCount active",
                    accentColor = FocusPalette.Mint,
                    containerColor = FocusPalette.MintContainer,
                    borderColor = FocusPalette.MintBorder,
                    showDot = true,
                )
            }

            BentoCard(
                containerColor = FocusPalette.IndigoContainer.copy(alpha = 0.55f),
                borderColor = FocusPalette.IndigoBorder,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = FocusPalette.Indigo,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "These blocks stay active even when you are not in a focus session.",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            SegmentedPillTabs(
                options = subTabs,
                selectedIndex = subTabIndex,
                onSelect = { subTabIndex = it },
                activeColor = FocusPalette.SilkAlabaster,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        when (subTabIndex) {
            0 -> LimitsScreen(modifier = Modifier.fillMaxSize())
            1 -> ShortsAndWebTab(viewModel = blockingViewModel)
            else -> StudyAndStrictTab(viewModel = blockingViewModel)
        }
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
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Shorts & Reels Blocker",
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
        }

        items(BlockingViewModel.SHORTS_FEATURES, key = { it.first }) { (id, label) ->
            val fs = state.featureMap[id]
            val enabled = fs?.isEnabled == true
            val diff = AppLimitDifficulty.fromRaw(fs?.difficultyLevel)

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
                    )
                    NocturnalSwitch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleFeature(id, label, it, diff) },
                        accentColor = if (diff == AppLimitDifficulty.NORMAL) FocusPalette.Mint else FocusPalette.Gold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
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
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        placeholder = { Text("Add domain (e.g. reddit.com)", color = FocusPalette.TextMuted) },
                        singleLine = true,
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
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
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
                    OutlinedTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        placeholder = { Text("Keyword (e.g. physics, neet)", color = FocusPalette.TextMuted) },
                        singleLine = true,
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
                state.allowedKeywords.take(10).forEach { kw ->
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
                    OutlinedTextField(
                        value = allowedSiteInput,
                        onValueChange = { allowedSiteInput = it },
                        placeholder = { Text("Domain (e.g. khanacademy.org)", color = FocusPalette.TextMuted) },
                        singleLine = true,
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
                state.allowedWebsites.take(10).forEach { site ->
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

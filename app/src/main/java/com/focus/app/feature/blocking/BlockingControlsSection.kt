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
import com.focus.app.ui.components.SegmentedPillTabs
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Short-Form Video Blockers", style = MaterialTheme.typography.titleMedium)
        }

        items(BlockingViewModel.SHORTS_FEATURES, key = { it.first }) { (id, label) ->
            val fs = state.featureMap[id]
            val enabled = fs?.isEnabled == true
            val diff = AppLimitDifficulty.fromRaw(fs?.difficultyLevel)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = enabled,
                            onCheckedChange = { viewModel.toggleFeature(id, label, it, diff) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLimitDifficulty.entries.forEach { d ->
                            FilterChip(
                                selected = diff == d,
                                onClick = { viewModel.setFeatureDifficulty(id, label, d) },
                                label = { Text(if (d == AppLimitDifficulty.NORMAL) "Strict (1st)" else "Easy (On Scroll)") },
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Website Blocker (8 Browsers)", style = MaterialTheme.typography.titleMedium)
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Block Adult Websites", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.websiteConfigs["adult"] == true,
                            onCheckedChange = { viewModel.toggleWebsiteConfig("adult", it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Block Distracting Seed Websites", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.websiteConfigs["distracting"] == true,
                            onCheckedChange = { viewModel.toggleWebsiteConfig("distracting", it) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = domainInput,
                            onValueChange = { domainInput = it },
                            label = { Text("Add domain (e.g. reddit.com)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.addBlockedDomain(domainInput)
                                domainInput = ""
                            },
                        ) {
                            Text("Block")
                        }
                    }
                }
            }
        }

        items(state.blockedDomains, key = { it.domainName }) { entry ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(entry.domainName, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { viewModel.removeBlockedDomain(entry.domainName) }) {
                        Text("Remove")
                    }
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Productive (Study) Mode", style = MaterialTheme.typography.titleMedium)
        }

        items(BlockingViewModel.PM_FEATURES, key = { it.first }) { (id, label) ->
            val enabled = state.featureMap[id]?.isEnabled == true
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleFeature(id, label, it) },
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Allowed Study Keywords (${state.allowedKeywords.size})", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            label = { Text("Keyword (e.g. physics, neet)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.addAllowedKeyword(keywordInput)
                                keywordInput = ""
                            },
                        ) {
                            Text("Add")
                        }
                    }
                    state.allowedKeywords.take(10).forEach { kw ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(kw.keyWord, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.removeAllowedKeyword(kw.keyWord) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Allowed Study Websites (${state.allowedWebsites.size})", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = allowedSiteInput,
                            onValueChange = { allowedSiteInput = it },
                            label = { Text("Domain (e.g. khanacademy.org)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.addAllowedWebsite(allowedSiteInput)
                                allowedSiteInput = ""
                            },
                        ) {
                            Text("Allow")
                        }
                    }
                    state.allowedWebsites.take(10).forEach { site ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(site.domainName, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.removeAllowedWebsite(site.domainName) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Anti-Bypass & Strict Protections", style = MaterialTheme.typography.titleMedium)
        }

        items(BlockingViewModel.STRICT_FEATURES, key = { it.first }) { (id, label) ->
            val enabled = state.featureMap[id]?.isEnabled == true
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleFeature(id, label, it) },
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(viewModel.deviceAdminIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (state.isDeviceAdminEnabled) {
                        "Device Admin Active (Uninstall Protection)"
                    } else {
                        "Activate Device Admin for Uninstall Protection"
                    },
                )
            }
        }
    }
}

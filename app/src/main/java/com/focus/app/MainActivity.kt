package com.focus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.monitor.ProxyLauncherManager
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.home.HomeScreen
import com.focus.app.feature.limits.LimitsScreen
import com.focus.app.feature.permissions.PermissionsScreen
import com.focus.app.feature.usage.UsageScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single-activity Compose shell hosting the 5 core sections of Focus.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var proxyLauncherManager: ProxyLauncherManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                FocusShellApp(permissionManager = permissionManager)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        proxyLauncherManager.syncProxyLauncherEnabledState()
    }
}

private enum class FocusTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    USAGE("Usage", Icons.Default.BarChart),
    BLOCKS("Blocks", Icons.Default.Block),
    FOCUS("Focus", Icons.Default.Timer),
    MORE("More", Icons.Default.MoreHoriz),
}

private data class MilestoneSummary(
    val code: String,
    val title: String,
    val scope: String,
)

private val MILESTONES = listOf(
    MilestoneSummary("M0", "Scaffold & Seed Data", "Done — Offline Room/Hilt/Compose shell + bundled seed datasets"),
    MilestoneSummary("M1", "Permissions, Usage & Categories", "Active — UsageEvents 3-event pairing, Unlocks, Categories, Impact Banner"),
    MilestoneSummary("M2", "Monitor, Limits & Doom-Scroll", "Next — 900ms service loop, App Limits, Emergency Use, Proxy Launcher"),
    MilestoneSummary("M3", "Accessibility Blockers", "Shorts/Reels, 8-Browser Website Blocker, YT/Browser Study Mode, Anti-Bypass"),
    MilestoneSummary("M4", "Focus Timer, Pomodoro & Schedules", "Net focus calculator, Pomodoro alarms, C68 schedules, Focus Music"),
    MilestoneSummary("M5", "Goals, Streaks, Icons & AI Coach", "5m/30m streak engine, 28 launcher aliases, Study Stamps, Rega DB"),
    MilestoneSummary("M6", "Batching, Widgets & Backup", "NotificationListener 6-tier tagger, 9 Widgets, Onboarding, Local ZIP/JSON"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusShellApp(permissionManager: PermissionManager) {
    var selectedTab by rememberSaveable { mutableStateOf(FocusTab.HOME) }
    var showPermissions by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (showPermissions) "Focus — Permissions" else "Focus — ${selectedTab.label}")
                },
            )
        },
        bottomBar = {
            if (!showPermissions) {
                NavigationBar {
                    FocusTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        if (showPermissions) {
            PermissionsScreen(
                permissionManager = permissionManager,
                onBack = { showPermissions = false },
                modifier = contentModifier,
            )
        } else {
            when (selectedTab) {
                FocusTab.HOME -> HomeScreen(
                    onOpenPermissions = { showPermissions = true },
                    onOpenUsage = { selectedTab = FocusTab.USAGE },
                    modifier = contentModifier,
                )
                FocusTab.USAGE -> UsageScreen(modifier = contentModifier)
                FocusTab.BLOCKS -> LimitsScreen(modifier = contentModifier)
                FocusTab.FOCUS, FocusTab.MORE -> TabPlaceholderContent(
                    tab = selectedTab,
                    modifier = contentModifier.padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TabPlaceholderContent(tab: FocusTab, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = when (tab) {
                            FocusTab.HOME -> "Local-First Daily Loop"
                            FocusTab.USAGE -> "Screen Time, Unlocks & Categories"
                            FocusTab.BLOCKS -> "Limits, Shorts, Websites & Study Mode"
                            FocusTab.FOCUS -> "Timer, Pomodoro, Schedules & Music"
                            FocusTab.MORE -> "Streaks, Stamps, Coach, Inbox & Backup"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "All single-user features unlocked (no paywalls, no auth, offline-only). " +
                            "Poll interval: ${FocusDefaults.CHECK_APP_INTERVAL_MS}ms · " +
                            "Default limit: ${FocusDefaults.DEFAULT_APP_LIMIT_MINS}m · " +
                            "Streak min: ${FocusDefaults.STREAK_MIN_SESSION_MS / 60_000}m.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        items(MILESTONES, key = { it.code }) { milestone ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "${milestone.code} — ${milestone.title}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = milestone.scope,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

package com.focus.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.ProxyLauncherManager
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.blocking.BlocksHostScreen
import com.focus.app.feature.focus.FocusHostScreen
import com.focus.app.feature.home.HomeScreen
import com.focus.app.feature.onboarding.OnboardingFlowScreen
import com.focus.app.feature.permissions.PermissionsScreen
import com.focus.app.feature.settings.SettingsScreen
import com.focus.app.feature.tools.NotificationInboxScreen
import com.focus.app.feature.usage.ProgressHostScreen
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single-activity Compose shell hosting the 4 Regain-cloned tabs and modal overlays.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var permissionGrantWatcher: PermissionGrantWatcher

    @Inject
    lateinit var proxyLauncherManager: ProxyLauncherManager

    @Inject
    lateinit var monitorStateHolder: MonitorStateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusTheme {
                FocusShellApp(
                    permissionManager = permissionManager,
                    permissionGrantWatcher = permissionGrantWatcher,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        proxyLauncherManager.syncProxyLauncherEnabledState()
        if (permissionManager.hasUsageStatsPermission() && !monitorStateHolder.isMonitorServiceRunning) {
            runCatching { FocusMonitorService.start(this) }
        }
    }
}

private enum class FocusTab(
    val label: String,
    val icon: ImageVector,
    val activePillColor: Color,
) {
    HOME("Home", Icons.Rounded.Home, FocusPalette.Mint),
    PLANNER("Planner", Icons.Rounded.CalendarToday, FocusPalette.Indigo),
    BLOCKS("Blocks", Icons.Rounded.Shield, FocusPalette.Mint),
    PROGRESS("Progress", Icons.Rounded.BarChart, FocusPalette.Cyan),
}

@Composable
private fun FocusShellApp(
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher,
) {
    val context = LocalContext.current
    val uiPrefs = remember { context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE) }
    var selectedTab by rememberSaveable { mutableStateOf(FocusTab.HOME) }
    var showOnboarding by rememberSaveable {
        mutableStateOf(!uiPrefs.getBoolean("onboarding_completed", false))
    }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showInbox by rememberSaveable { mutableStateOf(false) }
    var plannerInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    var progressInitialSubTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = FocusPalette.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!showOnboarding && !showPermissions && !showSettings && !showInbox) {
                NocturnalBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                )
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when {
            showOnboarding -> {
                OnboardingFlowScreen(
                    permissionManager = permissionManager,
                    permissionGrantWatcher = permissionGrantWatcher,
                    onCompleted = { showOnboarding = false },
                    modifier = contentModifier,
                )
            }
            showPermissions -> {
                PermissionsScreen(
                    permissionManager = permissionManager,
                    permissionGrantWatcher = permissionGrantWatcher,
                    onBack = {
                        uiPrefs.edit().putBoolean("onboarding_completed", true).apply()
                        showPermissions = false
                    },
                    modifier = contentModifier,
                )
            }
            showSettings -> {
                SettingsScreen(
                    permissionManager = permissionManager,
                    onBack = { showSettings = false },
                    onOpenPermissions = {
                        showSettings = false
                        showPermissions = true
                    },
                    onRerunOnboarding = {
                        showSettings = false
                        showOnboarding = true
                    },
                    modifier = contentModifier,
                )
            }
            showInbox -> {
                NotificationInboxScreen(
                    onBack = { showInbox = false },
                    onManageBlocks = {
                        showInbox = false
                        selectedTab = FocusTab.BLOCKS
                    },
                    modifier = contentModifier,
                )
            }
            else -> {
                when (selectedTab) {
                    FocusTab.HOME -> HomeScreen(
                        onOpenPermissions = { showSettings = true },
                        onOpenInbox = { showInbox = true },
                        onOpenUsage = {
                            progressInitialSubTab = 0
                            selectedTab = FocusTab.PROGRESS
                        },
                        onStartFocus = {
                            plannerInitialSubTab = 1
                            selectedTab = FocusTab.PLANNER
                        },
                        onOpenStreaks = {
                            progressInitialSubTab = 1
                            selectedTab = FocusTab.PROGRESS
                        },
                        modifier = contentModifier,
                    )
                    FocusTab.PLANNER -> FocusHostScreen(
                        initialSubTab = plannerInitialSubTab,
                        modifier = contentModifier,
                    )
                    FocusTab.BLOCKS -> BlocksHostScreen(
                        modifier = contentModifier,
                    )
                    FocusTab.PROGRESS -> ProgressHostScreen(
                        initialSubTab = progressInitialSubTab,
                        onOpenPermissions = { showSettings = true },
                        onOpenInbox = { showInbox = true },
                        modifier = contentModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun NocturnalBottomBar(
    selectedTab: FocusTab,
    onSelectTab: (FocusTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FocusPalette.Canvas)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = FocusPalette.BorderHairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val pillColor = tab.activePillColor
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (selected) {
                                    Modifier
                                        .shadow(
                                            elevation = 12.dp,
                                            shape = RoundedCornerShape(999.dp),
                                            ambientColor = pillColor,
                                            spotColor = pillColor,
                                        )
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(pillColor)
                                } else {
                                    Modifier.clip(RoundedCornerShape(999.dp))
                                },
                            )
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = tab.label,
                        color = if (selected) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

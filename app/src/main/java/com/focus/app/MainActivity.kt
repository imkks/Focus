package com.focus.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.focus.FocusRepository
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
 * Single-activity Compose shell hosting the 4 calm obsidian tabs and modal overlays.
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

    @Inject
    lateinit var focusRepository: FocusRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusTheme {
                FocusShellApp(
                    permissionManager = permissionManager,
                    permissionGrantWatcher = permissionGrantWatcher,
                    focusRepository = focusRepository,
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
) {
    HOME("Home", Icons.Outlined.Home),
    PLANNER("Planner", Icons.Outlined.CalendarToday),
    BLOCKS("Blocks", Icons.Outlined.Shield),
    PROGRESS("Progress", Icons.Outlined.AutoGraph),
}

@Composable
private fun FocusShellApp(
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher,
    focusRepository: FocusRepository,
) {
    val context = LocalContext.current
    val uiPrefs = remember { context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE) }
    val activeSession by focusRepository.observeActiveSession().collectAsStateWithLifecycle(initialValue = null)
    var selectedTab by rememberSaveable { mutableStateOf(FocusTab.HOME) }
    var showOnboarding by rememberSaveable {
        mutableStateOf(!uiPrefs.getBoolean("onboarding_completed", false))
    }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showInbox by rememberSaveable { mutableStateOf(false) }
    var plannerInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    var progressInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    var quickStartRequestId by rememberSaveable { mutableIntStateOf(0) }
    var pendingScheduleStartId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingOverrideDurationMs by rememberSaveable { mutableStateOf<Long?>(null) }

    val isFocusSanctuaryFullscreen = activeSession != null && !showOnboarding && !showPermissions && !showSettings && !showInbox

    Scaffold(
        containerColor = FocusPalette.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!showOnboarding && !showPermissions && !showSettings && !showInbox && !isFocusSanctuaryFullscreen) {
                CalmObsidianBottomBar(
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
            isFocusSanctuaryFullscreen -> {
                FocusHostScreen(
                    permissionManager = permissionManager,
                    permissionGrantWatcher = permissionGrantWatcher,
                    initialSubTab = 1,
                    autoStartToken = quickStartRequestId,
                    modifier = contentModifier,
                )
            }
            else -> {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(200),
                    label = "tabCrossfade",
                ) { tab ->
                    when (tab) {
                        FocusTab.HOME -> HomeScreen(
                            onOpenPermissions = { showSettings = true },
                            onOpenInbox = { showInbox = true },
                            onOpenUsage = {
                                progressInitialSubTab = 0
                                selectedTab = FocusTab.PROGRESS
                            },
                            onStartFocus = { overrideDurationMs ->
                                plannerInitialSubTab = 1
                                pendingScheduleStartId = null
                                pendingOverrideDurationMs = overrideDurationMs
                                quickStartRequestId += 1
                                selectedTab = FocusTab.PLANNER
                            },
                            onStartSchedule = { scheduleId ->
                                plannerInitialSubTab = 0
                                pendingScheduleStartId = scheduleId
                                pendingOverrideDurationMs = null
                                quickStartRequestId += 1
                                selectedTab = FocusTab.PLANNER
                            },
                            onOpenPlanner = {
                                plannerInitialSubTab = 0
                                selectedTab = FocusTab.PLANNER
                            },
                            onOpenStreaks = {
                                progressInitialSubTab = 1
                                selectedTab = FocusTab.PROGRESS
                            },
                            modifier = contentModifier,
                        )
                        FocusTab.PLANNER -> FocusHostScreen(
                            permissionManager = permissionManager,
                            permissionGrantWatcher = permissionGrantWatcher,
                            initialSubTab = plannerInitialSubTab,
                            autoStartToken = quickStartRequestId,
                            autoStartScheduleId = pendingScheduleStartId,
                            autoStartOverrideDurationMs = pendingOverrideDurationMs,
                            onConsumedScheduleStart = {
                                pendingScheduleStartId = null
                                pendingOverrideDurationMs = null
                            },
                            modifier = contentModifier,
                        )
                        FocusTab.BLOCKS -> BlocksHostScreen(
                            modifier = contentModifier,
                        )
                        FocusTab.PROGRESS -> ProgressHostScreen(
                            initialSubTab = progressInitialSubTab,
                            onOpenPermissions = { showSettings = true },
                            onOpenInbox = { showInbox = true },
                            onOpenPlanner = {
                                plannerInitialSubTab = 0
                                selectedTab = FocusTab.PLANNER
                            },
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}

/**
 * V2 Ultra-Minimal Docked Obsidian Navigation Bar (zero neon glowing blobs).
 * Active tab renders in Warm Alabaster #F3F5F8 with a subtle 4dp Sage dot beneath.
 */
@Composable
private fun CalmObsidianBottomBar(
    selectedTab: FocusTab,
    onSelectTab: (FocusTab) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FocusPalette.NavBarSurface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = FocusPalette.BorderSubtle, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val tint by animateColorAsState(
                    targetValue = if (selected) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                    animationSpec = tween(180),
                    label = "navTint",
                )

                Column(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (selected) FocusPalette.Mint else Color.Transparent),
                    )
                }
            }
        }
    }
}

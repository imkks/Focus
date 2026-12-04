package com.focus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Timer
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
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.ProxyLauncherManager
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.blocking.BlocksHostScreen
import com.focus.app.feature.focus.FocusHostScreen
import com.focus.app.feature.growth.GrowthHostScreen
import com.focus.app.feature.home.HomeScreen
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

    @Inject
    lateinit var monitorStateHolder: MonitorStateHolder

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
        if (permissionManager.hasUsageStatsPermission() && !monitorStateHolder.isMonitorServiceRunning) {
            runCatching { FocusMonitorService.start(this) }
        }
    }
}

private enum class FocusTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    USAGE("Usage", Icons.Default.BarChart),
    BLOCKS("Blocks", Icons.Default.Block),
    FOCUS("Focus", Icons.Default.Timer),
    MORE("More", Icons.Default.MoreHoriz),
}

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
                FocusTab.BLOCKS -> BlocksHostScreen(modifier = contentModifier)
                FocusTab.FOCUS -> FocusHostScreen(modifier = contentModifier)
                FocusTab.MORE -> GrowthHostScreen(modifier = contentModifier)
            }
        }
    }
}

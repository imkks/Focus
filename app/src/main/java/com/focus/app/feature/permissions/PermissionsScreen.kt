package com.focus.app.feature.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focus.app.core.permissions.PermissionManager

private data class PermissionRowItem(
    val title: String,
    val description: String,
    val granted: Boolean,
    val onOpen: () -> Unit,
)

@Composable
fun PermissionsScreen(
    permissionManager: PermissionManager,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(permissionManager.getSnapshot()) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = permissionManager.getSnapshot()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = permissionManager.getSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launch(intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    val rows = listOf(
        PermissionRowItem(
            title = "Usage Access (Required)",
            description = "Reads foreground app events via UsageStatsManager.",
            granted = snapshot.usageAccess,
            onOpen = { launch(permissionManager.usageAccessIntent()) },
        ),
        PermissionRowItem(
            title = "Display Over Other Apps",
            description = "Shows app-limit, reality-check, and focus overlays.",
            granted = snapshot.overlay,
            onOpen = { launch(permissionManager.overlayIntent()) },
        ),
        PermissionRowItem(
            title = "Accessibility Service",
            description = "Detects Shorts/Reels, website URLs, YouTube study mode, and bypass attempts.",
            granted = snapshot.accessibility,
            onOpen = { launch(permissionManager.accessibilityIntent()) },
        ),
        PermissionRowItem(
            title = "Notification Access",
            description = "Batches distracting notifications and suppresses them during focus.",
            granted = snapshot.notificationListener,
            onOpen = { launch(permissionManager.notificationListenerIntent()) },
        ),
        PermissionRowItem(
            title = "Post Notifications",
            description = "Required for focus timer, batched digests, and monitor service.",
            granted = snapshot.postNotifications,
            onOpen = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launch(permissionManager.appNotificationsIntent())
                }
            },
        ),
        PermissionRowItem(
            title = "Alarms & Reminders",
            description = "Schedules exact Pomodoro transitions and Zen schedules.",
            granted = snapshot.exactAlarms,
            onOpen = { launch(permissionManager.exactAlarmIntent()) },
        ),
        PermissionRowItem(
            title = "Unrestricted Battery",
            description = "Prevents OEM background killers from stopping usage & limit monitoring.",
            granted = snapshot.batteryOptimizationIgnored,
            onOpen = { launch(permissionManager.batteryOptimizationIntent()) },
        ),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Permissions (${snapshot.grantedCount}/${snapshot.totalCount})",
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedButton(onClick = onBack) {
                Text("Done")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rows, key = { it.title }) { row ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(row.title, style = MaterialTheme.typography.titleSmall)
                            Text(row.description, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = if (row.granted) "Granted" else "Not granted",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (row.granted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                        }
                        Button(onClick = row.onOpen) {
                            Text(if (row.granted) "Settings" else "Grant")
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("OEM Autostart / Background", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Opens Xiaomi, Oppo, Realme, Vivo, Huawei, OnePlus, or Asus startup settings.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        OutlinedButton(onClick = { launch(permissionManager.resolveOemAutostartIntent()) }) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }
}

package com.focus.app.feature.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.focus.FocusThemeCatalog
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.tools.BackupRestoreSection
import com.focus.app.feature.tools.OnboardingExamSection
import com.focus.app.feature.tools.ToolsViewModel
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.BotanicalRingEmblem
import com.focus.app.ui.components.NocturnalSwitch
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    permissionManager: PermissionManager,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onRerunOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    toolsViewModel: ToolsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val toolsState by toolsViewModel.uiState.collectAsStateWithLifecycle()
    val uiPrefs = remember { context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE) }

    var displayName by remember {
        mutableStateOf(uiPrefs.getString("user_display_name", "Focused Learner").orEmpty())
    }
    var selectedThemeId by remember {
        mutableStateOf(uiPrefs.getString("selected_sanctuary_theme", FocusThemeCatalog.DEFAULT_THEME_ID) ?: FocusThemeCatalog.DEFAULT_THEME_ID)
    }
    var streakRemindersEnabled by remember {
        mutableStateOf(uiPrefs.getBoolean("streak_reminders_enabled", true))
    }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showExamDialog by remember { mutableStateOf(false) }
    var permSnapshot by remember { mutableStateOf(permissionManager.getSnapshot()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permSnapshot = permissionManager.getSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.clickable(onClick = onBack),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBackIosNew,
                    contentDescription = "Back",
                    tint = FocusPalette.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Profile & Settings",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }

            StatusPillBadge(
                text = "100% Offline",
                accentColor = FocusPalette.Mint,
                containerColor = FocusPalette.MintContainer,
                borderColor = FocusPalette.MintBorder,
                showDot = true,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Profile & Exam Identity Card
            item {
                val examName = toolsState.selectedExamStory?.exam?.name ?: "Deep Study"
                BentoCard(
                    contentPadding = PaddingValues(18.dp),
                    ambientGlowColor = FocusPalette.Mint,
                    ambientGlowAlignment = Alignment.TopStart,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BotanicalRingEmblem(size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName.ifBlank { "Focused Learner" },
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Target: $examName",
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it
                            uiPrefs.edit().putString("user_display_name", it).apply()
                        },
                        label = { Text("Display Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FocusPalette.Mint,
                            unfocusedBorderColor = FocusPalette.BorderHairline,
                            focusedTextColor = FocusPalette.TextPrimary,
                            unfocusedTextColor = FocusPalette.TextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge(
                            text = "Change Exam",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                            onClick = { showExamDialog = true },
                        )
                        StatusPillBadge(
                            text = "Re-run Onboarding",
                            accentColor = FocusPalette.Indigo,
                            containerColor = FocusPalette.IndigoContainer,
                            borderColor = FocusPalette.IndigoBorder,
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = onRerunOnboarding,
                        )
                    }
                }
            }

            // 2. Permissions & Play Store Disclosures
            item {
                BentoCard(
                    contentPadding = PaddingValues(16.dp),
                    onClick = onOpenPermissions,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = FocusPalette.Mint)
                            Column {
                                Text(
                                    text = "On-Device Shields & Permissions",
                                    color = FocusPalette.TextPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "${permSnapshot.grantedCount}/${permSnapshot.totalCount} active · View Play Store disclosures",
                                    color = FocusPalette.TextMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        Text("Manage", color = FocusPalette.Mint, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // 3. Preferences: Focus Theme, Notification Batching, Streak Reminders
            item {
                val activeThemeTitle = FocusThemeCatalog.findById(selectedThemeId).title
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Preferences",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showThemeDialog = true }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FocusPalette.Gold)
                            Column {
                                Text("Focus Sanctuary Theme", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text(activeThemeTitle, color = FocusPalette.Gold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Change", color = FocusPalette.Cyan, style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = FocusPalette.Indigo)
                            Column {
                                Text("Notification Batching", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text("Hold distracting alerts for digest slots", color = FocusPalette.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        NocturnalSwitch(
                            checked = toolsState.nbEnabled,
                            onCheckedChange = toolsViewModel::setNotificationBatchingEnabled,
                            accentColor = FocusPalette.Indigo,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = FocusPalette.Mint)
                            Column {
                                Text("Evening Streak Reminders", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text("Local alert after 6 PM if focus < 5m", color = FocusPalette.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        NocturnalSwitch(
                            checked = streakRemindersEnabled,
                            onCheckedChange = { enabled ->
                                streakRemindersEnabled = enabled
                                uiPrefs.edit().putBoolean("streak_reminders_enabled", enabled).apply()
                            },
                            accentColor = FocusPalette.Mint,
                        )
                    }
                }
            }

            // 4. Local Backup & Privacy Policy
            item {
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showBackupDialog = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = FocusPalette.Cyan)
                            Column {
                                Text("Local Backup & Restore", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text("Export or import JSON snapshots on-device", color = FocusPalette.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Open", color = FocusPalette.Cyan, style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPrivacyDialog = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = FocusPalette.Mint)
                            Column {
                                Text("Privacy Policy & Data Safety", color = FocusPalette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
                                Text("Zero INTERNET permission · 100% offline", color = FocusPalette.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Read", color = FocusPalette.Mint, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Focus Sanctuary Themes") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FocusThemeCatalog.allThemes.forEach { theme ->
                        val selected = theme.id == selectedThemeId
                        StatusPillBadge(
                            text = theme.title,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Mint else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                            onClick = {
                                selectedThemeId = theme.id
                                uiPrefs.edit().putString("selected_sanctuary_theme", theme.id).apply()
                                showThemeDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    if (showExamDialog) {
        AlertDialog(
            onDismissRequest = { showExamDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            title = { Text("Study Profile & Target Exam") },
            text = {
                Box(modifier = Modifier.height(360.dp)) {
                    OnboardingExamSection(uiState = toolsState, viewModel = toolsViewModel)
                }
            },
            confirmButton = {
                TextButton(onClick = { showExamDialog = false }) {
                    Text("Done", color = FocusPalette.Mint)
                }
            },
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            text = {
                Box(modifier = Modifier.height(280.dp)) {
                    BackupRestoreSection(uiState = toolsState, viewModel = toolsViewModel)
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("On-Device Privacy Policy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• No Data Collection or Sharing: Focus has no INTERNET permission. Usage stats, focus sessions, study stamps, and notification digests remain exclusively on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "• Accessibility API Disclosure: Used solely to inspect active package names, browser URL bars, and Shorts/Reels/YouTube UI nodes for user-enabled blocking.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "• Notification Access Disclosure: Held notifications are auto-purged locally after 48 hours and never transmitted.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                SilkAlabasterButton(
                    text = "Understood",
                    onClick = { showPrivacyDialog = false },
                )
            },
        )
    }
}

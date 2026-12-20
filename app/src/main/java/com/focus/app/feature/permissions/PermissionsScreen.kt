package com.focus.app.feature.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.permissions.GuidedPermissionType
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.tools.ToolsViewModel
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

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
    permissionGrantWatcher: PermissionGrantWatcher? = null,
    toolsViewModel: ToolsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val toolsState by toolsViewModel.uiState.collectAsStateWithLifecycle()
    var snapshot by remember { mutableStateOf(permissionManager.getSnapshot()) }
    var selectedGoalHours by rememberSaveable { mutableIntStateOf(6) }
    var pendingDisclosure by remember { mutableStateOf<ProminentDisclosureType?>(null) }
    val justGranted = permissionGrantWatcher?.lastGrantedPermission?.collectAsStateWithLifecycle()?.value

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
            title = "Usage Access",
            description = "Measures screen time & app limits locally.",
            granted = snapshot.usageAccess,
            onOpen = {
                if (snapshot.usageAccess) {
                    launch(permissionManager.usageAccessIntent())
                } else {
                    pendingDisclosure = ProminentDisclosureType.USAGE_ACCESS
                }
            },
        ),
        PermissionRowItem(
            title = "Display Over Apps",
            description = "Shows mindful breathing & limit overlays.",
            granted = snapshot.overlay,
            onOpen = {
                if (snapshot.overlay) {
                    launch(permissionManager.overlayIntent())
                } else {
                    pendingDisclosure = ProminentDisclosureType.OVERLAY
                }
            },
        ),
        PermissionRowItem(
            title = "Accessibility Shield",
            description = "Blocks Shorts/Reels, websites & bypasses.",
            granted = snapshot.accessibility,
            onOpen = {
                if (snapshot.accessibility) {
                    launch(permissionManager.accessibilityIntent())
                } else {
                    pendingDisclosure = ProminentDisclosureType.ACCESSIBILITY
                }
            },
        ),
        PermissionRowItem(
            title = "Notification Access",
            description = "Batches distracting alerts offline.",
            granted = snapshot.notificationListener,
            onOpen = {
                if (snapshot.notificationListener) {
                    launch(permissionManager.notificationListenerIntent())
                } else {
                    pendingDisclosure = ProminentDisclosureType.NOTIFICATION_LISTENER
                }
            },
        ),
        PermissionRowItem(
            title = "Post Notifications",
            description = "Powers focus timer & scheduled digests.",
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
            description = "Triggers exact Pomodoro & C68 schedules.",
            granted = snapshot.exactAlarms,
            onOpen = {
                if (permissionGrantWatcher != null) {
                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.EXACT_ALARMS)
                } else {
                    launch(permissionManager.exactAlarmIntent())
                }
            },
        ),
        PermissionRowItem(
            title = "Full-Screen Alarms",
            description = "Lets scheduled alarms wake the screen (Android 14+).",
            granted = snapshot.fullScreenIntent,
            onOpen = {
                if (permissionGrantWatcher != null) {
                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.FULL_SCREEN_INTENT)
                } else {
                    launch(permissionManager.fullScreenIntentSettingsIntent())
                }
            },
        ),
        PermissionRowItem(
            title = "Unrestricted Battery",
            description = "Keeps shields active in the background.",
            granted = snapshot.batteryOptimizationIgnored,
            onOpen = {
                if (permissionGrantWatcher != null) {
                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.BATTERY)
                } else {
                    launch(permissionManager.batteryOptimizationIntent())
                }
            },
        ),
    )

    val progressRatio = (snapshot.grantedCount.toFloat() / snapshot.totalCount.coerceAtLeast(1)).coerceIn(0.15f, 1f)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Progress Bar & Done
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FocusPalette.ElevatedSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(FocusPalette.Mint, FocusPalette.Cyan),
                                ),
                            ),
                    )
                }
                Text(
                    text = "Done",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        // 2. Rega Coach Quote Bubble
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(FocusPalette.CardSurface)
                        .border(1.5.dp, FocusPalette.Mint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    RegaMascotVector(size = 60.dp, mood = RegaMood.HAPPY)
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = FocusPalette.ElevatedSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                ) {
                    Text(
                        text = "\"Cracking your goal takes two things: studying consistently and avoiding distractions.\"",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // 2b. Target Exam Search (816 Exams)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = toolsState.examQuery,
                    onValueChange = toolsViewModel::setExamQuery,
                    placeholder = { Text("Search your exam (NEET, JEE, UPSC, CBSE...)", color = FocusPalette.TextMuted) },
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    toolsState.examResults.take(10).forEach { exam ->
                        val selected = toolsState.selectedExamStory?.exam?.id == exam.id
                        StatusPillBadge(
                            text = exam.name,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Mint else FocusPalette.CardSurface,
                            borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                            onClick = { toolsViewModel.selectExam(exam) },
                        )
                    }
                }
            }
        }

        // 3. Exam Story Odds Card
        item {
            val story = toolsState.selectedExamStory
            val examTitle = story?.exam?.name ?: "NEET"
            val appearedText = story?.appearedText?.takeIf { it.isNotBlank() } ?: "19,99,895"
            val seatsText = story?.seatsText?.takeIf { it.isNotBlank() } ?: "64,121"
            val chanceText = story?.chanceLabel?.takeIf { it.isNotBlank() } ?: "Only 3% chance"

            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appearedText,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "students appeared ($examTitle)",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = seatsText,
                            color = FocusPalette.Coral,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "Target seats",
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                StatusPillBadge(
                    text = "$chanceText — Protect every hour",
                    accentColor = FocusPalette.Gold,
                    containerColor = FocusPalette.GoldContainer,
                    borderColor = FocusPalette.GoldBorder,
                    leadingIcon = Icons.Rounded.Verified,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 4. V2 Before -> After Attention Transformation Card (zero F- shame framing)
        item {
            val reclaimedDays = selectedGoalHours * 6 + 2
            val examTitle = toolsState.selectedExamStory?.exam?.name ?: "Deep Work"
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                ambientGlowColor = FocusPalette.Mint,
                ambientGlowAlignment = Alignment.TopEnd,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BentoCard(
                        modifier = Modifier.weight(1f),
                        containerColor = FocusPalette.CoralContainer.copy(alpha = 0.55f),
                        borderColor = FocusPalette.CoralBorder,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            text = "Today · Autopilot",
                            color = FocusPalette.Coral,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "5h 40m",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Fragmented attention",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = FocusPalette.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )

                    BentoCard(
                        modifier = Modifier.weight(1f),
                        containerColor = FocusPalette.MintContainer.copy(alpha = 0.55f),
                        borderColor = FocusPalette.MintBorder,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            text = "With Focus",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${selectedGoalHours}h Daily",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Deep flow daily",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "+$reclaimedDays extra days / year for $examTitle",
                    color = FocusPalette.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // 5. Daily Study Goal Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose your daily study goal",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2, 4, 6, 8).forEach { hours ->
                        val selected = selectedGoalHours == hours
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedGoalHours = hours },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) FocusPalette.Indigo else FocusPalette.CardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) FocusPalette.Indigo else FocusPalette.BorderHairline,
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${hours}h",
                                    color = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Setup On-Device Shields Checklist
        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Setup on-device shields",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = FocusPalette.Mint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${snapshot.grantedCount} of ${snapshot.totalCount} shields granted",
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (justGranted != null) {
                    StatusPillBadge(
                        text = "${justGranted.label} enabled ✓ Returned automatically",
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        showDot = true,
                        onClick = { permissionGrantWatcher.clearLastGranted() },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = row.onOpen)
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (row.granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (row.granted) FocusPalette.Mint else FocusPalette.Gold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = row.title,
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = row.description,
                                        color = FocusPalette.TextMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (row.granted) {
                                Text(
                                    text = "Ready",
                                    color = FocusPalette.Mint,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = FocusPalette.Gold,
                                ) {
                                    Text(
                                        text = "Tap to Fix",
                                        color = FocusPalette.SilkAlabasterInk,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    // OEM Autostart row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { launch(permissionManager.resolveOemAutostartIntent()) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "OEM Autostart / Background",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Prevents Xiaomi, Oppo, Vivo & OnePlus battery kills (+ MIUI display pop-ups)",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            text = "Open",
                            color = FocusPalette.Cyan,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    val miuiNotes = com.focus.app.core.permissions.OemPermissionGuide
                        .stepsFor(GuidedPermissionType.ACCESSIBILITY)
                        .miuiExtraSteps
                    if (miuiNotes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        BentoCard(
                            containerColor = FocusPalette.GoldContainer.copy(alpha = 0.35f),
                            borderColor = FocusPalette.GoldBorder,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "MIUI Dual Permission Checklist",
                                    color = FocusPalette.Gold,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                miuiNotes.forEach { step ->
                                    Text(
                                        text = "• $step",
                                        color = FocusPalette.TextSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Continue CTA
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SilkAlabasterButton(
                text = "Continue to Home Dashboard",
                leadingIcon = Icons.Rounded.ArrowForward,
                onClick = {
                    toolsViewModel.saveExamCommitment(selectedGoalHours * 60)
                    onBack()
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val disclosure = pendingDisclosure
    if (disclosure != null) {
        ProminentDisclosureDialog(
            type = disclosure,
            onAgree = {
                pendingDisclosure = null
                if (permissionGrantWatcher != null) {
                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, disclosure.guidedType)
                } else {
                    val intent = when (disclosure.guidedType) {
                        GuidedPermissionType.USAGE_ACCESS -> permissionManager.usageAccessIntent()
                        GuidedPermissionType.OVERLAY -> permissionManager.overlayIntent()
                        GuidedPermissionType.ACCESSIBILITY -> permissionManager.accessibilityIntent()
                        GuidedPermissionType.NOTIFICATION_LISTENER -> permissionManager.notificationListenerIntent()
                        GuidedPermissionType.EXACT_ALARMS -> permissionManager.exactAlarmIntent()
                        GuidedPermissionType.BATTERY -> permissionManager.batteryOptimizationIntent()
                        GuidedPermissionType.FULL_SCREEN_INTENT -> permissionManager.fullScreenIntentSettingsIntent()
                    }
                    launch(intent)
                }
            },
            onDecline = { pendingDisclosure = null },
        )
    }
}

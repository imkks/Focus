package com.focus.app.feature.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenInbox: () -> Unit = {},
    onStartFocus: () -> Unit = {},
    onOpenStreaks: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allShieldsReady = state.permissions.usageAccess && state.permissions.overlay
    val totalUsage = state.summary.totalUsageMillis.coerceAtLeast(1L)
    val distractingFraction = (state.summary.distractingUsageMillis.toFloat() / totalUsage).coerceIn(0f, 1f)
    val productiveFraction = (state.summary.productiveUsageMillis.toFloat() / totalUsage).coerceIn(0f, 1f)
    val othersFraction = (1f - distractingFraction - productiveFraction).coerceAtLeast(0f)
    var showGoalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Top Status Bar (Profile, Shields Status, Streak Pill, Inbox Bell)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularIconPill(
                    icon = Icons.Rounded.PersonOutline,
                    contentDescription = "Profile & Permissions",
                    onClick = onOpenPermissions,
                )

                StatusPillBadge(
                    text = if (allShieldsReady) {
                        "All shields active"
                    } else {
                        "Shields ${state.permissions.grantedCount}/${state.permissions.totalCount}"
                    },
                    accentColor = if (allShieldsReady) FocusPalette.Mint else FocusPalette.Gold,
                    containerColor = if (allShieldsReady) FocusPalette.MintContainer else FocusPalette.GoldContainer,
                    borderColor = if (allShieldsReady) FocusPalette.MintBorder else FocusPalette.GoldBorder,
                    leadingIcon = if (allShieldsReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    onClick = onOpenPermissions,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPillBadge(
                        text = "${state.currentStreak}",
                        accentColor = FocusPalette.Gold,
                        containerColor = FocusPalette.GoldContainer,
                        borderColor = FocusPalette.GoldBorder,
                        leadingIcon = Icons.Rounded.LocalFireDepartment,
                        onClick = onOpenStreaks,
                    )

                    Box {
                        CircularIconPill(
                            icon = Icons.Rounded.Notifications,
                            contentDescription = "Notification Inbox",
                            onClick = onOpenInbox,
                        )
                        if (state.batchedNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-3).dp)
                                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                    .clip(CircleShape)
                                    .background(FocusPalette.Cyan)
                                    .border(1.5.dp, FocusPalette.Canvas, CircleShape)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.batchedNotificationCount > 99) "99+" else "${state.batchedNotificationCount}",
                                    color = FocusPalette.SilkAlabasterInk,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Hero Study Goal Ring Card
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                ambientGlowColor = FocusPalette.Mint,
                ambientGlowAlignment = Alignment.TopCenter,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val goalMinutes = state.dailyGoalMinutes.coerceAtLeast(15)
                    val focusedMinutes = (state.todayNetFocusMs / 60_000L).coerceAtLeast(0L)
                    val ringProgress = (focusedMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0.05f, 1f)
                    val goalText = if (goalMinutes % 60 == 0) {
                        "Focus goal ${goalMinutes / 60}h"
                    } else {
                        "Focus goal ${goalMinutes / 60}h ${goalMinutes % 60}m"
                    }

                    StudyGoalRing(
                        progress = ringProgress,
                        focusedLabel = formatDurationMillis(state.todayNetFocusMs),
                        goalLabel = goalText,
                        onEditGoal = { showGoalDialog = true },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                SilkAlabasterButton(
                    text = "Start focus timer",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = onStartFocus,
                )
            }
        }

        // 3. Upcoming Schedule Strip (Twilight Indigo accent)
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                ambientGlowColor = FocusPalette.Indigo,
                ambientGlowAlignment = Alignment.TopEnd,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                onClick = onStartFocus,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = FocusPalette.Indigo,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "UPCOMING SCHEDULE",
                                color = FocusPalette.Indigo,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.upcomingSchedule?.name ?: "No Active Schedule",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = state.upcomingSchedule?.let { viewModel.formatScheduleWindow(it) }
                                ?: "Tap to plan a deep work window",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FocusPalette.IndigoContainer,
                        border = BorderStroke(1.dp, FocusPalette.IndigoBorder),
                        modifier = Modifier.clickable(onClick = onStartFocus),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Start now",
                                color = FocusPalette.Indigo,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = FocusPalette.Indigo,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4. Screen Time 3-Arc Donut Card (Coral / Mint / Slate)
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                contentPadding = PaddingValues(18.dp),
                onClick = onOpenUsage,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Screen Time",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = FocusPalette.ElevatedSurface,
                            border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                        ) {
                            Text(
                                text = "${state.unlockCount} unlocks",
                                color = FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = FocusPalette.ElevatedSurface,
                            border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                            modifier = Modifier.clickable(enabled = !state.isSyncing) {
                                viewModel.refresh(forceRefresh = true)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Sync Usage",
                                    tint = FocusPalette.Cyan,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = if (state.isSyncing) "Syncing" else "Sync",
                                    color = FocusPalette.TextSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Screen Time",
                            tint = FocusPalette.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ScreenTimeDonut(
                        totalText = formatDurationMillis(state.summary.totalUsageMillis),
                        distractingFraction = distractingFraction,
                        productiveFraction = productiveFraction,
                        othersFraction = othersFraction,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DonutLegendRow(
                            dotColor = FocusPalette.Coral,
                            value = formatDurationMillis(state.summary.distractingUsageMillis),
                            label = "Distracting",
                        )
                        DonutLegendRow(
                            dotColor = FocusPalette.Mint,
                            value = formatDurationMillis(state.summary.productiveUsageMillis),
                            label = "Productive",
                        )
                        DonutLegendRow(
                            dotColor = FocusPalette.TextMuted,
                            value = formatDurationMillis(
                                (state.summary.totalUsageMillis -
                                    state.summary.distractingUsageMillis -
                                    state.summary.productiveUsageMillis).coerceAtLeast(0L),
                            ),
                            label = "Others",
                        )
                    }
                }

                if (state.impact.hasData) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val savedText = if (state.impact.timeSavedDailyMins >= 0) {
                        "Saved ${state.impact.timeSavedDailyMins}m/day vs baseline · ${state.impact.totalHoursSaved}h total"
                    } else {
                        "Baseline ${state.impact.beforeRegainDistractingMins}m/day · ${state.impact.totalHoursSaved}h saved"
                    }
                    StatusPillBadge(
                        text = savedText,
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        showDot = true,
                    )
                }
            }
        }
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Daily Focus Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose your daily deep study target:")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(120, 240, 360, 480).forEach { mins ->
                            val selected = state.dailyGoalMinutes == mins
                            StatusPillBadge(
                                text = "${mins / 60}h",
                                accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                containerColor = if (selected) FocusPalette.Mint else FocusPalette.ElevatedSurface,
                                borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                                onClick = {
                                    viewModel.updateDailyGoalMinutes(mins)
                                    showGoalDialog = false
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun CircularIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = FocusPalette.CardSurface,
        border = BorderStroke(1.dp, FocusPalette.BorderHairline),
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = FocusPalette.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StudyGoalRing(
    progress: Float,
    focusedLabel: String,
    goalLabel: String,
    onEditGoal: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "goalRingSweep",
    )

    Box(
        modifier = Modifier.size(214.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 16.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Ambient subtle radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(FocusPalette.Mint.copy(alpha = 0.16f), Color.Transparent),
                ),
                radius = size.minDimension * 0.54f,
            )

            // Base ring track
            drawArc(
                color = FocusPalette.ElevatedSurface,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active gradient arc (Cyan -> Mint -> MintBright)
            val sweep = 360f * animatedProgress
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(FocusPalette.Cyan, FocusPalette.Mint, FocusPalette.MintBright),
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Arc-tip indicator circle with directional arrow (matches Stitch 01)
            val angleRad = Math.toRadians((-90f + sweep).toDouble())
            val radius = arcSize.width / 2f
            val tipX = center.x + (radius * cos(angleRad)).toFloat()
            val tipY = center.y + (radius * sin(angleRad)).toFloat()
            val tipRadius = 11.dp.toPx()
            drawCircle(
                color = FocusPalette.Cyan,
                radius = tipRadius,
                center = Offset(tipX, tipY),
            )
            // Crisp downward/forward arrow inside tip badge
            val arrowHalf = 3.5.dp.toPx()
            val arrowPath = Path().apply {
                moveTo(tipX, tipY - arrowHalf)
                lineTo(tipX, tipY + arrowHalf)
                moveTo(tipX - arrowHalf * 0.8f, tipY + arrowHalf * 0.25f)
                lineTo(tipX, tipY + arrowHalf)
                lineTo(tipX + arrowHalf * 0.8f, tipY + arrowHalf * 0.25f)
            }
            drawPath(
                path = arrowPath,
                color = FocusPalette.Canvas,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = focusedLabel,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 32.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onEditGoal)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = goalLabel,
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit Goal",
                    tint = FocusPalette.TextMuted,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun ScreenTimeDonut(
    totalText: String,
    distractingFraction: Float,
    productiveFraction: Float,
    othersFraction: Float,
) {
    Box(
        modifier = Modifier.size(118.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 13.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = FocusPalette.ElevatedSurface,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )

            var currentAngle = -90f
            val segments = listOf(
                distractingFraction to FocusPalette.Coral,
                productiveFraction to FocusPalette.Mint,
                othersFraction to FocusPalette.TextMuted,
            )
            segments.forEach { (fraction, color) ->
                val sweep = (fraction * 360f).coerceAtLeast(if (fraction > 0f) 6f else 0f)
                if (sweep > 0f) {
                    drawArc(
                        color = color,
                        startAngle = currentAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    currentAngle += sweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = totalText,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = "Today",
                color = FocusPalette.TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun DonutLegendRow(
    dotColor: Color,
    value: String,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column {
            Text(
                text = value,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
            Text(
                text = label,
                color = FocusPalette.TextMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.focus.app.ui.components.bouncyClickable
import com.focus.app.ui.theme.FocusPalette
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenInbox: () -> Unit = {},
    onStartFocus: (overrideDurationMs: Long) -> Unit = {},
    onStartSchedule: (Long) -> Unit = {},
    onOpenPlanner: () -> Unit = {},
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
    val productiveFraction = (state.summary.productiveUsageMillis.toFloat() / totalUsage).coerceIn(0f, 1f)
    val distractingFraction = (state.summary.distractingUsageMillis.toFloat() / totalUsage).coerceIn(0f, 1f)
    val othersFraction = (1f - productiveFraction - distractingFraction).coerceAtLeast(0f)
    var showGoalDialog by remember { mutableStateOf(false) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Minimal Editorial Top Bar (V2 Sanctuary Home)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenPermissions)
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = greeting,
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (allShieldsReady) FocusPalette.Mint else FocusPalette.Gold),
                        )
                        Text(
                            text = if (allShieldsReady) {
                                "All shields active"
                            } else {
                                "Shields ${state.permissions.grantedCount}/${state.permissions.totalCount} ready"
                            },
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FocusPalette.CardSurface,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                        modifier = Modifier.bouncyClickable(onClick = onOpenStreaks),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Focus Rhythm",
                                tint = FocusPalette.Gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${state.currentStreak}",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                    }

                    Box {
                        Surface(
                            shape = CircleShape,
                            color = FocusPalette.CardSurface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                            modifier = Modifier
                                .size(38.dp)
                                .bouncyClickable(onClick = onOpenInbox),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "Digest Inbox",
                                    tint = FocusPalette.TextPrimary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        if (state.batchedNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-3).dp)
                                    .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                                    .clip(CircleShape)
                                    .background(FocusPalette.IndigoFixed)
                                    .border(1.5.dp, FocusPalette.Canvas, CircleShape)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.batchedNotificationCount > 99) "99+" else "${state.batchedNotificationCount}",
                                    color = Color(0xFF000766),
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

        // 2. Hero Sanctuary Card (Swiss Precision Tick Ring + Zero-Friction Duration Picker)
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                ambientGlowColor = FocusPalette.Mint,
                ambientGlowAlignment = Alignment.TopCenter,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            ) {
                val goalMinutes = state.dailyGoalMinutes.coerceAtLeast(15)
                val focusedMinutes = (state.todayNetFocusMs / 60_000L).coerceAtLeast(0L)
                val ringProgress = (focusedMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0.04f, 1f)
                val goalText = if (goalMinutes % 60 == 0) {
                    "of ${goalMinutes / 60}h daily goal"
                } else {
                    "of ${goalMinutes / 60}h ${goalMinutes % 60}m goal"
                }
                val reclaimedCaption = when {
                    state.impact.hasData && state.impact.timeSavedDailyMins > 0 ->
                        "+${formatDurationMillis(state.impact.timeSavedDailyMins * 60_000L)} reclaimed today"
                    focusedMinutes > 0L ->
                        "+${formatDurationMillis(state.todayNetFocusMs)} reclaimed today"
                    else ->
                        "Ready for deep flow"
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    SwissPrecisionFocusRing(
                        progress = ringProgress,
                        focusedLabel = formatDurationMillis(state.todayNetFocusMs),
                        goalLabel = goalText,
                        reclaimedLabel = reclaimedCaption,
                        onEditGoal = { showGoalDialog = true },
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Zero-Friction Duration Selector (25m · 45m · 90m)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(25, 45, 90).forEach { mins ->
                        val selected = state.selectedQuickMinutes == mins
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bouncyClickable { viewModel.selectQuickDuration(mins) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) FocusPalette.SurfaceControl else FocusPalette.ElevatedSurface.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) FocusPalette.BorderSpecular else Color.White.copy(alpha = 0.04f),
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${mins}m",
                                    color = if (selected) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SilkAlabasterButton(
                    text = "Start ${state.selectedQuickMinutes}m Deep Focus",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = {
                        // Persist for next time, but pass the duration as an
                        // override so start does not race the config write.
                        viewModel.selectQuickDuration(state.selectedQuickMinutes)
                        onStartFocus(state.selectedQuickMinutes * 60_000L)
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (state.shieldedAppCount > 0) {
                        "${state.shieldedAppCount} distracting apps will be shielded"
                    } else {
                        "Distracting apps will be shielded automatically"
                    },
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 3. Next Automated Rhythm Card (Dusk Periwinkle)
        item {
            val nextSchedule = state.upcomingSchedule
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                onClick = {
                    if (nextSchedule != null) onStartSchedule(nextSchedule.id) else onOpenPlanner()
                },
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
                        Text(
                            text = "NEXT RHYTHM",
                            color = FocusPalette.Indigo,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp,
                            ),
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = nextSchedule?.name ?: "No rhythm scheduled",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val shieldSuffix = if (state.shieldedAppCount > 0) {
                            "Auto-shields ${state.shieldedAppCount} apps"
                        } else {
                            "Auto-shields apps"
                        }
                        Text(
                            text = nextSchedule?.let {
                                "${viewModel.formatScheduleWindow(it)} · $shieldSuffix"
                            } ?: "Set an automatic deep work window",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FocusPalette.IndigoContainer,
                        border = BorderStroke(1.dp, FocusPalette.Indigo.copy(alpha = 0.22f)),
                        modifier = Modifier.bouncyClickable(pressedScale = 0.95f) {
                            if (nextSchedule != null) onStartSchedule(nextSchedule.id) else onOpenPlanner()
                        },
                    ) {
                        Text(
                            text = if (nextSchedule != null) "Start" else "Set up",
                            color = FocusPalette.Indigo,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // 4. Attention Balance Card (Focus Score + Clean Tri-Segment Bar)
        item {
            BentoCard(
                containerColor = FocusPalette.CardSurface,
                borderColor = FocusPalette.BorderHairline,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp),
                onClick = onOpenUsage,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Attention Balance",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(FocusPalette.MintContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Focus Score ${state.focusScore}",
                            color = FocusPalette.MintBright,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Horizontal Tri-Segment Attention Bar (Sage · Muted Clay Rose · Slate)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FocusPalette.ElevatedSurface),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val hasAny = state.summary.totalUsageMillis > 0L
                    if (!hasAny) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(FocusPalette.Mint.copy(alpha = 0.45f)),
                        )
                    } else {
                        if (productiveFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(productiveFraction.coerceAtLeast(0.06f))
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(FocusPalette.Mint),
                            )
                        }
                        if (distractingFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(distractingFraction.coerceAtLeast(0.06f))
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(FocusPalette.Coral),
                            )
                        }
                        if (othersFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(othersFraction.coerceAtLeast(0.05f))
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(FocusPalette.TextMuted),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AttentionMetricColumn(
                        dotColor = FocusPalette.Mint,
                        value = formatDurationMillis(state.summary.productiveUsageMillis),
                        label = "Productive",
                    )
                    AttentionMetricColumn(
                        dotColor = FocusPalette.Coral,
                        value = formatDurationMillis(state.summary.distractingUsageMillis),
                        label = "Distracting",
                    )
                    AttentionMetricColumn(
                        dotColor = FocusPalette.TextMuted,
                        value = "${state.unlockCount}",
                        label = "Unlocks",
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
            title = { Text("Daily Deep-Focus Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choose your daily deep study anchor:")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(120, 240, 360, 480).forEach { mins ->
                            val selected = state.dailyGoalMinutes == mins
                            StatusPillBadge(
                                text = "${mins / 60}h",
                                accentColor = if (selected) FocusPalette.Mint else FocusPalette.TextSecondary,
                                containerColor = if (selected) FocusPalette.MintContainer else FocusPalette.ElevatedSurface,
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
                    Text("Done", color = FocusPalette.TextPrimary)
                }
            },
        )
    }
}

@Composable
private fun SwissPrecisionFocusRing(
    progress: Float,
    focusedLabel: String,
    goalLabel: String,
    reclaimedLabel: String,
    onEditGoal: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "swissRingSweep",
    )

    Box(
        modifier = Modifier
            .size(214.dp)
            .clip(CircleShape)
            .clickable(onClick = onEditGoal),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerTickR = size.minDimension * 0.47f
            val innerTickR = size.minDimension * 0.445f
            val ringR = size.minDimension * 0.415f
            val strokePx = 4.5.dp.toPx()

            // Fine Swiss precision radial tick marks (60 ticks)
            for (i in 0 until 60) {
                val angle = Math.toRadians((i * 6.0) - 90.0)
                val isMajor = i % 5 == 0
                val rStart = if (isMajor) innerTickR - 2.dp.toPx() else innerTickR
                val start = Offset(
                    center.x + (rStart * cos(angle)).toFloat(),
                    center.y + (rStart * sin(angle)).toFloat(),
                )
                val end = Offset(
                    center.x + (outerTickR * cos(angle)).toFloat(),
                    center.y + (outerTickR * sin(angle)).toFloat(),
                )
                drawLine(
                    color = Color.White.copy(alpha = if (isMajor) 0.16f else 0.06f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            val topLeft = Offset(center.x - ringR, center.y - ringR)
            val arcSize = Size(ringR * 2f, ringR * 2f)

            // Subtle base track
            drawArc(
                color = Color.White.copy(alpha = 0.07f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx),
            )

            // Active luminous Sage arc (rotated so sweep gradient aligns seamlessly at 12 o'clock)
            rotate(degrees = -90f, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to FocusPalette.MintBright,
                        0.5f to FocusPalette.Mint,
                        1.0f to FocusPalette.MintBright,
                        center = center,
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = focusedLabel,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = goalLabel,
                color = FocusPalette.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = reclaimedLabel,
                color = FocusPalette.Mint,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
private fun AttentionMetricColumn(
    dotColor: Color,
    value: String,
    label: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = value,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
        Text(
            text = label,
            color = FocusPalette.TextMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

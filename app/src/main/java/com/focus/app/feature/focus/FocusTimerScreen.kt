package com.focus.app.feature.focus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.focus.app.core.focus.FocusThemeCatalog
import com.focus.app.ui.components.FocusTextField
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.hilt.navigation.compose.hiltViewModel
import com.focus.app.core.stamps.StudyStampFilter
import com.focus.app.core.stamps.StudyStampShape
import com.focus.app.feature.growth.GrowthViewModel
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focus.app.core.focus.AfterSessionResult
import com.focus.app.core.focus.AppAccessControl
import com.focus.app.core.focus.AppRestrictionType
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.PomodoroPhase
import com.focus.app.core.usage.formatDurationMillis
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.LuminousFocusEmblem
import com.focus.app.ui.components.NocturnalSwitch
import kotlin.math.cos
import kotlin.math.sin
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    val active = uiState.activeSession

    if (active != null) {
        ActiveSanctuaryView(
            uiState = uiState,
            viewModel = viewModel,
            modifier = modifier,
        )
    } else {
        QuickFocusSetupView(
            uiState = uiState,
            viewModel = viewModel,
            modifier = modifier,
        )
    }

    val afterResult = uiState.afterSessionResult
    if (afterResult != null) {
        val growthViewModel: GrowthViewModel = hiltViewModel()
        AfterFocusCelebrationModal(
            result = afterResult,
            todayTotalFocusMs = uiState.todayNetFocusMs,
            dailyGoalMins = uiState.config.dailyStudyGoalMins,
            todaySessionCount = uiState.recentSessions.size.coerceAtLeast(1),
            tagLabel = uiState.tags.firstOrNull { it.id == uiState.config.selectedTagId }?.tagName ?: "Deep Work",
            onSaveStampUri = { uri, notes, shape ->
                growthViewModel.saveStampFromUri(
                    uri = uri,
                    caption = notes,
                    filter = StudyStampFilter.ORIGINAL,
                    shape = shape,
                    borderless = false,
                    sessionId = afterResult.sessionId,
                    sessionStartMs = afterResult.sessionStartMs,
                )
            },
            onSaveStampBitmap = { bmp, notes, shape ->
                growthViewModel.saveStampFromBitmap(
                    bitmap = bmp,
                    caption = notes,
                    filter = StudyStampFilter.ORIGINAL,
                    shape = shape,
                    borderless = false,
                    sessionId = afterResult.sessionId,
                    sessionStartMs = afterResult.sessionStartMs,
                )
            },
            onSaveNotes = viewModel::saveAfterSessionNotes,
            onDiscard = viewModel::discardAfterSession,
            onDismiss = viewModel::dismissAfterSessionDialog,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSanctuaryView(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    val active = uiState.activeSession ?: return
    val pomState = uiState.pomodoroState
    val timing = uiState.liveTiming
    val mode = FocusMode.fromString(active.mode)
    val selectedTag = uiState.tags.firstOrNull { it.id == active.tagId }?.tagName ?: "Deep Work"
    val blockedCount = uiState.allowedApps.count { it.accessControl == AppAccessControl.BLOCKED.name }
    var showGiveUpDialog by remember { mutableStateOf(false) }

    val remainingMs = when (mode) {
        FocusMode.POMODORO -> pomState?.remainingPhaseMs ?: 0L
        FocusMode.TIMER -> timing?.remainingMs ?: 0L
        FocusMode.STOPWATCH -> timing?.elapsedFocusMs ?: 0L
    }
    val totalTargetMs = when (mode) {
        FocusMode.POMODORO -> active.durationMs.takeIf { it > 0L } ?: (25 * 60_000L)
        FocusMode.TIMER -> active.durationMs.takeIf { it > 0L } ?: (25 * 60_000L)
        FocusMode.STOPWATCH -> 60 * 60_000L
    }
    val dialProgress = if (mode == FocusMode.STOPWATCH) {
        ((timing?.elapsedFocusMs ?: 0L).toFloat() / totalTargetMs.toFloat()).coerceIn(0.06f, 1f)
    } else {
        (1f - remainingMs.toFloat() / totalTargetMs.toFloat()).coerceIn(0.06f, 1f)
    }

    val context = LocalContext.current
    val uiPrefs = remember { context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE) }
    var selectedThemeId by remember {
        mutableStateOf(uiPrefs.getString("selected_sanctuary_theme", FocusThemeCatalog.DEFAULT_THEME_ID) ?: FocusThemeCatalog.DEFAULT_THEME_ID)
    }
    var showThemePicker by remember { mutableStateOf(false) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var showFocusAppsDialog by remember { mutableStateOf(false) }
    val selectedTheme = remember(selectedThemeId) { FocusThemeCatalog.findById(selectedThemeId) }
    val themeBitmap = remember(selectedTheme.assetFileName) {
        selectedTheme.assetFileName?.let { fname ->
            runCatching {
                context.assets.open("focus_themes/$fname").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVol = remember { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }
    var volumeLevel by remember {
        mutableFloatStateOf(
            ((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: maxVol / 2).toFloat() / maxVol.toFloat())
                .coerceIn(0f, 1f),
        )
    }

    val infinite = rememberInfiniteTransition(label = "auroraBreath")
    val auroraShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraShift",
    )
    val animatedDialProgress by animateFloatAsState(
        targetValue = dialProgress,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "dialSweep",
    )
    val focusUntilText = remember(remainingMs, mode, timing?.isPaused) {
        if (timing?.isPaused == true) {
            "Session paused"
        } else if (mode == FocusMode.STOPWATCH) {
            "Elapsed ${formatDurationMillis(timing?.elapsedFocusMs ?: 0L)}"
        } else {
            val endTime = Date(System.currentTimeMillis() + remainingMs.coerceAtLeast(0L))
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            "Focus until ${fmt.format(endTime)}"
        }
    }

    val auroraBrush = Brush.verticalGradient(
        colors = listOf(
            FocusPalette.IndigoDeep.copy(alpha = 0.85f + 0.15f * auroraShift),
            FocusPalette.Canvas,
            FocusPalette.MintContainer.copy(alpha = 0.55f + 0.25f * (1f - auroraShift)),
        ),
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (themeBitmap != null) {
            Image(
                bitmap = themeBitmap,
                contentDescription = selectedTheme.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FocusPalette.Canvas.copy(alpha = 0.62f)),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(auroraBrush),
            )
        }

        val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isLandscape) 28.dp else 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isLandscape) Arrangement.spacedBy(12.dp) else Arrangement.SpaceBetween,
        ) {
        // 1. Clean Single-Line Top Bar (Zero Wrapped Pills — V2 Active Sanctuary)
        val totalRounds = uiState.config.pomodoroRoundsPerCycle.coerceAtLeast(1)
        val roundText = if (mode == FocusMode.POMODORO && pomState != null) {
            "Round ${pomState.currentRound} of $totalRounds"
        } else {
            mode.name.lowercase().replaceFirstChar { it.uppercase() }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPillBadge(
                text = "$selectedTag · $roundText",
                accentColor = FocusPalette.TextPrimary,
                containerColor = FocusPalette.CardSurface.copy(alpha = 0.78f),
                borderColor = Color.White.copy(alpha = 0.08f),
            )

            if (active.isStrictMode) {
                StatusPillBadge(
                    text = "Strict",
                    accentColor = FocusPalette.Mint,
                    containerColor = FocusPalette.MintContainer.copy(alpha = 0.85f),
                    borderColor = FocusPalette.MintBorder,
                    leadingIcon = Icons.Rounded.Lock,
                )
            }
        }

        // 2. Center Swiss Precision Chronometer Dial (280dp)
        Box(
            modifier = Modifier.size(280.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerTickR = size.minDimension * 0.485f
                val innerTickR = size.minDimension * 0.46f
                val ringR = size.minDimension * 0.43f
                val strokePx = 4.5.dp.toPx()

                // Soft outer nocturnal aurora bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FocusPalette.Indigo.copy(alpha = 0.14f),
                            FocusPalette.Mint.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                    radius = size.minDimension * 0.54f,
                )

                // 60 fine hairline radial chronometer ticks
                for (i in 0 until 60) {
                    val angle = Math.toRadians((i * 6.0) - 90.0)
                    val isMajor = i % 5 == 0
                    val rStart = if (isMajor) innerTickR - 2.5.dp.toPx() else innerTickR
                    val start = Offset(
                        center.x + (rStart * cos(angle)).toFloat(),
                        center.y + (rStart * sin(angle)).toFloat(),
                    )
                    val end = Offset(
                        center.x + (outerTickR * cos(angle)).toFloat(),
                        center.y + (outerTickR * sin(angle)).toFloat(),
                    )
                    drawLine(
                        color = Color.White.copy(alpha = if (isMajor) 0.18f else 0.07f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                val topLeft = Offset(center.x - ringR, center.y - ringR)
                val arcSize = Size(ringR * 2f, ringR * 2f)

                drawCircle(
                    color = FocusPalette.CardSurface.copy(alpha = 0.52f),
                    radius = ringR,
                )

                drawArc(
                    color = Color.White.copy(alpha = 0.07f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx),
                )

                rotate(degrees = -90f, pivot = center) {
                    // Subtle atmospheric arc halo
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to FocusPalette.Mint.copy(alpha = 0.25f),
                            0.45f to FocusPalette.Cyan.copy(alpha = 0.22f),
                            0.85f to FocusPalette.Indigo.copy(alpha = 0.22f),
                            1.0f to FocusPalette.Mint.copy(alpha = 0.25f),
                            center = center,
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f * animatedDialProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 2.4f, cap = StrokeCap.Round),
                    )
                    // Primary luminous Sage -> Mist Ice -> Dusk Periwinkle chronometer arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to FocusPalette.Mint,
                            0.45f to FocusPalette.Cyan,
                            0.85f to FocusPalette.Indigo,
                            1.0f to FocusPalette.Mint,
                            center = center,
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f * animatedDialProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatClockCountdown(remainingMs),
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 54.sp,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = focusUntilText,
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = FocusPalette.ElevatedSurface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, FocusPalette.BorderSpecular.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showFocusAppsDialog = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = FocusPalette.Mint,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "$blockedCount apps shielded",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // 3 & 4. Lower Atmosphere Capsule + Two-Part Friction-Asymmetry Controls (1:1 V2 Sanctuary)
        val isOnBreak = timing?.isOnBreak == true ||
            pomState?.phase == PomodoroPhase.SHORT_BREAK ||
            pomState?.phase == PomodoroPhase.LONG_BREAK
        val breaksUsed = pomState?.breaksUsed ?: 0
        val canTakeBreak = !isOnBreak &&
            timing?.isPaused != true &&
            active.breaksAllowed > breaksUsed &&
            active.breakDurationMs > 0L
        val breakMins = (active.breakDurationMs / 60_000L).coerceAtLeast(1L)
        val track = uiState.musicCatalog.firstOrNull { it.id == uiState.config.selectedMusicId }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Whisper-quiet Floating Frosted Obsidian Atmosphere Capsule
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = FocusPalette.CardSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = FocusPalette.SurfaceControl,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (uiState.musicPlayback.isPlaying) {
                                    viewModel.stopMusic()
                                } else if (track != null && track.id != "NO_SOUND") {
                                    viewModel.selectMusicTrack(track)
                                } else {
                                    showMusicPicker = true
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.musicPlayback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Toggle Soundscape",
                                tint = FocusPalette.TextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showMusicPicker = true },
                    ) {
                        Text(
                            text = track?.title ?: uiState.musicPlayback.statusMessage.ifBlank { "Rain on Glass" },
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        // Precision custom sleek Mist Ice volume bar (zero clipped Material Slider padding)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .pointerInput(maxVol) {
                                    detectTapGestures { offset ->
                                        val next = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        volumeLevel = next
                                        val targetVol = (next * maxVol).toInt().coerceIn(0, maxVol)
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    }
                                }
                                .pointerInput(maxVol) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        val next = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        volumeLevel = next
                                        val targetVol = (next * maxVol).toInt().coerceIn(0, maxVol)
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    }
                                },
                        ) {
                            val cy = size.height / 2f
                            val trackH = 3.dp.toPx()
                            val thumbR = 6.dp.toPx()
                            val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
                            val thumbX = thumbR + usableW * volumeLevel.coerceIn(0f, 1f)
                            drawLine(
                                color = FocusPalette.SurfaceControl,
                                start = Offset(thumbR, cy),
                                end = Offset(size.width - thumbR, cy),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = FocusPalette.Cyan.copy(alpha = 0.65f),
                                start = Offset(thumbR, cy),
                                end = Offset(thumbX, cy),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = FocusPalette.Cyan,
                                radius = thumbR,
                                center = Offset(thumbX, cy),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FocusPalette.ElevatedSurface,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showThemePicker = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Theme",
                                tint = FocusPalette.Indigo,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = selectedTheme.title.substringBefore(" "),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Two-Part Floating Friction-Asymmetry Controls (5m Break | Hold 2s to end)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val leftLabel = when {
                    isOnBreak -> "End Break"
                    canTakeBreak -> "${breakMins}m Break"
                    timing?.isPaused == true -> "Resume"
                    else -> "Pause"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, FocusPalette.OutlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            when {
                                isOnBreak -> viewModel.endBreak()
                                canTakeBreak -> viewModel.takeBreak(false)
                                timing?.isPaused == true -> viewModel.resumeSession()
                                else -> viewModel.pauseSession()
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = leftLabel,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }

                if (!active.isStrictMode) {
                    Box(modifier = Modifier.weight(1f)) {
                        HoldToStopButton(
                            label = "Hold 2s to end",
                            holdDurationMs = 2000L,
                            height = 52.dp,
                            onHoldCompleted = { showGiveUpDialog = true },
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FocusPalette.IndigoContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, FocusPalette.IndigoBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = FocusPalette.Indigo,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Strict Locked",
                                color = FocusPalette.Indigo,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
        }

        if (showGiveUpDialog) {
            val focusedElapsedMs = timing?.elapsedFocusMs ?: 0L
            AlertDialog(
                onDismissRequest = { showGiveUpDialog = false },
                containerColor = FocusPalette.CardSurface,
                titleContentColor = FocusPalette.TextPrimary,
                textContentColor = FocusPalette.TextSecondary,
                title = { Text("End Focus Session?") },
                text = {
                    Text(
                        if (focusedElapsedMs >= 60_000L) {
                            "You've already focused for ${formatDurationMillis(focusedElapsedMs)}. Would you like to bank your progress or keep going?"
                        } else {
                            "You're just getting into flow. Keep focusing or discard this short session."
                        },
                    )
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (focusedElapsedMs >= 60_000L) {
                            TextButton(
                                onClick = {
                                    showGiveUpDialog = false
                                    viewModel.finishSession()
                                },
                            ) {
                                Text("Bank Session", color = FocusPalette.Mint)
                            }
                        }
                        TextButton(
                            onClick = {
                                showGiveUpDialog = false
                                viewModel.giveUpSession()
                            },
                        ) {
                            Text("Discard", color = FocusPalette.Coral)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showGiveUpDialog = false }) {
                        Text("Keep Focusing", color = FocusPalette.TextPrimary)
                    }
                },
            )
        }
    }

    if (showThemePicker) {
        AlertDialog(
            onDismissRequest = { showThemePicker = false },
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
                                viewModel.setSanctuaryTheme(theme.id)
                                showThemePicker = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemePicker = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    if (showMusicPicker && uiState.musicCatalog.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showMusicPicker = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Ambient Soundscape") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.musicCatalog.forEach { track ->
                        val selected = track.id == uiState.config.selectedMusicId
                        StatusPillBadge(
                            text = track.title,
                            accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.Cyan else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Cyan else FocusPalette.BorderHairline,
                            onClick = {
                                viewModel.selectMusicTrack(track)
                                showMusicPicker = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMusicPicker = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    if (showFocusAppsDialog) {
        FocusBlockedAppsDialog(
            uiState = uiState,
            onCycleAccess = viewModel::cycleAppAccess,
            onSetAccess = viewModel::setAppAccessControl,
            onDismiss = { showFocusAppsDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickFocusSetupView(
    uiState: FocusUiState,
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
) {
    val cfg = uiState.config
    val mode = FocusMode.fromString(cfg.defaultMode)
    val goalMs = cfg.dailyStudyGoalMins.coerceAtLeast(1) * 60_000L
    val goalProgress = (uiState.todayNetFocusMs.toFloat() / goalMs.toFloat()).coerceIn(0f, 1f)
    var showFocusAppsDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Daily Goal Bar
        item {
            BentoCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Today's Focus",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${formatDurationMillis(uiState.todayNetFocusMs)} / ${cfg.dailyStudyGoalMins}m",
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FocusPalette.ElevatedSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(goalProgress.coerceAtLeast(0.03f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(FocusPalette.Mint, FocusPalette.Gold),
                                ),
                            ),
                    )
                }
            }
        }

        // 2. Mode & Duration Setup Card
        item {
            val modeOptions = listOf("Pomodoro", "Timer", "Stopwatch")
            val selectedModeIndex = when (mode) {
                FocusMode.POMODORO -> 0
                FocusMode.TIMER -> 1
                FocusMode.STOPWATCH -> 2
            }

            BentoCard(
                contentPadding = PaddingValues(18.dp),
                ambientGlowColor = FocusPalette.Mint,
                ambientGlowAlignment = Alignment.TopCenter,
            ) {
                SegmentedPillTabs(
                    options = modeOptions,
                    selectedIndex = selectedModeIndex,
                    onSelect = { idx ->
                        val nextMode = when (idx) {
                            0 -> FocusMode.POMODORO
                            1 -> FocusMode.TIMER
                            else -> FocusMode.STOPWATCH
                        }
                        viewModel.setMode(nextMode)
                    },
                    activeColor = FocusPalette.SilkAlabaster,
                    activeTextColor = FocusPalette.SilkAlabasterInk,
                )

                Spacer(modifier = Modifier.height(20.dp))

                // V2 Big Precision Chronometer Preview inside Quick Focus
                val previewMins = if (mode == FocusMode.POMODORO) {
                    cfg.pomodoroFocusDurationMs / 60_000L
                } else {
                    cfg.timerDurationMs / 60_000L
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (mode == FocusMode.STOPWATCH) "00:00" else "%02d:00".format(previewMins),
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 54.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = when (mode) {
                            FocusMode.POMODORO -> "Pomodoro · ${cfg.pomodoroRoundsPerCycle} rounds"
                            FocusMode.TIMER -> "Deep focus timer"
                            FocusMode.STOPWATCH -> "Open-ended flow stopwatch"
                        },
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (mode != FocusMode.STOPWATCH) {
                    val focusMins = if (mode == FocusMode.POMODORO) {
                        cfg.pomodoroFocusDurationMs / 60_000L
                    } else {
                        cfg.timerDurationMs / 60_000L
                    }
                    StepperRow(
                        label = "Focus duration",
                        valueText = "${focusMins}m",
                        onMinus = { viewModel.adjustTimerMinutes(-5) },
                        onPlus = { viewModel.adjustTimerMinutes(5) },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val currentBreakMins = if (mode == FocusMode.STOPWATCH) {
                    cfg.stopwatchBreakDurationMs / 60_000L
                } else {
                    cfg.breakDurationMs / 60_000L
                }
                StepperRow(
                    label = "Break duration",
                    valueText = "${currentBreakMins}m",
                    onMinus = { viewModel.adjustBreakMinutes(-1) },
                    onPlus = { viewModel.adjustBreakMinutes(1) },
                )

                if (mode == FocusMode.POMODORO) {
                    Spacer(modifier = Modifier.height(10.dp))
                    StepperRow(
                        label = "Long break",
                        valueText = "${cfg.longBreakDurationMs / 60_000L}m",
                        onMinus = { viewModel.adjustLongBreakMinutes(-5) },
                        onPlus = { viewModel.adjustLongBreakMinutes(5) },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    StepperRow(
                        label = "Rounds per cycle",
                        valueText = "${cfg.pomodoroRoundsPerCycle}",
                        onMinus = { viewModel.adjustPomodoroRounds(-1) },
                        onPlus = { viewModel.adjustPomodoroRounds(1) },
                    )
                } else {
                    val allowedBreaks = if (mode == FocusMode.STOPWATCH) cfg.stopwatchBreaksAllowed else cfg.breaksAllowed
                    Spacer(modifier = Modifier.height(10.dp))
                    StepperRow(
                        label = "Breaks allowed",
                        valueText = "$allowedBreaks",
                        onMinus = { viewModel.adjustBreaksAllowed(-1) },
                        onPlus = { viewModel.adjustBreaksAllowed(1) },
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tags
                Text(
                    text = "Study Tag",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.tags.forEach { tag ->
                        val selected = tag.id == cfg.selectedTagId
                        StatusPillBadge(
                            text = "#${tag.tagName}",
                            accentColor = if (selected) FocusPalette.Mint else FocusPalette.TextSecondary,
                            containerColor = if (selected) FocusPalette.MintContainer else FocusPalette.ElevatedSurface,
                            borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                            onClick = { viewModel.selectTag(tag.id) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SilkAlabasterButton(
                    text = "Start focus session",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = viewModel::startSession,
                )
            }
        }

        // 3. Guardrail Switches & Soundscapes
        item {
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "Session Guardrails",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                ToggleSettingRow(
                    title = "Strict Mode (Lock session until end)",
                    checked = cfg.isStrictMode,
                    accentColor = FocusPalette.Indigo,
                    onCheckedChange = viewModel::setStrictMode,
                )
                ToggleSettingRow(
                    title = "Block Launcher & Home Apps",
                    checked = cfg.isLauncherBlocked,
                    accentColor = FocusPalette.Indigo,
                    onCheckedChange = viewModel::setLauncherBlocked,
                )
                ToggleSettingRow(
                    title = "Block Settings / Prevent Uninstall",
                    checked = cfg.isUninstallBlocked,
                    accentColor = FocusPalette.Indigo,
                    onCheckedChange = viewModel::setUninstallBlocked,
                )
                ToggleSettingRow(
                    title = "Silence Distracting Notifications",
                    checked = cfg.isNotificationsBlocked,
                    accentColor = FocusPalette.Mint,
                    onCheckedChange = viewModel::setNotificationsBlocked,
                )
            }
        }

        // 4. Focus Music
        if (uiState.musicCatalog.isNotEmpty()) {
            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = FocusPalette.Cyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Ambient Soundscape",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.musicCatalog.forEach { track ->
                            val selected = track.id == cfg.selectedMusicId
                            StatusPillBadge(
                                text = track.title,
                                accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                containerColor = if (selected) FocusPalette.Cyan else FocusPalette.ElevatedSurface,
                                borderColor = if (selected) FocusPalette.Cyan else FocusPalette.BorderHairline,
                                onClick = { viewModel.selectMusicTrack(track) },
                            )
                        }
                    }
                }
            }
        }

        // 5. YouTube Restrictions
        item {
            val ytShortsBlocked = uiState.restrictions.any {
                it.restrictionType == AppRestrictionType.YOUTUBE_SHORTS.name && it.isEnabled
            }
            val ytStudyMode = uiState.restrictions.any {
                it.restrictionType == AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS.name && it.isEnabled
            }
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "YouTube Focus Filters",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ToggleSettingRow(
                    title = "Block YouTube Shorts",
                    checked = ytShortsBlocked,
                    accentColor = FocusPalette.Mint,
                    onCheckedChange = { viewModel.toggleYouTubeRestriction(AppRestrictionType.YOUTUBE_SHORTS, it) },
                )
                ToggleSettingRow(
                    title = "YouTube Study Mode",
                    checked = ytStudyMode,
                    accentColor = FocusPalette.Mint,
                    onCheckedChange = { viewModel.toggleYouTubeRestriction(AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS, it) },
                )
            }
        }

        // 5b. Focus Mode Blocked Apps
        item {
            val ytControl = uiState.allowedApps
                .firstOrNull { it.appId == "com.google.android.youtube" }
                ?.accessControl
                ?.let { AppAccessControl.fromString(it) }
                ?: AppAccessControl.BLOCKED
            val blockedCount = uiState.allowedApps.count { it.accessControl == AppAccessControl.BLOCKED.name }
            BentoCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Focus Mode Blocked Apps",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$blockedCount apps blocked · YouTube: ${ytControl.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    StatusPillBadge(
                        text = "Manage",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        onClick = { showFocusAppsDialog = true },
                    )
                }
            }
        }

        // 6. Recent Sessions
        if (uiState.recentSessions.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Sessions",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            items(uiState.recentSessions.take(6), key = { it.id }) { session ->
                BentoCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${session.mode} · ${session.status}",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            val elapsed = (session.endTime ?: System.currentTimeMillis()) - session.startTime
                            Text(
                                text = "Span ${formatDurationMillis(elapsed.coerceAtLeast(0L))}",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (session.scheduleId != null) {
                            StatusPillBadge(
                                text = "Scheduled",
                                accentColor = FocusPalette.Indigo,
                                containerColor = FocusPalette.IndigoContainer,
                                borderColor = FocusPalette.IndigoBorder,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFocusAppsDialog) {
        FocusBlockedAppsDialog(
            uiState = uiState,
            onCycleAccess = viewModel::cycleAppAccess,
            onSetAccess = viewModel::setAppAccessControl,
            onDismiss = { showFocusAppsDialog = false },
        )
    }
}

@Composable
private fun AfterFocusCelebrationModal(
    result: AfterSessionResult,
    todayTotalFocusMs: Long,
    dailyGoalMins: Int,
    todaySessionCount: Int,
    tagLabel: String,
    onSaveStampUri: (Uri, String, StudyStampShape) -> Unit,
    onSaveStampBitmap: (Bitmap, String, StudyStampShape) -> Unit,
    onSaveNotes: (String) -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    var notes by remember { mutableStateOf("") }
    var selectedShape by remember { mutableStateOf(StudyStampShape.SCALLOPED) }
    var selectedFlowMood by remember { mutableStateOf("Deep Flow") }
    var stampSaved by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showStampPickerDialog by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onSaveStampUri(uri, notes, selectedShape)
            stampSaved = true
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            onSaveStampBitmap(bmp, notes, selectedShape)
            stampSaved = true
        }
    }
    val goalMs = dailyGoalMins.coerceAtLeast(1) * 60_000L
    val goalPct = ((todayTotalFocusMs.toFloat() / goalMs.toFloat()) * 100f).toInt().coerceIn(0, 100)
    val remainingGoalMs = (goalMs - todayTotalFocusMs).coerceAtLeast(0L)
    val focusScore = (62 + (goalPct * 0.35f).toInt()).coerceIn(64, 99)
    val scoreDelta = ((result.sessionFocusMs / 600_000L).toInt()).coerceIn(2, 12)
    val bankedHeadline = if (result.sessionFocusMs >= 60_000L) {
        "${formatDurationMillis(result.sessionFocusMs)} of Deep Work Banked"
    } else {
        result.headline
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(FocusPalette.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Frameless Luminous Geometric Emblem + Headline + Amber Rhythm Pill
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LuminousFocusEmblem(size = 96.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = bankedHeadline,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.headlineLarge,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (!result.noGoalConfigured) {
                        StatusPillBadge(
                            text = "${result.percentOfGoal}% of daily goal · Rhythm alive",
                            accentColor = FocusPalette.Gold,
                            containerColor = FocusPalette.GoldContainer,
                            borderColor = FocusPalette.GoldBorder,
                            showDot = true,
                        )
                    }
                }
            }

            // 2. 2-Up Bento Metric Row (FOCUS SCORE + TODAY TOTAL — 1:1 with Stitch 04)
            if (!result.noGoalConfigured) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "FOCUS SCORE",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "$focusScore",
                                    color = FocusPalette.TextPrimary,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 32.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Text(
                                    text = "+$scoreDelta",
                                    color = FocusPalette.Mint,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }

                        BentoCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "TODAY TOTAL",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = formatDurationMillis(todayTotalFocusMs),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 28.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (remainingGoalMs == 0L) {
                                    "$todaySessionCount sessions · Goal met"
                                } else {
                                    "$todaySessionCount sessions · ${formatDurationMillis(remainingGoalMs)} left"
                                },
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 3. Daily Goal Progress Bar Card (Sage -> Warm Amber gradient)
                item {
                    BentoCard(
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Daily Goal · ${dailyGoalMins / 60}h %02dm".format(dailyGoalMins % 60),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "$goalPct%",
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(FocusPalette.ElevatedSurface),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((goalPct / 100f).coerceIn(0.06f, 1f))
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(FocusPalette.Mint, FocusPalette.Gold),
                                        ),
                                    ),
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (remainingGoalMs == 0L) {
                                "Daily goal reached — baseline permanently strengthened"
                            } else {
                                "Every focused minute rewires your baseline"
                            },
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                item {
                    BentoCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "No goal for today",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You focused ${formatDurationMillis(result.sessionFocusMs)} this session (total today ${formatDurationMillis(todayTotalFocusMs)}).",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // 4. V2 Metacognitive Flow State Check-In ("How did your mind feel?")
            item {
                BentoCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Text(
                        text = "How did your mind feel?",
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Deep Flow", "Steady", "Restless").forEach { moodLabel ->
                            val selected = selectedFlowMood == moodLabel
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedFlowMood = moodLabel },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) FocusPalette.MintContainer else FocusPalette.ElevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) FocusPalette.Mint else Color.White.copy(alpha = 0.06f),
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = moodLabel,
                                        color = if (selected) FocusPalette.Mint else FocusPalette.TextSecondary,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Unified Tag + Study Stamp + Session Log Card (1:1 with Stitch 04)
            item {
                BentoCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPillBadge(
                            text = "#$tagLabel",
                            accentColor = Color(0xFFD5DAFF),
                            containerColor = FocusPalette.IndigoContainer,
                            borderColor = FocusPalette.IndigoBorder,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Session tag",
                            tint = FocusPalette.TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showStampPickerDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = FocusPalette.ElevatedSurface,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Add Study Stamp",
                                        tint = if (stampSaved) FocusPalette.Mint else FocusPalette.TextSecondary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (stampSaved) "Study Stamp Saved ✓" else "Add Study Stamp Photo",
                                color = if (stampSaved) FocusPalette.Mint else FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Text(
                            text = when (selectedShape) {
                                StudyStampShape.SCALLOPED -> "Scalloped · Circle"
                                StudyStampShape.CIRCLE -> "Circle · Ticket"
                                StudyStampShape.TICKET -> "Ticket · Square"
                                StudyStampShape.SQUARE -> "Square · Scalloped"
                            },
                            color = FocusPalette.TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val shapes = StudyStampShape.entries
                                    selectedShape = shapes[(shapes.indexOf(selectedShape) + 1) % shapes.size]
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = {
                            Text(
                                text = "Log what you finished...",
                                color = FocusPalette.TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FocusPalette.Indigo,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.07f),
                            focusedContainerColor = FocusPalette.ElevatedSurface,
                            unfocusedContainerColor = FocusPalette.ElevatedSurface,
                            focusedTextColor = FocusPalette.TextPrimary,
                            unfocusedTextColor = FocusPalette.TextPrimary,
                        ),
                    )
                }
            }

            if (result.sessionAppsCount > 0) {
                item {
                    BentoCard(
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Productive apps", color = FocusPalette.Mint, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = formatDurationMillis(result.productiveAppUsageMs),
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            )
                        }
                        if (result.distractingAppUsageMs > 0L) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Other apps", color = FocusPalette.Coral, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = formatDurationMillis(result.distractingAppUsageMs),
                                    color = FocusPalette.TextPrimary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                }
            }

            // 6. Bottom Action Row (Discard | Bank Session)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Discard",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showDiscardConfirm = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )

                    SilkAlabasterButton(
                        text = "Bank Session",
                        onClick = {
                            val combinedNote = buildString {
                                append("[$selectedFlowMood]")
                                if (notes.isNotBlank()) {
                                    append(" ")
                                    append(notes.trim())
                                }
                            }
                            onSaveNotes(combinedNote)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showStampPickerDialog) {
        AlertDialog(
            onDismissRequest = { showStampPickerDialog = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Add Study Stamp Photo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choose frame shape:", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            StudyStampShape.SCALLOPED to "Scalloped",
                            StudyStampShape.CIRCLE to "Circle",
                            StudyStampShape.TICKET to "Ticket",
                        ).forEach { (shapeEnum, label) ->
                            val selected = selectedShape == shapeEnum
                            StatusPillBadge(
                                text = label,
                                accentColor = if (selected) FocusPalette.Mint else FocusPalette.TextSecondary,
                                containerColor = if (selected) FocusPalette.MintContainer else FocusPalette.ElevatedSurface,
                                borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                                onClick = { selectedShape = shapeEnum },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusPillBadge(
                            text = "Take Photo",
                            accentColor = FocusPalette.SilkAlabasterInk,
                            containerColor = FocusPalette.SilkAlabaster,
                            borderColor = FocusPalette.SilkAlabaster,
                            onClick = {
                                showStampPickerDialog = false
                                cameraLauncher.launch(null)
                            },
                        )
                        StatusPillBadge(
                            text = "Pick Gallery",
                            accentColor = FocusPalette.Indigo,
                            containerColor = FocusPalette.IndigoContainer,
                            borderColor = FocusPalette.IndigoBorder,
                            onClick = {
                                showStampPickerDialog = false
                                galleryLauncher.launch("image/*")
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStampPickerDialog = false }) {
                    Text("Close", color = FocusPalette.TextSecondary)
                }
            },
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            containerColor = FocusPalette.CardSurface,
            titleContentColor = FocusPalette.TextPrimary,
            textContentColor = FocusPalette.TextSecondary,
            title = { Text("Discard session?") },
            text = { Text("All focus time and progress from this session will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
                    },
                ) {
                    Text("Discard", color = FocusPalette.Coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Cancel", color = FocusPalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = FocusPalette.TextSecondary,
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = FocusPalette.ElevatedSurface,
                border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMinus),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease",
                        tint = FocusPalette.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Text(
                text = valueText,
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.width(42.dp),
                textAlign = TextAlign.Center,
            )

            Surface(
                shape = CircleShape,
                color = FocusPalette.ElevatedSurface,
                border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlus),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase",
                        tint = FocusPalette.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = FocusPalette.TextPrimary,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        NocturnalSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentColor = accentColor,
        )
    }
}

private fun formatClockCountdown(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
private fun HoldToStopButton(
    label: String,
    onHoldCompleted: () -> Unit,
    holdDurationMs: Long = 2000L,
    height: androidx.compose.ui.unit.Dp = 52.dp,
) {
    val haptic = LocalHapticFeedback.current
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val start = System.currentTimeMillis()
            while (isHolding && progress < 1f) {
                val elapsed = System.currentTimeMillis() - start
                progress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                if (progress >= 1f) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onHoldCompleted()
                    isHolding = false
                    break
                }
                delay(16L)
            }
        } else {
            progress = 0f
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0x1AE87584),
        border = BorderStroke(1.dp, FocusPalette.CoralBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        tryAwaitRelease()
                        isHolding = false
                    },
                )
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(progress)
                        .height(height)
                        .background(FocusPalette.Coral.copy(alpha = 0.22f)),
                )
            }
            // Exact Stitch 02 subtle hairline hold-progress track along base
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(FocusPalette.Coral.copy(alpha = 0.15f)),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(2.dp)
                            .background(FocusPalette.Coral),
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = FocusPalette.Coral,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (isHolding) "Keep holding..." else label,
                    color = FocusPalette.Coral,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FocusBlockedAppsDialog(
    uiState: FocusUiState,
    onCycleAccess: (String, AppAccessControl) -> Unit,
    onSetAccess: (String, AppAccessControl) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val appNamesById = remember(uiState.installedApps) {
        uiState.installedApps.associate { it.appId to it.appName }
    }
    val accessById = remember(uiState.allowedApps) {
        uiState.allowedApps.associate { it.appId to AppAccessControl.fromString(it.accessControl) }
    }
    val allEntries = remember(uiState.allowedApps, uiState.installedApps, search) {
        val ids = (uiState.allowedApps.map { it.appId } + uiState.installedApps.map { it.appId }).distinct()
        val q = search.trim()
        ids.map { id ->
            val label = appNamesById[id]?.takeIf { it.isNotBlank() }
                ?: id.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            val access = accessById[id] ?: AppAccessControl.ALLOWED
            Triple(id, label, access)
        }.filter { (id, label, _) ->
            q.isEmpty() || label.contains(q, ignoreCase = true) || id.contains(q, ignoreCase = true)
        }.sortedWith(
            compareBy<Triple<String, String, AppAccessControl>>(
                { it.first != "com.google.android.youtube" },
                { it.third.ordinal },
                { it.second.lowercase() },
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FocusPalette.CardSurface,
        titleContentColor = FocusPalette.TextPrimary,
        textContentColor = FocusPalette.TextSecondary,
        title = { Text("Focus Mode App Rules") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Tap an app pill to cycle Blocked -> Study Only -> Allowed.",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                FocusTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search apps...",
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(allEntries.take(80), key = { it.first }) { (appId, label, access) ->
                        val accent = when (access) {
                            AppAccessControl.BLOCKED -> FocusPalette.Coral
                            AppAccessControl.RESTRICTED -> FocusPalette.Gold
                            AppAccessControl.ALLOWED -> FocusPalette.Mint
                        }
                        val container = when (access) {
                            AppAccessControl.BLOCKED -> FocusPalette.CoralContainer
                            AppAccessControl.RESTRICTED -> FocusPalette.GoldContainer
                            AppAccessControl.ALLOWED -> FocusPalette.MintContainer
                        }
                        val border = when (access) {
                            AppAccessControl.BLOCKED -> FocusPalette.CoralBorder
                            AppAccessControl.RESTRICTED -> FocusPalette.GoldBorder
                            AppAccessControl.ALLOWED -> FocusPalette.MintBorder
                        }
                        val badgeText = when (access) {
                            AppAccessControl.BLOCKED -> "Blocked"
                            AppAccessControl.RESTRICTED -> "Study Only"
                            AppAccessControl.ALLOWED -> "Allowed"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(FocusPalette.ElevatedSurface)
                                .clickable {
                                    onCycleAccess(appId, access)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = label,
                                    color = FocusPalette.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = appId,
                                    color = FocusPalette.TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StatusPillBadge(
                                text = badgeText,
                                accentColor = accent,
                                containerColor = container,
                                borderColor = border,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = FocusPalette.Mint)
            }
        },
    )
}

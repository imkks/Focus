package com.focus.app.feature.limits

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
import androidx.lifecycle.lifecycleScope
import com.focus.app.core.coach.AICoachDatabaseHelper
import com.focus.app.core.coach.CoachSelectionResult
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.limits.AppLimitEngine
import com.focus.app.core.limits.LimitRepository
import com.focus.app.core.limits.OverlayAction
import com.focus.app.core.limits.SnoozeChip
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.monitor.ForegroundAppDetector
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.usage.formatDurationMillis
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min

/**
 * Intervention overlay Activity for App Reminder snooze chips, Doom-Scroll wait countdown,
 * Emergency Use (5m), and Ignore Limit ("Continue for 10 more mins").
 */
@AndroidEntryPoint
class OverlayActivity : ComponentActivity() {

    @Inject lateinit var limitRepository: LimitRepository
    @Inject lateinit var appLimitDao: AppLimitDao
    @Inject lateinit var appLimitEngine: AppLimitEngine
    @Inject lateinit var aiCoachHelper: AICoachDatabaseHelper
    @Inject lateinit var monitorStateHolder: MonitorStateHolder
    @Inject lateinit var foregroundAppDetector: ForegroundAppDetector
    @Inject lateinit var prefs: SharedPreferences

    companion object {
        private const val EXTRA_APP_ID = "extra_app_id"
        private const val EXTRA_ACTION = "extra_action"
        private const val EXTRA_TODAY_USAGE_MS = "extra_today_usage_ms"
        private const val EXTRA_LIMIT_LEFT_MS = "extra_limit_left_ms"
        private const val EXTRA_WAIT_SECS = "extra_wait_secs"
        private const val EXTRA_IGNORE_ACTIVE = "extra_ignore_active"

        fun createIntent(
            context: Context,
            appId: String,
            action: OverlayAction,
            todayUsageMs: Long,
            limitLeftMs: Long,
            openWaitTimeSecs: Int,
            isIgnoreLimitActive: Boolean,
        ): Intent {
            return Intent(context, OverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_APP_ID, appId)
                putExtra(EXTRA_ACTION, action.name)
                putExtra(EXTRA_TODAY_USAGE_MS, todayUsageMs)
                putExtra(EXTRA_LIMIT_LEFT_MS, limitLeftMs)
                putExtra(EXTRA_WAIT_SECS, openWaitTimeSecs)
                putExtra(EXTRA_IGNORE_ACTIVE, isIgnoreLimitActive)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            goHomeAndFinish()
        }
        renderIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        monitorStateHolder.isOverlayCurrentlyVisible = true
    }

    override fun onPause() {
        monitorStateHolder.isOverlayCurrentlyVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        monitorStateHolder.isOverlayCurrentlyVisible = false
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderIntent(intent)
    }

    private fun renderIntent(intent: Intent) {
        val appId = intent.getStringExtra(EXTRA_APP_ID).orEmpty()
        val actionName = intent.getStringExtra(EXTRA_ACTION) ?: OverlayAction.SHOW_GAME_OVERLAY.name
        val action = runCatching { OverlayAction.valueOf(actionName) }.getOrDefault(OverlayAction.SHOW_GAME_OVERLAY)
        val todayUsageMs = intent.getLongExtra(EXTRA_TODAY_USAGE_MS, 0L)
        val limitLeftMs = intent.getLongExtra(EXTRA_LIMIT_LEFT_MS, 0L)
        val waitSecs = intent.getIntExtra(EXTRA_WAIT_SECS, 0)
        val ignoreActive = intent.getBooleanExtra(EXTRA_IGNORE_ACTIVE, false)
        val chips = appLimitEngine.computeSnoozeChips(limitLeftMs, ignoreActive)

        setContent {
            FocusTheme {
                var euLeft by remember { mutableStateOf(0) }
                var limitMins by remember { mutableStateOf(0) }
                var coachPrompt by remember { mutableStateOf<CoachSelectionResult?>(null) }
                LaunchedEffect(appId) {
                    val limit = appLimitDao.getByAppId(appId)
                    if (limit != null) {
                        euLeft = max(0, limit.euTotal - limit.euToday)
                        limitMins = limit.appLimitMins
                    }
                    coachPrompt = aiCoachHelper.getCoachPromptForApp(
                        appId = appId,
                        usageMins = (todayUsageMs / 60_000L).toInt(),
                    )
                }

                OverlayContent(
                    appId = appId,
                    action = action,
                    todayUsageMs = todayUsageMs,
                    limitLeftMs = limitLeftMs,
                    limitMins = limitMins,
                    openWaitTimeSecs = waitSecs,
                    euLeft = euLeft,
                    chips = chips,
                    coachPrompt = coachPrompt,
                    onLaunchCoachApp = { pkg ->
                        if (pkg.startsWith("LINK:")) {
                            val link = pkg.removePrefix("LINK:")
                            val intent = if (link.startsWith("http", ignoreCase = true)) {
                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link))
                            } else {
                                Intent(this@OverlayActivity, com.focus.app.MainActivity::class.java)
                            }
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            runCatching { startActivity(intent) }
                            finish()
                        } else {
                            packageManager.getLaunchIntentForPackage(pkg)?.let { launchIntent ->
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(launchIntent)
                                finish()
                            }
                        }
                    },
                    onRateCoach = { msg, liked ->
                        lifecycleScope.launch { aiCoachHelper.recordFeedback(msg, liked) }
                    },
                    onSelectSnooze = { mins ->
                        lifecycleScope.launch {
                            val clampedMins = if (limitLeftMs > 0L) {
                                min(mins, max(1, (limitLeftMs / 60_000L).toInt()))
                            } else {
                                mins
                            }
                            limitRepository.applySnooze(appId, clampedMins)
                            if (action == OverlayAction.SHOW_GAME_REGA_OVERLAY) {
                                prefs.edit().putLong(
                                    FocusMonitorService.KEY_REGA_OVERLAY_EXPIRY,
                                    System.currentTimeMillis() + FocusDefaults.REGA_OVERLAY_COOLDOWN_MS,
                                ).apply()
                            }
                            foregroundAppDetector.invalidateCache()
                            monitorStateHolder.lastOverlayLaunchTs = System.currentTimeMillis()
                            finish()
                        }
                    },
                    onEmergencyUse = {
                        lifecycleScope.launch {
                            limitRepository.useEmergencyUse(appId)
                            foregroundAppDetector.invalidateCache()
                            monitorStateHolder.lastOverlayLaunchTs = System.currentTimeMillis()
                            finish()
                        }
                    },
                    onIgnoreLimit = {
                        lifecycleScope.launch {
                            limitRepository.applyIgnoreLimit(appId)
                            foregroundAppDetector.invalidateCache()
                            monitorStateHolder.lastOverlayLaunchTs = System.currentTimeMillis()
                            finish()
                        }
                    },
                    onCloseApp = { goHomeAndFinish() },
                )
            }
        }
    }

    private fun goHomeAndFinish() {
        foregroundAppDetector.invalidateCache()
        monitorStateHolder.lastOverlayLaunchTs = System.currentTimeMillis()
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayContent(
    appId: String,
    action: OverlayAction,
    todayUsageMs: Long,
    limitLeftMs: Long,
    limitMins: Int,
    openWaitTimeSecs: Int,
    euLeft: Int,
    chips: List<SnoozeChip>,
    coachPrompt: CoachSelectionResult?,
    onLaunchCoachApp: (String) -> Unit,
    onRateCoach: (String, Boolean) -> Unit,
    onSelectSnooze: (Int) -> Unit,
    onEmergencyUse: () -> Unit,
    onIgnoreLimit: () -> Unit,
    onCloseApp: () -> Unit,
) {
    val shortAppName = appId.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { "App" }
    val breathTargetSecs = openWaitTimeSecs.coerceAtLeast(4)
    var breathRemainingSecs by remember(appId, openWaitTimeSecs) { mutableIntStateOf(breathTargetSecs) }
    var selectedIntention by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(appId, breathTargetSecs) {
        breathRemainingSecs = breathTargetSecs
        while (breathRemainingSecs > 0) {
            delay(1_000L)
            breathRemainingSecs -= 1
        }
    }
    val breathReady = breathRemainingSecs <= 0

    val infinite = rememberInfiniteTransition(label = "urgeBreath")
    val breathScale by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbScale",
    )

    val sereneAura = Brush.radialGradient(
        colors = listOf(
            FocusPalette.Cyan.copy(alpha = 0.11f),
            FocusPalette.Mint.copy(alpha = 0.05f),
            FocusPalette.Canvas,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .background(sereneAura)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Calm Frosted Status Pill
        StatusPillBadge(
            text = when (action) {
                OverlayAction.SHOW_LE_OVERLAY -> "MINDFUL PAUSE · DAILY LIMIT"
                OverlayAction.SHOW_GAME_REGA_OVERLAY -> "MINDFUL PAUSE · CHECK-IN"
                else -> "MINDFUL PAUSE · BREATHE"
            },
            accentColor = FocusPalette.TextPrimary,
            containerColor = FocusPalette.CardSurface.copy(alpha = 0.85f),
            borderColor = Color.White.copy(alpha = 0.08f),
            showDot = true,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Desaturated Monochrome App Cue Tile (Extinguishes Pavlovian color-cue craving)
        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FocusPalette.ElevatedSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = shortAppName,
                        tint = FocusPalette.TextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = FocusPalette.CardSurface,
                border = BorderStroke(1.dp, FocusPalette.BorderSpecular),
                modifier = Modifier.size(22.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = FocusPalette.TextSecondary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Expanding 4-Second Physiological Breathing Orb
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.34f * breathScale
                drawCircle(
                    color = FocusPalette.Cyan.copy(alpha = 0.14f),
                    radius = r * 1.42f,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = FocusPalette.Mint.copy(alpha = 0.22f),
                    radius = r * 1.2f,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FocusPalette.Cyan.copy(alpha = 0.26f),
                            FocusPalette.Mint.copy(alpha = 0.16f),
                            FocusPalette.CardSurface.copy(alpha = 0.8f),
                        ),
                    ),
                    radius = r,
                )
                drawCircle(
                    color = FocusPalette.Mint.copy(alpha = 0.45f),
                    radius = r,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
            Text(
                text = if (breathReady) "Notice the urge" else "Inhale slowly",
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live Breath Countdown Pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = FocusPalette.CardSurface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (breathReady) FocusPalette.Mint else FocusPalette.Cyan),
                )
                Text(
                    text = if (breathReady) "Breath complete" else "${breathRemainingSecs}s",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4. Non-Judgmental Metacognitive Reflection Card
        BentoCard(
            containerColor = FocusPalette.CardSurface,
            borderColor = FocusPalette.BorderHairline,
            contentPadding = PaddingValues(18.dp),
        ) {
            val bubbleMessage = coachPrompt?.message
                ?: "${formatDurationMillis(todayUsageMs)} spent on $shortAppName today. What are you looking for right now?"
            var typedChars by remember(bubbleMessage, action) {
                mutableIntStateOf(
                    if (action == OverlayAction.SHOW_GAME_REGA_OVERLAY) 0 else bubbleMessage.length,
                )
            }
            LaunchedEffect(bubbleMessage, action) {
                if (action == OverlayAction.SHOW_GAME_REGA_OVERLAY) {
                    typedChars = 0
                    for (i in 1..bubbleMessage.length) {
                        typedChars = i
                        delay(20L)
                    }
                } else {
                    typedChars = bubbleMessage.length
                }
            }
            Text(
                text = bubbleMessage.take(typedChars.coerceAtMost(bubbleMessage.length)),
                color = FocusPalette.TextPrimary,
                style = MaterialTheme.typography.bodyLarge,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 1-Tap Metacognitive Intention Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Message", "Quick break", "Just bored").forEach { option ->
                    val selected = selectedIntention == option
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedIntention = option },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) FocusPalette.SurfaceControl else FocusPalette.ElevatedSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) FocusPalette.Cyan else Color.White.copy(alpha = 0.07f),
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option,
                                color = if (selected) FocusPalette.TextPrimary else FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            val ctaPkg = coachPrompt?.action?.resolvedPackage
            val ctaLink = coachPrompt?.action?.link
            if (coachPrompt?.action != null && coachPrompt.action.text.isNotBlank() && (ctaPkg != null || !ctaLink.isNullOrBlank())) {
                Spacer(modifier = Modifier.height(10.dp))
                StatusPillBadge(
                    text = coachPrompt.action.text,
                    accentColor = FocusPalette.Mint,
                    containerColor = FocusPalette.MintContainer,
                    borderColor = FocusPalette.MintBorder,
                    onClick = {
                        if (ctaPkg != null) {
                            onLaunchCoachApp(ctaPkg)
                        } else if (!ctaLink.isNullOrBlank()) {
                            onLaunchCoachApp("LINK:$ctaLink")
                        }
                    },
                )
            }

            if (coachPrompt != null && !coachPrompt.isWelcome && !coachPrompt.isMoneyPrompt) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUpOffAlt,
                        contentDescription = "Helpful",
                        tint = FocusPalette.TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRateCoach(coachPrompt.message, true) },
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ThumbDownOffAlt,
                        contentDescription = "Not Helpful",
                        tint = FocusPalette.TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRateCoach(coachPrompt.message, false) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = FocusPalette.BorderHairline, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Daily allowance",
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = buildString {
                        append(formatDurationMillis(todayUsageMs))
                        if (limitMins > 0) append(" / ${limitMins}m")
                    },
                    color = FocusPalette.Coral,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val ratio = if (limitMins > 0) {
                (todayUsageMs.toFloat() / (limitMins * 60_000f)).coerceIn(0.05f, 1f)
            } else {
                1f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(FocusPalette.ElevatedSurface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FocusPalette.Coral),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 5. Friction-Asymmetry Action Area
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SilkAlabasterButton(
                text = "Return to Focus",
                onClick = onCloseApp,
            )

            Text(
                text = "Keep your focus rhythm intact",
                color = FocusPalette.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
            )

            var showEuConfirm by remember { mutableStateOf(false) }
            var showIgnoreConfirm by remember { mutableStateOf(false) }

            if (action == OverlayAction.SHOW_LE_OVERLAY) {
                if (euLeft > 0) {
                    Text(
                        text = if (breathReady) {
                            "Continue for 5m · $euLeft left"
                        } else {
                            "Continue for 5m after breath completes · $euLeft left"
                        },
                        color = if (breathReady) FocusPalette.TextSecondary else FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = breathReady) { showEuConfirm = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                } else {
                    Text(
                        text = if (breathReady) {
                            "Ignore limit for 10m"
                        } else {
                            "Ignore limit available after breath completes"
                        },
                        color = if (breathReady) FocusPalette.Coral else FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = breathReady) { showIgnoreConfirm = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            } else {
                Text(
                    text = if (!breathReady) {
                        "Pause for ${breathRemainingSecs}s before choosing a reminder"
                    } else {
                        "How long will you use $shortAppName?"
                    },
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chips.forEach { chip ->
                        SnoozeChipButton(
                            chip = chip,
                            waitGateEnabled = !breathReady,
                            onClick = { onSelectSnooze(chip.minutes) },
                        )
                    }
                }
            }

            if (showEuConfirm) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showEuConfirm = false },
                    containerColor = FocusPalette.CardSurface,
                    titleContentColor = FocusPalette.TextPrimary,
                    textContentColor = FocusPalette.TextSecondary,
                    title = { Text("Use Emergency Bypass?") },
                    text = {
                        Text(
                            "Open $shortAppName for 5 minutes? You have $euLeft emergency uses left today (your streak will not reset).",
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                showEuConfirm = false
                                onEmergencyUse()
                            },
                        ) {
                            Text("Open for 5m", color = FocusPalette.Gold)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showEuConfirm = false }) {
                            Text("Keep Closed", color = FocusPalette.Mint)
                        }
                    },
                )
            }

            if (showIgnoreConfirm) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showIgnoreConfirm = false },
                    containerColor = FocusPalette.CardSurface,
                    titleContentColor = FocusPalette.TextPrimary,
                    textContentColor = FocusPalette.TextSecondary,
                    title = { Text("Ignore Today's Limit?") },
                    text = {
                        Text(
                            "Continuing for 10 more minutes will immediately reset your $shortAppName limit streak to 0 days.",
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                showIgnoreConfirm = false
                                onIgnoreLimit()
                            },
                        ) {
                            Text("Ignore & Reset Streak", color = FocusPalette.Coral)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { showIgnoreConfirm = false }) {
                            Text("Stay on Track", color = FocusPalette.Mint)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SnoozeChipButton(
    chip: SnoozeChip,
    waitGateEnabled: Boolean,
    onClick: () -> Unit,
) {
    var progress by remember(chip.minutes, waitGateEnabled) {
        mutableFloatStateOf(if (waitGateEnabled) 1.0f else 0.0f)
    }

    LaunchedEffect(chip.minutes, waitGateEnabled) {
        if (waitGateEnabled) {
            val steps = 20
            val stepDelay = chip.waitTimeMillis / steps
            for (i in steps downTo 0) {
                progress = i / steps.toFloat()
                if (i > 0) delay(stepDelay)
            }
        }
    }

    val unlocked = !waitGateEnabled || progress <= 0.03f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (unlocked) FocusPalette.ElevatedSurface else FocusPalette.CardSurface,
            border = BorderStroke(1.dp, if (unlocked) FocusPalette.MintBorder else FocusPalette.BorderHairline),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(enabled = unlocked, onClick = onClick),
        ) {
            Text(
                text = "${chip.minutes}m",
                color = if (unlocked) FocusPalette.TextPrimary else FocusPalette.TextMuted,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (waitGateEnabled && !unlocked) {
            LinearProgressIndicator(
                progress = { progress },
                color = FocusPalette.Coral,
                trackColor = FocusPalette.ElevatedSurface,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(width = 48.dp, height = 3.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
        }
    }
}

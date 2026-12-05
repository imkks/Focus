package com.focus.app.feature.limits

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Path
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
    val warmGlow = Brush.radialGradient(
        colors = listOf(
            FocusPalette.Coral.copy(alpha = 0.14f),
            FocusPalette.Canvas,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .background(warmGlow)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Top Pill Badge
        StatusPillBadge(
            text = when (action) {
                OverlayAction.SHOW_LE_OVERLAY -> "BLOCK APPS · DAILY LIMIT"
                OverlayAction.SHOW_GAME_REGA_OVERLAY -> "REALITY CHECK · PAUSE"
                else -> "MINDFUL CHECK-IN"
            },
            accentColor = FocusPalette.Coral,
            containerColor = FocusPalette.CoralContainer,
            borderColor = FocusPalette.CoralBorder,
            showDot = true,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Rega Mascot + App Lock Badge
        Box(contentAlignment = Alignment.BottomEnd) {
            RegaMascotVector(
                size = 112.dp,
                mood = RegaMood.HAPPY,
                showHalo = true,
            )
            Surface(
                shape = CircleShape,
                color = FocusPalette.CardSurface,
                border = BorderStroke(1.5.dp, FocusPalette.Gold),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = FocusPalette.Gold,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 3. Elevated Speech Bubble (#1B222D) with upward pointer to Rega
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(width = 20.dp, height = 10.dp)) {
                val pointer = Path().apply {
                    moveTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = pointer, color = FocusPalette.ElevatedSurface)
            }
            BentoCard(
                containerColor = FocusPalette.ElevatedSurface,
                borderColor = FocusPalette.BorderHairline,
                contentPadding = PaddingValues(18.dp),
            ) {
            val bubbleMessage = coachPrompt?.message
                ?: "You have spent ${formatDurationMillis(todayUsageMs)} on $shortAppName today. Close it now to protect your focus streak!"
            var typedChars by remember(bubbleMessage, action) {
                androidx.compose.runtime.mutableIntStateOf(
                    if (action == OverlayAction.SHOW_GAME_REGA_OVERLAY) 0 else bubbleMessage.length,
                )
            }
            LaunchedEffect(bubbleMessage, action) {
                if (action == OverlayAction.SHOW_GAME_REGA_OVERLAY) {
                    typedChars = 0
                    for (i in 1..bubbleMessage.length) {
                        typedChars = i
                        kotlinx.coroutines.delay(20L)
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
                Spacer(modifier = Modifier.height(10.dp))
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
                            .size(20.dp)
                            .clickable { onRateCoach(coachPrompt.message, true) },
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ThumbDownOffAlt,
                        contentDescription = "Not Helpful",
                        tint = FocusPalette.TextMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onRateCoach(coachPrompt.message, false) },
                    )
                }
            }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. Breathing Countdown & Daily Limit BentoCard
        BentoCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (openWaitTimeSecs > 0) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .border(2.dp, FocusPalette.Mint, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${openWaitTimeSecs}s",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Text(
                        text = "Take a deep breath before you decide",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = "Mindful check before opening $shortAppName",
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = FocusPalette.BorderHairline, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Daily $shortAppName limit",
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = buildString {
                        append(formatDurationMillis(todayUsageMs))
                        if (limitMins > 0) append(" / ${limitMins}m")
                    },
                    color = FocusPalette.Gold,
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
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(FocusPalette.ElevatedSurface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(FocusPalette.Coral, FocusPalette.Gold),
                            ),
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 5. Primary Silk Alabaster CTA + Emergency / Snooze Options
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SilkAlabasterButton(
                text = "Close $shortAppName",
                onClick = onCloseApp,
            )

            var showEuConfirm by remember { mutableStateOf(false) }
            var showIgnoreConfirm by remember { mutableStateOf(false) }

            if (action == OverlayAction.SHOW_LE_OVERLAY) {
                if (euLeft > 0) {
                    Text(
                        text = "Open for 5 mins ($euLeft emergency uses left)",
                        color = FocusPalette.Coral,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showEuConfirm = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    Text(
                        text = "Emergency use grants 5 mins (your streak stays safe)",
                        color = FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else {
                    Text(
                        text = "Ignore Limit for 10 mins (resets streak)",
                        color = FocusPalette.Coral,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showIgnoreConfirm = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            } else {
                Text(
                    text = if (openWaitTimeSecs > 0) {
                        "Choose a mindful reminder (lock countdown active)"
                    } else {
                        "How long will you use $shortAppName?"
                    },
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    chips.forEach { chip ->
                        SnoozeChipButton(
                            chip = chip,
                            waitGateEnabled = openWaitTimeSecs > 0,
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

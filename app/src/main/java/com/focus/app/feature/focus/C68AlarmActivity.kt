package com.focus.app.feature.focus

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.focus.app.MainActivity
import com.focus.app.core.focus.FocusAlarmReceiver
import com.focus.app.core.focus.FocusAlarmScheduler
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.permissions.FocusPermissionGate
import com.focus.app.core.permissions.PermissionGateRequest
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Full-screen scheduled Focus Alarm UI (Regain C68 Alarm parity) with swipe-to-start,
 * 10m Snooze, and Skip Today actions.
 */
@AndroidEntryPoint
class C68AlarmActivity : ComponentActivity() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var permissionManager: PermissionManager

    private var startHandled = false
    @Inject lateinit var soundEffectsManager: com.focus.app.core.media.FocusSoundEffectsManager

    companion object {
        private const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        private const val EXTRA_SCHEDULE_NAME = "extra_schedule_name"
        private const val EXTRA_DURATION_MS = "extra_duration_ms"

        fun createIntent(
            context: Context,
            scheduleId: Long,
            scheduleName: String,
            durationMs: Long,
        ): Intent {
            return Intent(context, C68AlarmActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(EXTRA_SCHEDULE_NAME, scheduleName)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)
                ?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onCreate(savedInstanceState)
        soundEffectsManager.playScheduleAlarm()

        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
        val scheduleName = intent.getStringExtra(EXTRA_SCHEDULE_NAME) ?: "Scheduled Focus"
        val durationMs = intent.getLongExtra(EXTRA_DURATION_MS, 25 * 60_000L)
        val durationMins = (durationMs / 60_000L).coerceAtLeast(1L)

        setContent {
            FocusTheme {
                var slideProgress by remember { mutableFloatStateOf(0f) }
                val nowTime = remember {
                    SimpleDateFormat("h:mm a", Locale.US).format(Date())
                }
                val glow = Brush.radialGradient(
                    colors = listOf(FocusPalette.Indigo.copy(alpha = 0.25f), FocusPalette.Canvas),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FocusPalette.Canvas)
                        .background(glow)
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusPillBadge(
                        text = "FOCUS SCHEDULE ALARM · $nowTime",
                        accentColor = FocusPalette.Cyan,
                        containerColor = FocusPalette.CyanContainer,
                        borderColor = FocusPalette.CyanBorder,
                        showDot = true,
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RegaMascotVector(size = 120.dp, mood = RegaMood.CHEERING, showHalo = true)
                        Spacer(modifier = Modifier.height(18.dp))
                        BentoCard(contentPadding = PaddingValues(22.dp)) {
                            Text(
                                text = scheduleName,
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${durationMins} min Focus Sanctuary ready to start",
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoCard(
                            containerColor = FocusPalette.ElevatedSurface,
                            borderColor = FocusPalette.MintBorder,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = if (slideProgress >= 0.85f) "Starting Focus..." else "Slide right to start timer >>>",
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Slider(
                                value = slideProgress,
                                onValueChange = { v ->
                                    slideProgress = v
                                    if (v >= 0.90f) {
                                        startFocusFromAlarm(scheduleId, durationMs)
                                    }
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = FocusPalette.SilkAlabaster,
                                    activeTrackColor = FocusPalette.Mint,
                                    inactiveTrackColor = FocusPalette.CardSurface,
                                ),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            TextButton(
                                onClick = {
                                    // Snooze 10m via alarm scheduler or re-post delayed reminder
                                    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                    lifecycleScope.launch {
                                        val am = getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
                                        val piIntent = Intent(this@C68AlarmActivity, FocusAlarmReceiver::class.java).apply {
                                            action = FocusAlarmScheduler.ACTION_SCHEDULE_START
                                            putExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
                                            putExtra(FocusAlarmScheduler.EXTRA_SCHEDULE_NAME, scheduleName)
                                            putExtra(FocusAlarmScheduler.EXTRA_DURATION_MS, durationMs)
                                        }
                                        val pi = android.app.PendingIntent.getBroadcast(
                                            this@C68AlarmActivity,
                                            scheduleId.toInt() + 888,
                                            piIntent,
                                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
                                        )
                                        am?.setAndAllowWhileIdle(
                                            android.app.AlarmManager.RTC_WAKEUP,
                                            System.currentTimeMillis() + 600_000L,
                                            pi,
                                        )
                                        finish()
                                    }
                                },
                            ) {
                                Text("Snooze 10m", color = FocusPalette.Gold)
                            }
                            TextButton(
                                onClick = {
                                    lifecycleScope.launch {
                                        if (scheduleId > 0L) {
                                            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                            focusRepository.skipScheduleDate(scheduleId, todayKey)
                                        }
                                        finish()
                                    }
                                },
                            ) {
                                Text("Skip Today", color = FocusPalette.Coral)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startFocusFromAlarm(scheduleId: Long, durationMs: Long) {
        // Slider fires repeatedly past the threshold; handle once.
        if (startHandled) return
        startHandled = true
        lifecycleScope.launch {
            if (focusRepository.getActiveSession() == null) {
                val schedule = scheduleId.takeIf { it > 0L }
                    ?.let { focusRepository.getSchedule(it) }
                val gate = FocusPermissionGate.evaluate(
                    permissionManager.getSnapshot(),
                    PermissionGateRequest(
                        mode = FocusMode.STOPWATCH,
                        isScheduled = true,
                        notificationsBlocked = schedule?.isNotificationsBlocked
                            ?: focusRepository.getConfig().isNotificationsBlocked,
                    ),
                )
                if (!gate.canStart) {
                    // Do not start unshielded; send the user into Focus,
                    // where starting from Planner shows the fix dialog.
                    FocusAlarmReceiver.postAlertNotification(
                        context = this@C68AlarmActivity,
                        title = "Focus didn't start",
                        message = "Missing " +
                            gate.missingRequired.joinToString(", ") { it.label } +
                            ". Open Focus to fix permissions, then start the session.",
                    )
                } else {
                    focusRepository.startSessionFromConfig(
                        scheduleId = scheduleId.takeIf { it > 0L },
                        overrideDurationMs = durationMs.takeIf { it > 0L },
                    )
                }
            }
            val main = Intent(this@C68AlarmActivity, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(main)
            finish()
        }
    }
}

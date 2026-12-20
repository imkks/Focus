package com.focus.app.feature.permissions

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.permissions.GuidedPermissionType
import com.focus.app.core.permissions.OemPermissionGuide
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Translucent step-guide overlay that floats above Android System Settings immediately after
 * launching Usage Access, Display Over Apps, Accessibility, Notification Access, or Battery settings.
 */
@AndroidEntryPoint
class PermissionStepsOverlayActivity : ComponentActivity() {

    @Inject lateinit var permissionManager: PermissionManager
    @Inject lateinit var permissionGrantWatcher: PermissionGrantWatcher

    companion object {
        private const val EXTRA_PERMISSION_TYPE = "extra_permission_type"

        fun createIntent(context: Context, type: GuidedPermissionType): Intent {
            return Intent(context, PermissionStepsOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_PERMISSION_TYPE, type.name)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val typeName = intent.getStringExtra(EXTRA_PERMISSION_TYPE) ?: GuidedPermissionType.ACCESSIBILITY.name
        val type = runCatching { GuidedPermissionType.valueOf(typeName) }.getOrDefault(GuidedPermissionType.ACCESSIBILITY)
        val guide = OemPermissionGuide.stepsFor(type)

        setContent {
            FocusTheme {
                val grantedType by permissionGrantWatcher.lastGrantedPermission.collectAsStateWithLifecycle()
                LaunchedEffect(grantedType) {
                    if (grantedType == type) {
                        finish()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() },
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                        shape = RoundedCornerShape(26.dp),
                        color = FocusPalette.CardSurface,
                        border = BorderStroke(1.dp, FocusPalette.MintBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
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
                                    RegaMascotVector(size = 44.dp, mood = RegaMood.HAPPY)
                                    Column {
                                        StatusPillBadge(
                                            text = "OEM Guide · ${guide.deviceLabel}",
                                            accentColor = FocusPalette.Mint,
                                            containerColor = FocusPalette.MintContainer,
                                            borderColor = FocusPalette.MintBorder,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Enable ${type.label}",
                                            color = FocusPalette.TextPrimary,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }

                            BentoCard(
                                containerColor = FocusPalette.ElevatedSurface,
                                borderColor = FocusPalette.BorderHairline,
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    guide.steps.forEachIndexed { idx, stepText ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(FocusPalette.IndigoContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    color = FocusPalette.Indigo,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                )
                                            }
                                            Text(
                                                text = stepText,
                                                color = FocusPalette.TextPrimary,
                                                style = MaterialTheme.typography.bodyLarge,
                                            )
                                        }
                                    }
                                }
                            }

                            if (guide.miuiExtraSteps.isNotEmpty()) {
                                BentoCard(
                                    containerColor = FocusPalette.GoldContainer.copy(alpha = 0.45f),
                                    borderColor = FocusPalette.GoldBorder,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "MIUI / Xiaomi Extra Requirements",
                                            color = FocusPalette.Gold,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                        guide.miuiExtraSteps.forEach { miuiStep ->
                                            Text(
                                                text = "• $miuiStep",
                                                color = FocusPalette.TextPrimary,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }

                            if (guide.restrictedSettingsHint != null) {
                                BentoCard(
                                    containerColor = FocusPalette.CyanContainer.copy(alpha = 0.55f),
                                    borderColor = FocusPalette.CyanBorder,
                                    cornerRadius = 14.dp,
                                    contentPadding = PaddingValues(12.dp),
                                    onClick = {
                                        runCatching {
                                            startActivity(
                                                permissionManager.appDetailsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                            finish()
                                        }
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = FocusPalette.Cyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column {
                                            Text(
                                                text = guide.restrictedSettingsHint,
                                                color = FocusPalette.TextSecondary,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Tap here to open App Info",
                                                color = FocusPalette.Cyan,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }
                                }
                            }

                            SilkAlabasterButton(
                                text = "Got it — Tap Settings",
                                onClick = { finish() },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Starts watching the target permission for automatic return to Focus once granted,
 * launches the Android System Settings page cleanly without stealing focus back,
 * and shows a concise Toast reminder with the OEM-specific steps.
 */
fun launchGuidedPermission(
    context: Context,
    permissionManager: PermissionManager,
    watcher: PermissionGrantWatcher,
    type: GuidedPermissionType,
) {
    val targetIntent = when (type) {
        GuidedPermissionType.USAGE_ACCESS -> permissionManager.usageAccessIntent()
        GuidedPermissionType.OVERLAY -> permissionManager.overlayIntent()
        GuidedPermissionType.ACCESSIBILITY -> permissionManager.accessibilityIntent()
        GuidedPermissionType.NOTIFICATION_LISTENER -> permissionManager.notificationListenerIntent()
        GuidedPermissionType.EXACT_ALARMS -> permissionManager.exactAlarmIntent()
        GuidedPermissionType.BATTERY -> permissionManager.batteryOptimizationIntent()
        GuidedPermissionType.FULL_SCREEN_INTENT -> permissionManager.fullScreenIntentSettingsIntent()
    }

    watcher.startWatching(type)
    runCatching {
        targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(targetIntent)
    }

    val guide = OemPermissionGuide.stepsFor(type)
    Toast.makeText(
        context,
        "${guide.deviceLabel}: ${guide.steps.joinToString(" → ")}",
        Toast.LENGTH_LONG,
    ).show()
}

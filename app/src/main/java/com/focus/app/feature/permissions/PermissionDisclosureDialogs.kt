package com.focus.app.feature.permissions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import com.focus.app.core.permissions.GuidedPermissionType
import com.focus.app.core.permissions.OemPermissionGuide
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

enum class ProminentDisclosureType(
    val guidedType: GuidedPermissionType,
    val title: String,
    val badge: String,
    val whatIsAccessed: String,
    val whyItIsNeeded: String,
    val privacyAssurance: String,
) {
    ACCESSIBILITY(
        guidedType = GuidedPermissionType.ACCESSIBILITY,
        title = "Accessibility Service Disclosure",
        badge = "ON-DEVICE SHIELD",
        whatIsAccessed = "Focus inspects only the active foreground app package name, browser address bar domain/URL, and visible Shorts/Reels or YouTube Study Mode UI elements.",
        whyItIsNeeded = "Needed solely to detect and block user-selected Reels/Shorts feeds, distraction websites, non-study YouTube videos, and split-screen/uninstall bypass attempts.",
        privacyAssurance = "Zero screen content, keystrokes, or personal messages are ever recorded, stored externally, or shared. Focus has no internet access.",
    ),
    USAGE_ACCESS(
        guidedType = GuidedPermissionType.USAGE_ACCESS,
        title = "Usage Access Disclosure",
        badge = "SCREEN-TIME STATS",
        whatIsAccessed = "Focus reads app launch and foreground duration events locally from Android UsageStatsManager.",
        whyItIsNeeded = "Needed to calculate your daily screen time, distracting vs. productive breakdown, phone unlocks, and per-app daily limit timers.",
        privacyAssurance = "All usage statistics stay 100% locally in your private app database on this device.",
    ),
    OVERLAY(
        guidedType = GuidedPermissionType.OVERLAY,
        title = "Display Over Apps Disclosure",
        badge = "MINDFUL PAUSE",
        whatIsAccessed = "Allows Focus to render calm pause and limit-reached screens on top of distracting apps you choose to restrict.",
        whyItIsNeeded = "Needed to display your breathing countdown, Rega reminder, and Daily Limit / Focus Sanctuary lock screen when a blocked app opens.",
        privacyAssurance = "Focus only draws overlays during user-configured blocks and never intercepts passwords or system dialogs.",
    ),
    NOTIFICATION_LISTENER(
        guidedType = GuidedPermissionType.NOTIFICATION_LISTENER,
        title = "Notification Access Disclosure",
        badge = "OFFLINE BATCHING",
        whatIsAccessed = "Reads notification titles and package sources locally while Notification Batching or Focus silencing is turned on.",
        whyItIsNeeded = "Needed to hold distracting alerts in your private Digest Inbox until your scheduled digest times (e.g., 09:00, 13:00, 17:00, 22:00).",
        privacyAssurance = "Notifications never leave your device and are automatically cleared after 48 hours.",
    ),
}

@Composable
fun ProminentDisclosureDialog(
    type: ProminentDisclosureType,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
) {
    val guide = OemPermissionGuide.stepsFor(type.guidedType)

    Dialog(onDismissRequest = onDecline) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = FocusPalette.CardSurface,
            border = BorderStroke(1.dp, FocusPalette.BorderHairline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPillBadge(
                        text = type.badge,
                        accentColor = FocusPalette.Mint,
                        containerColor = FocusPalette.MintContainer,
                        borderColor = FocusPalette.MintBorder,
                        leadingIcon = Icons.Rounded.Shield,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = FocusPalette.Mint,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Text(
                    text = type.title,
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )

                BentoCard(
                    containerColor = FocusPalette.ElevatedSurface,
                    borderColor = FocusPalette.BorderHairline,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = "What Focus accesses",
                        color = FocusPalette.Cyan,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = type.whatIsAccessed,
                        color = FocusPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Why it is needed",
                        color = FocusPalette.Indigo,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = type.whyItIsNeeded,
                        color = FocusPalette.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = type.privacyAssurance,
                        color = FocusPalette.Mint,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                BentoCard(
                    containerColor = FocusPalette.IndigoContainer.copy(alpha = 0.45f),
                    borderColor = FocusPalette.IndigoBorder,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Text(
                        text = "Steps on your ${guide.deviceLabel} device",
                        color = FocusPalette.Indigo,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    guide.steps.forEachIndexed { idx, stepText ->
                        Text(
                            text = "${idx + 1}. $stepText",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                SilkAlabasterButton(
                    text = "Agree & Open Settings",
                    onClick = onAgree,
                )

                TextButton(
                    onClick = onDecline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Not Now",
                        color = FocusPalette.TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

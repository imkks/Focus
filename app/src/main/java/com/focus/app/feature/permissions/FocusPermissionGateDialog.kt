package com.focus.app.feature.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.focus.app.core.permissions.FocusPermission
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.focus.PermissionGateAction
import com.focus.app.feature.focus.PermissionGateUiState
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

private fun disclosureFor(permission: FocusPermission): ProminentDisclosureType? = when (permission) {
    FocusPermission.ACCESSIBILITY -> ProminentDisclosureType.ACCESSIBILITY
    FocusPermission.USAGE_ACCESS -> ProminentDisclosureType.USAGE_ACCESS
    FocusPermission.OVERLAY -> ProminentDisclosureType.OVERLAY
    FocusPermission.NOTIFICATION_LISTENER -> ProminentDisclosureType.NOTIFICATION_LISTENER
    else -> null
}

/**
 * Gate shown before start/resume when required shield permissions are
 * missing (or only warnings, which can be continued past), and as a
 * degraded-protection warning if a required permission is revoked
 * mid-session. Fix actions reuse the disclosure + guided Settings flow;
 * Post Notifications uses the runtime permission launcher. Returning to
 * the app re-checks via ON_RESUME in the host and continues automatically.
 */
@Composable
fun FocusPermissionGateDialog(
    gate: PermissionGateUiState,
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher?,
    onContinueAnyway: () -> Unit,
    onDismiss: () -> Unit,
    onEndSession: () -> Unit,
    onRecheck: () -> Unit,
) {
    val context = LocalContext.current
    var pendingDisclosure by remember { mutableStateOf<ProminentDisclosureType?>(null) }

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onRecheck() }

    fun fix(permission: FocusPermission) {
        val disclosure = disclosureFor(permission)
        when {
            disclosure != null -> pendingDisclosure = disclosure
            permission == FocusPermission.POST_NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching {
                        context.startActivity(
                            permissionManager.appNotificationsIntent()
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
            permission.guidedType != null && permissionGrantWatcher != null -> {
                launchGuidedPermission(
                    context,
                    permissionManager,
                    permissionGrantWatcher,
                    permission.guidedType,
                )
            }
            permission.guidedType != null -> {
                val intent = when (permission) {
                    FocusPermission.EXACT_ALARMS -> permissionManager.exactAlarmIntent()
                    FocusPermission.BATTERY -> permissionManager.batteryOptimizationIntent()
                    FocusPermission.FULL_SCREEN_INTENT ->
                        permissionManager.fullScreenIntentSettingsIntent()
                    else -> permissionManager.appDetailsIntent()
                }
                runCatching {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    val isDegraded = gate.action == PermissionGateAction.DEGRADED
    val title = when {
        isDegraded -> "Protection is degraded"
        gate.action == PermissionGateAction.START -> "Permissions needed to start"
        else -> "Permissions needed to resume"
    }
    val body = when {
        isDegraded ->
            "A required shield permission was turned off during this session, " +
                "so blocking may not work. Fix it to restore protection, " +
                "continue unprotected, or end the session."
        gate.result.canStart ->
            "Your shields are ready. These optional permissions make the " +
                "session more reliable — fix them or start anyway."
        else ->
            "Without these, the session would look active while blocking " +
                "silently fails. Grant them and Focus will continue automatically."
    }

    Dialog(onDismissRequest = onDismiss) {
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
                StatusPillBadge(
                    text = if (isDegraded) "SHIELD WARNING" else "PERMISSION CHECK",
                    accentColor = FocusPalette.Gold,
                    containerColor = FocusPalette.GoldContainer,
                    borderColor = FocusPalette.BorderHairline,
                    showDot = true,
                )
                Text(
                    text = title,
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = body,
                    color = FocusPalette.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )

                gate.result.missingRequired.forEach { permission ->
                    PermissionGateRow(
                        permission = permission,
                        required = true,
                        onFix = { fix(permission) },
                    )
                }
                gate.result.missingWarnings.forEach { permission ->
                    PermissionGateRow(
                        permission = permission,
                        required = false,
                        onFix = { fix(permission) },
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                when {
                    isDegraded -> {
                        SilkAlabasterButton(
                            text = "Continue unprotected",
                            onClick = onDismiss,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onRecheck) {
                                Text("Check again", color = FocusPalette.TextSecondary)
                            }
                            TextButton(onClick = onEndSession) {
                                Text("End session", color = FocusPalette.Gold)
                            }
                        }
                    }
                    gate.result.canStart -> {
                        SilkAlabasterButton(
                            text = when (gate.action) {
                                PermissionGateAction.START -> "Start anyway"
                                else -> "Resume anyway"
                            },
                            onClick = onContinueAnyway,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Not now", color = FocusPalette.TextSecondary)
                            }
                            TextButton(onClick = onRecheck) {
                                Text("Check again", color = FocusPalette.TextSecondary)
                            }
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    if (gate.action == PermissionGateAction.START) {
                                        "Cancel start"
                                    } else {
                                        "Stay paused"
                                    },
                                    color = FocusPalette.TextSecondary,
                                )
                            }
                            TextButton(onClick = onRecheck) {
                                Text("Check again", color = FocusPalette.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    val disclosure = pendingDisclosure
    if (disclosure != null) {
        ProminentDisclosureDialog(
            type = disclosure,
            onAgree = {
                pendingDisclosure = null
                if (permissionGrantWatcher != null) {
                    launchGuidedPermission(
                        context,
                        permissionManager,
                        permissionGrantWatcher,
                        disclosure.guidedType,
                    )
                } else {
                    val intent = when (disclosure.guidedType) {
                        com.focus.app.core.permissions.GuidedPermissionType.USAGE_ACCESS ->
                            permissionManager.usageAccessIntent()
                        com.focus.app.core.permissions.GuidedPermissionType.OVERLAY ->
                            permissionManager.overlayIntent()
                        com.focus.app.core.permissions.GuidedPermissionType.ACCESSIBILITY ->
                            permissionManager.accessibilityIntent()
                        com.focus.app.core.permissions.GuidedPermissionType.NOTIFICATION_LISTENER ->
                            permissionManager.notificationListenerIntent()
                        else -> permissionManager.appDetailsIntent()
                    }
                    runCatching {
                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            },
            onDecline = { pendingDisclosure = null },
        )
    }
}

@Composable
private fun PermissionGateRow(
    permission: FocusPermission,
    required: Boolean,
    onFix: () -> Unit,
) {
    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = permission.label,
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = permission.whyNeeded,
                    color = FocusPalette.TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = if (required) "Required" else "Recommended",
                    color = if (required) FocusPalette.Gold else FocusPalette.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = onFix) {
                Text("Fix", color = FocusPalette.Mint, fontWeight = FontWeight.Bold)
            }
        }
    }
}

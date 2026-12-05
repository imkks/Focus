package com.focus.app.feature.blocking

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme

/**
 * Intervention screen shown when anti-bypass protections block uninstall, device-admin deactivation,
 * split-screen, or floating-window bypass attempts.
 */
class BlockProtectionActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_REASON = "extra_reason"

        fun createIntent(context: Context, reason: String): Intent {
            return Intent(context, BlockProtectionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_REASON, reason)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Strict Protection Active"
        setContent {
            FocusTheme {
                val glow = Brush.radialGradient(
                    colors = listOf(FocusPalette.Indigo.copy(alpha = 0.16f), FocusPalette.Canvas),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FocusPalette.Canvas)
                        .background(glow)
                        .statusBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    StatusPillBadge(
                        text = "STRICT ANTI-BYPASS GUARD",
                        accentColor = FocusPalette.Indigo,
                        containerColor = FocusPalette.IndigoContainer,
                        borderColor = FocusPalette.IndigoBorder,
                        leadingIcon = Icons.Rounded.Shield,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    RegaMascotVector(size = 104.dp, mood = RegaMood.HAPPY, showHalo = true)
                    Spacer(modifier = Modifier.height(16.dp))
                    BentoCard(
                        containerColor = FocusPalette.ElevatedSurface,
                        borderColor = FocusPalette.BorderHairline,
                        contentPadding = PaddingValues(20.dp),
                    ) {
                        Text(
                            text = reason,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Bypassing restrictions via Settings, Uninstall, Split-Screen, or Floating Windows is blocked.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    SilkAlabasterButton(
                        text = "Return to Focus",
                        onClick = { finish() },
                    )
                }
            }
        }
    }
}

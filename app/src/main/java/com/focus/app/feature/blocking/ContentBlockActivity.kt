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
import androidx.lifecycle.lifecycleScope
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Intervention screen for Shorts/Reels blocking, Website blocking, and YouTube/Browser Study Mode.
 */
@AndroidEntryPoint
class ContentBlockActivity : ComponentActivity() {

    @Inject lateinit var blockingDao: BlockingDao

    companion object {
        const val KIND_SHORTS = "SHORTS"
        const val KIND_WEBSITE = "WEBSITE"
        const val KIND_PM_YT = "PM_YT"
        const val KIND_PM_WEBSITE = "PM_WEBSITE"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_APP_ID = "extra_app_id"
        private const val EXTRA_KIND = "extra_kind"
        private const val EXTRA_TARGET = "extra_target"

        fun createIntent(
            context: Context,
            title: String,
            subtitle: String,
            appId: String,
            blockKind: String,
            targetValue: String,
        ): Intent {
            return Intent(context, ContentBlockActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_APP_ID, appId)
                putExtra(EXTRA_KIND, blockKind)
                putExtra(EXTRA_TARGET, targetValue)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Content Blocked"
        val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_SHORTS
        val target = intent.getStringExtra(EXTRA_TARGET).orEmpty()

        setContent {
            FocusTheme {
                val glow = Brush.radialGradient(
                    colors = listOf(FocusPalette.Coral.copy(alpha = 0.14f), FocusPalette.Canvas),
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
                        text = when (kind) {
                            KIND_SHORTS -> "SHORTS & REELS SHIELD"
                            KIND_WEBSITE -> "WEBSITE BLOCKER"
                            else -> "STUDY MODE GUARD"
                        },
                        accentColor = FocusPalette.Coral,
                        containerColor = FocusPalette.CoralContainer,
                        borderColor = FocusPalette.CoralBorder,
                        showDot = true,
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
                            text = title,
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = subtitle,
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    SilkAlabasterButton(
                        text = "Back to Focus",
                        onClick = { goHome() },
                    )
                    if ((kind == KIND_PM_YT || kind == KIND_PM_WEBSITE) && target.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        StatusPillBadge(
                            text = "Mark \"$target\" as Study Allowlist",
                            accentColor = FocusPalette.Mint,
                            containerColor = FocusPalette.MintContainer,
                            borderColor = FocusPalette.MintBorder,
                            onClick = { allowTargetAndFinish(kind, target) },
                        )
                    }
                }
            }
        }
    }

    private fun allowTargetAndFinish(kind: String, target: String) {
        val now = System.currentTimeMillis()
        lifecycleScope.launch {
            if (kind == KIND_PM_WEBSITE) {
                blockingDao.upsertAllowedWebsite(PMAllowedWebsiteEntity(domainName = target, createdAt = now))
            } else if (kind == KIND_PM_YT) {
                blockingDao.upsertChannelMeta(
                    ProductiveModeChannelMetaEntity(
                        channelId = "",
                        keyWord = target,
                        channelHandle = if (target.startsWith("@")) target else "",
                        subscriberCount = 0L,
                        thumbnailUrl = "",
                        createdAt = now,
                        isProductive = true,
                    ),
                )
            }
            finish()
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }
}

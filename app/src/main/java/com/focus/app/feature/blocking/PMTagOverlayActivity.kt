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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.PMWhitelistedKeywordEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
import com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity
import com.focus.app.core.database.entity.ProductiveModeTagEntity
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette
import com.focus.app.ui.theme.FocusTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Interactive Study Mode tagging overlay allowing quick channel classification
 * (Productive vs Distracting) and keyword/domain allowlisting.
 */
@AndroidEntryPoint
class PMTagOverlayActivity : ComponentActivity() {

    @Inject lateinit var blockingDao: BlockingDao

    companion object {
        private const val EXTRA_APP_ID = "extra_app_id"
        private const val EXTRA_CHANNEL = "extra_channel"
        private const val EXTRA_DOMAIN = "extra_domain"

        fun createIntent(
            context: Context,
            appId: String,
            channelName: String,
            domain: String,
        ): Intent {
            return Intent(context, PMTagOverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_APP_ID, appId)
                putExtra(EXTRA_CHANNEL, channelName)
                putExtra(EXTRA_DOMAIN, domain)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appId = intent.getStringExtra(EXTRA_APP_ID).orEmpty()
        val channelName = intent.getStringExtra(EXTRA_CHANNEL).orEmpty()
        val domain = intent.getStringExtra(EXTRA_DOMAIN).orEmpty()

        setContent {
            FocusTheme {
                var keywordInput by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FocusPalette.Canvas.copy(alpha = 0.96f))
                        .statusBarsPadding()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BentoCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = "Classify Study Content",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val subject = channelName.ifBlank { domain }.ifBlank { appId }
                        Text(
                            text = "Detected: $subject",
                            color = FocusPalette.Cyan,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        if (channelName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatusPillBadge(
                                    text = "Productive Channel",
                                    accentColor = FocusPalette.Mint,
                                    containerColor = FocusPalette.MintContainer,
                                    borderColor = FocusPalette.MintBorder,
                                    onClick = {
                                        lifecycleScope.launch {
                                            val now = System.currentTimeMillis()
                                            blockingDao.upsertChannelMeta(
                                                ProductiveModeChannelMetaEntity(
                                                    channelId = channelName,
                                                    keyWord = channelName,
                                                    channelHandle = if (channelName.startsWith("@")) channelName else "",
                                                    subscriberCount = 0L,
                                                    thumbnailUrl = "",
                                                    createdAt = now,
                                                    isProductive = true,
                                                ),
                                            )
                                            finish()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPillBadge(
                                    text = "Distracting",
                                    accentColor = FocusPalette.Coral,
                                    containerColor = FocusPalette.CoralContainer,
                                    borderColor = FocusPalette.CoralBorder,
                                    onClick = {
                                        lifecycleScope.launch {
                                            val now = System.currentTimeMillis()
                                            blockingDao.upsertChannelMeta(
                                                ProductiveModeChannelMetaEntity(
                                                    channelId = channelName,
                                                    keyWord = channelName,
                                                    channelHandle = if (channelName.startsWith("@")) channelName else "",
                                                    subscriberCount = 0L,
                                                    thumbnailUrl = "",
                                                    createdAt = now,
                                                    isProductive = false,
                                                ),
                                            )
                                            finish()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        if (domain.isNotBlank()) {
                            StatusPillBadge(
                                text = "Allow Domain ($domain) for Study",
                                accentColor = FocusPalette.Mint,
                                containerColor = FocusPalette.MintContainer,
                                borderColor = FocusPalette.MintBorder,
                                onClick = {
                                    lifecycleScope.launch {
                                        blockingDao.upsertAllowedWebsite(
                                            PMAllowedWebsiteEntity(
                                                domainName = domain,
                                                createdAt = System.currentTimeMillis(),
                                            ),
                                        )
                                        finish()
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        OutlinedTextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            label = { Text("Whitelist study keyword (e.g. calculus)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        SilkAlabasterButton(
                            text = "Add Study Keyword",
                            onClick = {
                                val kw = keywordInput.trim()
                                if (kw.isNotEmpty()) {
                                    lifecycleScope.launch {
                                        val now = System.currentTimeMillis()
                                        blockingDao.upsertAllowedKeyword(
                                            ProductiveModeAllowedKeywordEntity(keyWord = kw, createdAt = now),
                                        )
                                        blockingDao.upsertWhitelistedKeyword(
                                            PMWhitelistedKeywordEntity(keyWord = kw, createdAt = now),
                                        )
                                        if (appId.isNotBlank()) {
                                            blockingDao.upsertPmTag(
                                                ProductiveModeTagEntity(
                                                    appId = appId,
                                                    keyWord = kw,
                                                    tag = "productive",
                                                    createdAt = now,
                                                    updatedAt = now,
                                                ),
                                            )
                                        }
                                        finish()
                                    }
                                } else {
                                    finish()
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { finish() }) {
                            Text("Close", color = FocusPalette.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

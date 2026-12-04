package com.focus.app.feature.focus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.ui.components.SegmentedPillTabs
import com.focus.app.ui.theme.FocusPalette

@Composable
fun FocusHostScreen(
    modifier: Modifier = Modifier,
    initialSubTab: Int = 0,
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var subTabIndex by rememberSaveable { mutableIntStateOf(initialSubTab.coerceIn(0, 1)) }

    LaunchedEffect(initialSubTab) {
        subTabIndex = initialSubTab.coerceIn(0, 1)
    }

    // If a focus session is actively running, immerse directly in the Focus Sanctuary
    if (uiState.activeSession != null) {
        FocusTimerScreen(
            uiState = uiState,
            viewModel = viewModel,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Planner",
                    color = FocusPalette.TextPrimary,
                    style = MaterialTheme.typography.headlineLarge,
                )

                val selectedTrackName = uiState.musicCatalog
                    .firstOrNull { it.id == uiState.config.selectedMusicId }
                    ?.title ?: "Alarm Sound"

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = FocusPalette.CardSurface,
                    border = BorderStroke(1.dp, FocusPalette.BorderHairline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { subTabIndex = 1 },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = FocusPalette.Mint,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = selectedTrackName,
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }

            SegmentedPillTabs(
                options = listOf("Schedules", "Quick Focus"),
                selectedIndex = subTabIndex,
                onSelect = { subTabIndex = it },
                activeColor = FocusPalette.Indigo,
                activeTextColor = FocusPalette.SilkAlabasterInk,
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        when (subTabIndex) {
            0 -> SchedulesScreen(
                uiState = uiState,
                viewModel = viewModel,
                onOpenQuickFocus = { subTabIndex = 1 },
            )
            1 -> FocusTimerScreen(
                uiState = uiState,
                viewModel = viewModel,
            )
        }
    }
}

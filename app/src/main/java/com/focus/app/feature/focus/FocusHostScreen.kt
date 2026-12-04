package com.focus.app.feature.focus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun FocusHostScreen(
    modifier: Modifier = Modifier,
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var subTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Timer", "Schedules")

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTabIndex) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = subTabIndex == idx,
                    onClick = { subTabIndex = idx },
                    text = { Text(title) },
                )
            }
        }
        when (subTabIndex) {
            0 -> FocusTimerScreen(uiState = uiState, viewModel = viewModel)
            1 -> SchedulesScreen(uiState = uiState, viewModel = viewModel)
        }
    }
}

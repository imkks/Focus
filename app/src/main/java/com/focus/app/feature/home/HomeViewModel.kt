package com.focus.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.core.permissions.PermissionSnapshot
import com.focus.app.core.usage.ImpactStats
import com.focus.app.core.usage.UsageCategorySummary
import com.focus.app.core.usage.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val permissions: PermissionSnapshot,
    val summary: UsageCategorySummary,
    val unlockCount: Int,
    val impact: ImpactStats,
    val isSyncing: Boolean,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    private val permissionsFlow = MutableStateFlow(permissionManager.getSnapshot())
    private val isSyncingFlow = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        permissionsFlow,
        usageRepository.observeTodaySummary(),
        usageRepository.observeTodayUnlockCount(),
        usageRepository.observeImpactStats(),
        isSyncingFlow,
    ) { perms, summary, unlocks, impact, syncing ->
        HomeUiState(
            permissions = perms,
            summary = summary,
            unlockCount = unlocks,
            impact = impact,
            isSyncing = syncing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            permissions = permissionManager.getSnapshot(),
            summary = UsageCategorySummary(0L, 0L, 0L, 0L, 0, 0, emptyList()),
            unlockCount = 0,
            impact = ImpactStats(0, 0, 0, 0, 0, false),
            isSyncing = false,
        ),
    )

    init {
        refresh(forceRefresh = false)
    }

    fun refreshPermissions() {
        permissionsFlow.value = permissionManager.getSnapshot()
    }

    fun refresh(forceRefresh: Boolean = true) {
        refreshPermissions()
        viewModelScope.launch {
            isSyncingFlow.value = true
            runCatching {
                usageRepository.refreshAll(forceRefresh = forceRefresh)
            }
            isSyncingFlow.value = false
        }
    }
}

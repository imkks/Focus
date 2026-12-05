package com.focus.app.feature.limits

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.limits.AppLimitDifficulty
import com.focus.app.core.limits.AppLimitWithUsage
import com.focus.app.core.limits.LimitRepository
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.monitor.MonitorStateHolder
import com.focus.app.core.monitor.ProxyLauncherManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LimitsUiState(
    val isMonitorRunning: Boolean = false,
    val isProxyLauncherActive: Boolean = false,
    val limits: List<AppLimitWithUsage> = emptyList(),
    val installedApps: List<InstalledAppMetaEntity> = emptyList(),
    val suggestedLimitMins: Int = FocusDefaults.DEFAULT_APP_LIMIT_MINS,
)

@HiltViewModel
class LimitsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val limitRepository: LimitRepository,
    private val usageDao: UsageDao,
    private val monitorStateHolder: MonitorStateHolder,
    private val proxyLauncherManager: ProxyLauncherManager,
) : ViewModel() {

    private val isMonitorRunningFlow = MutableStateFlow(monitorStateHolder.isMonitorServiceRunning)
    private val isProxyActiveFlow = MutableStateFlow(proxyLauncherManager.isFocusDefaultLauncher())
    private val suggestedMinsFlow = MutableStateFlow(FocusDefaults.DEFAULT_APP_LIMIT_MINS)

    val uiState: StateFlow<LimitsUiState> = combine(
        isMonitorRunningFlow,
        isProxyActiveFlow,
        limitRepository.observeLimitsWithUsage(),
        usageDao.observeInstalledApps(),
        suggestedMinsFlow,
    ) { monitorRunning, proxyActive, limits, apps, suggested ->
        LimitsUiState(
            isMonitorRunning = monitorRunning,
            isProxyLauncherActive = proxyActive,
            limits = limits,
            installedApps = apps,
            suggestedLimitMins = suggested,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LimitsUiState(),
    )

    fun refreshServiceStates() {
        isMonitorRunningFlow.value = monitorStateHolder.isMonitorServiceRunning
        isProxyActiveFlow.value = proxyLauncherManager.isFocusDefaultLauncher()
    }

    fun toggleMonitorService() {
        if (monitorStateHolder.isMonitorServiceRunning) {
            FocusMonitorService.stop(context)
            isMonitorRunningFlow.value = false
        } else {
            FocusMonitorService.start(context)
            isMonitorRunningFlow.value = true
        }
    }

    fun loadSuggestedLimit(appId: String) {
        viewModelScope.launch {
            suggestedMinsFlow.value = limitRepository.getSuggestedLimitMins(appId)
        }
    }

    fun saveLimit(
        appId: String,
        limitMins: Int,
        difficulty: AppLimitDifficulty,
        strictMode: Boolean,
        strictDurationDays: Int? = null,
    ) {
        viewModelScope.launch {
            limitRepository.saveLimit(
                appId = appId,
                limitMins = limitMins.coerceAtLeast(1),
                difficulty = difficulty,
                strictMode = strictMode,
                strictDurationDays = strictDurationDays,
            )
            com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
            if (!monitorStateHolder.isMonitorServiceRunning) {
                runCatching { FocusMonitorService.start(context) }
                isMonitorRunningFlow.value = true
            }
        }
    }

    fun togglePause(appId: String, currentlyPaused: Boolean, pauseDurationMs: Long? = 30 * 60_000L) {
        viewModelScope.launch {
            limitRepository.togglePaused(
                appId = appId,
                pauseDurationMs = if (currentlyPaused) null else pauseDurationMs,
            )
        }
    }

    fun deleteLimit(appId: String) {
        viewModelScope.launch {
            limitRepository.deleteLimit(appId)
        }
    }

    fun openProxyLauncherChooser() {
        viewModelScope.launch {
            val chooser = proxyLauncherManager.prepareAndOpenHomeChooser()
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
        }
    }
}

package com.focus.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.focus.AppAccessControl
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.FocusScheduleEngine
import com.focus.app.core.focus.ScheduleConfigStatus
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.core.permissions.PermissionSnapshot
import com.focus.app.core.streak.DailyFocusSummary
import com.focus.app.core.streak.StudyGoalBackfillEngine
import com.focus.app.core.streak.StudyStreakEngine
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
    val todayNetFocusMs: Long = 0L,
    val dailyGoalMinutes: Int = 120,
    val currentStreak: Int = 0,
    val upcomingSchedule: FocusScheduleConfigEntity? = null,
    val batchedNotificationCount: Int = 0,
    val shieldedAppCount: Int = 0,
    val selectedQuickMinutes: Int = 45,
) {
    val focusScore: Int
        get() {
            val goalRatio = (todayNetFocusMs.toFloat() / (dailyGoalMinutes.coerceAtLeast(15) * 60_000f)).coerceIn(0f, 1f)
            val total = summary.totalUsageMillis.coerceAtLeast(1L)
            val distractingPenalty = ((summary.distractingUsageMillis.toFloat() / total) * 35f).toInt()
            val productiveBonus = ((summary.productiveUsageMillis.toFloat() / total) * 20f).toInt()
            val goalBonus = (goalRatio * 40f).toInt()
            return (55 + goalBonus + productiveBonus - distractingPenalty).coerceIn(20, 99)
        }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
    private val permissionManager: PermissionManager,
    private val focusRepository: FocusRepository,
    private val scheduleEngine: FocusScheduleEngine,
    private val growthDao: GrowthDao,
    private val backfillEngine: StudyGoalBackfillEngine,
    private val streakEngine: StudyStreakEngine,
    private val notificationDao: NotificationDao,
) : ViewModel() {

    private val permissionsFlow = MutableStateFlow(permissionManager.getSnapshot())
    private val isSyncingFlow = MutableStateFlow(false)
    private val selectedQuickMinutesFlow = MutableStateFlow(45)

    private val shieldedAppsCountFlow = focusRepository.observeAllowedApps()

    private val usageBundleFlow = combine(
        permissionsFlow,
        usageRepository.observeTodaySummary(),
        usageRepository.observeTodayUnlockCount(),
        usageRepository.observeImpactStats(),
        isSyncingFlow,
    ) { perms, summary, unlocks, impact, syncing ->
        UsageBundle(perms, summary, unlocks, impact, syncing)
    }

    private val focusBundleFlow = combine(
        focusRepository.observeTodayNetFocusMs(),
        focusRepository.observeConfig(),
        focusRepository.observeSchedules(),
        growthDao.observeCompletedDailySessionStats(),
        notificationDao.observeScheduledInbox(),
    ) { todayFocusMs, config, schedules, completedRows, inbox ->
        val goalMins = (config?.dailyStudyGoalMins ?: 120).coerceAtLeast(15)
        val todayEpoch = backfillEngine.epochDayFromMillis(System.currentTimeMillis())
        val summaries = completedRows
            .groupBy { backfillEngine.epochDayFromMillis(it.dayStartMs) }
            .mapValues { (epochDay, list) ->
                DailyFocusSummary(
                    epochDay = epochDay,
                    totalFocusMs = list.sumOf { it.netFocusMs },
                    bestSessionMs = list.maxOfOrNull { it.netFocusMs } ?: 0L,
                )
            }
        val streak = streakEngine.computeStreak(summaries, todayEpoch).currentStreak
        val nextSchedule = schedules.firstOrNull {
            ScheduleConfigStatus.fromString(it.configStatus) == ScheduleConfigStatus.ACTIVE
        }
        FocusBundle(
            todayNetFocusMs = todayFocusMs,
            dailyGoalMinutes = goalMins,
            currentStreak = streak,
            upcomingSchedule = nextSchedule,
            batchedNotificationCount = inbox.size,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        usageBundleFlow,
        focusBundleFlow,
        shieldedAppsCountFlow,
        selectedQuickMinutesFlow,
    ) { usage, focus, allowedApps, quickMins ->
        val blockedCount = allowedApps.count { it.accessControl == AppAccessControl.BLOCKED.name }
        HomeUiState(
            permissions = usage.perms,
            summary = usage.summary,
            unlockCount = usage.unlocks,
            impact = usage.impact,
            isSyncing = usage.syncing,
            todayNetFocusMs = focus.todayNetFocusMs,
            dailyGoalMinutes = focus.dailyGoalMinutes,
            currentStreak = focus.currentStreak,
            upcomingSchedule = focus.upcomingSchedule,
            batchedNotificationCount = focus.batchedNotificationCount,
            shieldedAppCount = blockedCount,
            selectedQuickMinutes = quickMins,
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

    private data class UsageBundle(
        val perms: PermissionSnapshot,
        val summary: UsageCategorySummary,
        val unlocks: Int,
        val impact: ImpactStats,
        val syncing: Boolean,
    )

    private data class FocusBundle(
        val todayNetFocusMs: Long,
        val dailyGoalMinutes: Int,
        val currentStreak: Int,
        val upcomingSchedule: FocusScheduleConfigEntity?,
        val batchedNotificationCount: Int,
    )

    init {
        viewModelScope.launch {
            focusRepository.ensureInitialized()
        }
        refresh(forceRefresh = false)
    }

    fun refreshPermissions() {
        permissionsFlow.value = permissionManager.getSnapshot()
    }

    fun selectQuickDuration(minutes: Int) {
        selectedQuickMinutesFlow.value = minutes.coerceIn(5, 180)
        viewModelScope.launch {
            focusRepository.updateConfig { it.copy(timerDurationMs = minutes * 60_000L) }
        }
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(15, 720)
        viewModelScope.launch {
            focusRepository.updateConfig { it.copy(dailyStudyGoalMins = clamped) }
        }
    }

    fun formatScheduleWindow(schedule: FocusScheduleConfigEntity): String {
        val start = scheduleEngine.formatMinutesOfDay(schedule.startMinutesOfDay)
        val end = scheduleEngine.formatMinutesOfDay((schedule.startMinutesOfDay + schedule.durationMinutes) % 1440)
        return "$start – $end · ${schedule.durationMinutes}m"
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

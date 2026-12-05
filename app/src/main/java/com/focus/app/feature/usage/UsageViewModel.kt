package com.focus.app.feature.usage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.streak.StudyGoalBackfillEngine
import com.focus.app.core.usage.AppCategory
import com.focus.app.core.usage.ImpactStats
import com.focus.app.core.usage.ResolvedAppUsageItem
import com.focus.app.core.usage.UsageCategorySummary
import com.focus.app.core.usage.UsageRepository
import com.focus.app.core.usage.WeeklyUsageComparison
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class UsageWindowRange(val label: String, val days: Int) {
    TODAY("Today", 1),
    SEVEN_DAYS("7 Days", 7),
    THIRTY_DAYS("30 Days", 30),
}

data class DailyFocusBar(
    val label: String,
    val focusMinutes: Int,
)

data class UsageUiState(
    val selectedCategory: AppCategory? = null,
    val query: String = "",
    val range: UsageWindowRange = UsageWindowRange.TODAY,
    val summary: UsageCategorySummary = UsageCategorySummary(0L, 0L, 0L, 0L, 0, 0, emptyList()),
    val unlockCount: Int = 0,
    val weeklyComparison: WeeklyUsageComparison = WeeklyUsageComparison(),
    val impact: ImpactStats = ImpactStats(0, 0, 0, 0, 0, false),
    val trendBars: List<DailyFocusBar> = emptyList(),
    val windowFocusTotalMs: Long = 0L,
    val averageDailyFocusMins: Int = 0,
    val filteredItems: List<ResolvedAppUsageItem> = emptyList(),
)

@HiltViewModel
class UsageViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
    private val growthDao: GrowthDao,
    private val backfillEngine: StudyGoalBackfillEngine,
) : ViewModel() {

    private val selectedCategoryFlow = MutableStateFlow<AppCategory?>(null)
    private val queryFlow = MutableStateFlow("")
    private val rangeFlow = MutableStateFlow(UsageWindowRange.TODAY)
    private val weeklyComparisonFlow = MutableStateFlow(com.focus.app.core.usage.WeeklyUsageComparison())

    init {
        viewModelScope.launch {
            weeklyComparisonFlow.value = usageRepository.getWeeklyComparison()
        }
    }

    private val filterTupleFlow = combine(
        selectedCategoryFlow,
        queryFlow,
        rangeFlow,
        weeklyComparisonFlow,
    ) { cat, q, range, weekly ->
        Tuple4(cat, q, range, weekly)
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UsageUiState> = rangeFlow.flatMapLatest { activeRange ->
        kotlinx.coroutines.flow.combine(
            usageRepository.observeRangeSummary(activeRange.days),
            usageRepository.observeTodayUnlockCount(),
            usageRepository.observeImpactStats(),
            growthDao.observeCompletedDailySessionStats(),
            filterTupleFlow,
        ) { summary, unlocks, impact, dailyStats, (selectedCat, query, range, weeklyCmp) ->
            val q = query.trim()
            val filtered = summary.items.filter { item ->
                (selectedCat == null || item.category == selectedCat) &&
                    (q.isEmpty() || item.appName.contains(q, ignoreCase = true) ||
                        item.appId.contains(q, ignoreCase = true))
            }

            val todayEpoch = backfillEngine.epochDayFromMillis(System.currentTimeMillis())
            val byDay = dailyStats.groupBy { backfillEngine.epochDayFromMillis(it.dayStartMs) }

            val bars = when (range) {
                UsageWindowRange.TODAY, UsageWindowRange.SEVEN_DAYS -> {
                    (-6..0).map { offset ->
                        val epoch = todayEpoch + offset
                        val mins = ((byDay[epoch]?.sumOf { it.netFocusMs } ?: 0L) / 60_000L).toInt()
                        val label = if (offset == 0) "Today" else "D$offset"
                        DailyFocusBar(label = label, focusMinutes = mins)
                    }
                }
                UsageWindowRange.THIRTY_DAYS -> {
                    listOf(-29..-22, -21..-15, -14..-8, -7..-1, 0..0).mapIndexed { idx, span ->
                        val mins = (span.sumOf { offset ->
                            byDay[todayEpoch + offset]?.sumOf { it.netFocusMs } ?: 0L
                        } / 60_000L).toInt()
                        val label = if (idx == 4) "Today" else "W${idx + 1}"
                        DailyFocusBar(label = label, focusMinutes = mins)
                    }
                }
            }

            val spanDays = if (range == UsageWindowRange.THIRTY_DAYS) 30 else 7
            val windowTotalMs = (-(spanDays - 1)..0).sumOf { offset ->
                byDay[todayEpoch + offset]?.sumOf { it.netFocusMs } ?: 0L
            }
            val avgMins = ((windowTotalMs / 60_000L) / spanDays).toInt()

            UsageUiState(
                selectedCategory = selectedCat,
                query = query,
                range = range,
                summary = summary,
                unlockCount = unlocks,
                weeklyComparison = weeklyCmp,
                impact = impact,
                trendBars = bars,
                windowFocusTotalMs = windowTotalMs,
                averageDailyFocusMins = avgMins,
                filteredItems = filtered,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UsageUiState(),
    )

    fun selectCategory(category: AppCategory?) {
        selectedCategoryFlow.value = category
    }

    fun selectRange(range: UsageWindowRange) {
        rangeFlow.value = range
    }

    fun updateQuery(query: String) {
        queryFlow.value = query
    }

    fun setAppCategory(appId: String, category: AppCategory) {
        viewModelScope.launch {
            usageRepository.setUserAppCategory(appId, category)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            usageRepository.refreshAll(forceRefresh = true)
            weeklyComparisonFlow.value = usageRepository.getWeeklyComparison()
        }
    }
}

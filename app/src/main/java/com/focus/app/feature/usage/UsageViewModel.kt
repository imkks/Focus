package com.focus.app.feature.usage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.usage.AppCategory
import com.focus.app.core.usage.ResolvedAppUsageItem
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

data class UsageUiState(
    val selectedCategory: AppCategory? = null,
    val query: String = "",
    val summary: UsageCategorySummary = UsageCategorySummary(0L, 0L, 0L, 0L, 0, 0, emptyList()),
    val filteredItems: List<ResolvedAppUsageItem> = emptyList(),
)

@HiltViewModel
class UsageViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
) : ViewModel() {

    private val selectedCategoryFlow = MutableStateFlow<AppCategory?>(null)
    private val queryFlow = MutableStateFlow("")

    val uiState: StateFlow<UsageUiState> = combine(
        usageRepository.observeTodaySummary(),
        selectedCategoryFlow,
        queryFlow,
    ) { summary, selectedCat, query ->
        val q = query.trim()
        val filtered = summary.items.filter { item ->
            (selectedCat == null || item.category == selectedCat) &&
                (q.isEmpty() || item.appName.contains(q, ignoreCase = true) ||
                    item.appId.contains(q, ignoreCase = true))
        }
        UsageUiState(
            selectedCategory = selectedCat,
            query = query,
            summary = summary,
            filteredItems = filtered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UsageUiState(),
    )

    fun selectCategory(category: AppCategory?) {
        selectedCategoryFlow.value = category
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
        }
    }
}

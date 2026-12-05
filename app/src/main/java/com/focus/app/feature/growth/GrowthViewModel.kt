package com.focus.app.feature.growth

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.coach.AICoachDatabaseHelper
import com.focus.app.core.coach.CoachSelectionResult
import com.focus.app.core.database.dao.CompletedSessionDayRow
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import com.focus.app.core.database.entity.StudyStampEntity
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.stamps.StudyStampFilter
import com.focus.app.core.stamps.StudyStampPipeline
import com.focus.app.core.stamps.StudyStampShape
import com.focus.app.core.streak.DailyFocusSummary
import com.focus.app.core.streak.StreakIconAlias
import com.focus.app.core.streak.StreakIconManager
import com.focus.app.core.streak.StudyGoalBackfillEngine
import com.focus.app.core.streak.StudyStreakEngine
import com.focus.app.core.streak.StudyStreakSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import javax.inject.Inject

data class GrowthUiState(
    val todayEpochDay: Long = 0L,
    val dailyGoalMinutes: Int = 120,
    val streakSnapshot: StudyStreakSnapshot = StudyStreakSnapshot(0, 0, 0, 2, false, null, emptyMap()),
    val recentGoals: List<DailyStudyGoalEntity> = emptyList(),
    val activeIconAlias: StreakIconAlias = StreakIconAlias.DEFAULT,
    val stamps: List<StudyStampEntity> = emptyList(),
    val coachPreview: CoachSelectionResult? = null,
    val iconStatusMessage: String = "",
)

@HiltViewModel
class GrowthViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val growthDao: GrowthDao,
    private val focusRepository: FocusRepository,
    private val backfillEngine: StudyGoalBackfillEngine,
    private val streakEngine: StudyStreakEngine,
    private val iconManager: StreakIconManager,
    private val stampPipeline: StudyStampPipeline,
    private val coachHelper: AICoachDatabaseHelper,
) : ViewModel() {

    private val coachPreviewFlow = MutableStateFlow<CoachSelectionResult?>(null)
    private val iconStatusMsgFlow = MutableStateFlow("")

    private val todayEpochDay: Long
        get() = backfillEngine.epochDayFromMillis(System.currentTimeMillis())

    init {
        viewModelScope.launch {
            runBackfillIfNeeded()
        }
    }

    private val coreStreakFlow = combine(
        growthDao.observeCompletedDailySessionStats(),
        growthDao.observeGoalsInRange(todayEpochDay - 30L, todayEpochDay),
        focusRepository.observeConfig(),
    ) { rows, recentGoals, config ->
        val goalMins = config?.dailyStudyGoalMins ?: 120
        val summaries = buildDailySummaries(rows)
        val snapshot = streakEngine.computeStreak(summaries, todayEpochDay)
        Triple(goalMins, recentGoals, snapshot)
    }

    val uiState: StateFlow<GrowthUiState> = combine(
        coreStreakFlow,
        iconManager.activeIcon,
        growthDao.observeActiveStamps(),
        coachPreviewFlow,
        iconStatusMsgFlow,
    ) { (goalMins, recentGoals, snapshot), activeIcon, stamps, coach, statusMsg ->
        GrowthUiState(
            todayEpochDay = todayEpochDay,
            dailyGoalMinutes = goalMins,
            streakSnapshot = snapshot,
            recentGoals = recentGoals,
            activeIconAlias = activeIcon,
            stamps = stamps,
            coachPreview = coach,
            iconStatusMessage = statusMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GrowthUiState(todayEpochDay = todayEpochDay),
    )

    private fun buildDailySummaries(rows: List<CompletedSessionDayRow>): Map<Long, DailyFocusSummary> {
        val groupedByDay = mutableMapOf<Long, MutableMap<Long, Long>>()
        for (row in rows) {
            val epochDay = backfillEngine.epochDayFromMillis(row.dayStartMs)
            val perSession = groupedByDay.getOrPut(epochDay) { mutableMapOf() }
            perSession[row.sessionId] = (perSession[row.sessionId] ?: 0L) + row.netFocusMs
        }
        return groupedByDay.mapValues { (epochDay, sessionTotals) ->
            DailyFocusSummary(
                epochDay = epochDay,
                bestSessionMs = sessionTotals.values.maxOrNull() ?: 0L,
                totalFocusMs = sessionTotals.values.sum(),
            )
        }
    }

    suspend fun runBackfillIfNeeded() {
        val today = todayEpochDay
        val cfg = focusRepository.getConfig()
        val maxExisting = growthDao.getMaxGoalEpochDay()
        val missing = backfillEngine.computeMissingDaysToBackfill(
            targetEpochDay = today,
            maxExistingEpochDay = maxExisting,
            defaultGoalMinutes = cfg.dailyStudyGoalMins,
        )
        if (missing.isNotEmpty()) {
            growthDao.upsertGoals(missing)
        }
    }

    fun adjustDailyGoal(deltaMins: Int) {
        viewModelScope.launch {
            val current = focusRepository.getConfig().dailyStudyGoalMins
            val next = (current + deltaMins).coerceIn(15, 720)
            focusRepository.updateConfig { it.copy(dailyStudyGoalMins = next) }
            val today = todayEpochDay
            growthDao.upsertGoal(DailyStudyGoalEntity(epochDay = today, goalMinutes = next))
            runBackfillIfNeeded()
        }
    }

    fun evaluateDynamicIcon(daysInactive: Int = 0) {
        val snapshot = uiState.value.streakSnapshot
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val chosen = iconManager.evaluateAndScheduleIcon(
            streak = snapshot,
            epochDay = todayEpochDay,
            hourOfDay = hour,
            daysInactive = daysInactive,
        )
        iconStatusMsgFlow.value = "Scheduled ${chosen.displayName} (applies cleanly on backgrounding)"
    }

    fun applyIconNow(alias: StreakIconAlias) {
        iconManager.applyIconAlias(alias)
        iconStatusMsgFlow.value = "Applied ${alias.displayName}"
    }

    fun previewCoach(appId: String, usageMins: Int, hourOfDay: Int) {
        viewModelScope.launch {
            coachPreviewFlow.value = coachHelper.getCoachPromptForApp(
                appId = appId,
                usageMins = usageMins,
                hourOfDay = hourOfDay,
                allowSmallResponses = true,
                markFirstShown = false,
            )
        }
    }

    fun rateCoach(message: String, liked: Boolean) {
        viewModelScope.launch {
            coachHelper.recordFeedback(message, liked)
        }
    }

    fun launchPackage(pkg: String) {
        runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    fun saveStampFromUri(
        uri: Uri,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
        sessionId: Long? = null,
        sessionStartMs: Long? = null,
    ) {
        viewModelScope.launch {
            stampPipeline.saveStampFromUri(uri, caption, filter, shape, borderless, sessionId, sessionStartMs)
        }
    }

    fun saveStampFromBitmap(
        bitmap: Bitmap,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
        sessionId: Long? = null,
        sessionStartMs: Long? = null,
    ) {
        viewModelScope.launch {
            stampPipeline.saveStampFromBitmap(bitmap, caption, filter, shape, borderless, sessionId, sessionStartMs)
        }
    }

    fun updateStamp(
        id: String,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
    ) {
        viewModelScope.launch {
            stampPipeline.updateStampMeta(id, caption, filter, shape, borderless)
        }
    }

    fun deleteStamp(id: String) {
        viewModelScope.launch {
            stampPipeline.deleteStamp(id)
        }
    }

    fun thumbFile(fileName: String): File = stampPipeline.thumbImageFile(fileName)

    fun fullFile(fileName: String): File = stampPipeline.fullImageFile(fileName)
}

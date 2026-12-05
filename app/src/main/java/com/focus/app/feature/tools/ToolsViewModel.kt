package com.focus.app.feature.tools

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.backup.LocalBackupManager
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.entity.FeatureStatusEntity
import com.focus.app.core.database.entity.NotificationMetaEntity
import com.focus.app.core.database.entity.NotificationUserTagEntity
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.notifications.FocusNotificationListener
import com.focus.app.core.notifications.NotificationTagEngine
import com.focus.app.core.onboarding.ExamEntry
import com.focus.app.core.onboarding.ExamSearchEngine
import com.focus.app.core.onboarding.ExamStoryItem
import com.focus.app.core.onboarding.ExamStoryStatsEngine
import com.focus.app.core.onboarding.ExamStoryStatsRoot
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

data class SelectedExamStoryUi(
    val exam: ExamEntry,
    val chanceLabel: String?,
    val appearedText: String?,
    val seatsText: String?,
)

data class ToolsUiState(
    val nbEnabled: Boolean = false,
    val inboxItems: List<NotificationMetaEntity> = emptyList(),
    val userTags: List<NotificationUserTagEntity> = emptyList(),
    val digestSlotsFormatted: String = "09:00, 13:00, 17:00, 22:00",
    val nextDigestSlot: String = "09:00",
    val examQuery: String = "",
    val totalExamCount: Int = 0,
    val examResults: List<ExamEntry> = emptyList(),
    val selectedExamStory: SelectedExamStoryUi? = null,
    val screenBucketKey: String = "h3_6",
    val projectedScreenHours: Int = 6,
    val examSavedMessage: String = "",
    val backupStatusMessage: String = "",
    val channelMetaList: List<com.focus.app.core.database.entity.NotificationChannelMetaEntity> = emptyList(),
)

@HiltViewModel
class ToolsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationDao: NotificationDao,
    private val featureStatusDao: FeatureStatusDao,
    private val focusRepository: FocusRepository,
    private val tagEngine: NotificationTagEngine,
    private val examSearchEngine: ExamSearchEngine,
    private val examStoryEngine: ExamStoryStatsEngine,
    private val backupManager: LocalBackupManager,
    private val prefs: SharedPreferences,
    private val gson: Gson,
) : ViewModel() {

    private val examQueryFlow = MutableStateFlow("")
    private val allExamsFlow = MutableStateFlow<List<ExamEntry>>(emptyList())
    private val storyStatsFlow = MutableStateFlow(ExamStoryStatsRoot())
    private val selectedExamFlow = MutableStateFlow<ExamEntry?>(null)
    private val screenBucketFlow = MutableStateFlow(
        prefs.getString(LocalBackupManager.KEY_OB_SCREEN_BUCKET, "h3_6") ?: "h3_6",
    )
    private val digestSlotsRefreshFlow = kotlinx.coroutines.flow.MutableStateFlow(0)
    private val channelMetaFlow = kotlinx.coroutines.flow.flow {
        emit(notificationDao.getAllChannelMeta())
    }
    private val examSavedMsgFlow = MutableStateFlow("")
    private val backupStatusFlow = MutableStateFlow("")

    init {
        viewModelScope.launch {
            loadOnboardingDatasets()
        }
    }

    private suspend fun loadOnboardingDatasets() = withContext(Dispatchers.IO) {
        val exams = runCatching {
            context.assets.open("seed/exams.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<ExamEntry>>() {}.type
                gson.fromJson<List<ExamEntry>>(reader, listType) ?: emptyList()
            }
        }.getOrElse { emptyList() }

        val stats = runCatching {
            context.assets.open("onboarding/exam_story_stats.json").bufferedReader().use { reader ->
                gson.fromJson(reader, ExamStoryStatsRoot::class.java) ?: ExamStoryStatsRoot()
            }
        }.getOrElse { ExamStoryStatsRoot() }

        allExamsFlow.value = exams
        storyStatsFlow.value = stats
        val savedId = prefs.getString(LocalBackupManager.KEY_OB_EXAM_ID, "").orEmpty()
        if (savedId.isNotEmpty()) {
            selectedExamFlow.value = exams.firstOrNull { it.id == savedId }
        }
    }

    private val examUiTupleFlow = combine(
        examQueryFlow,
        allExamsFlow,
        storyStatsFlow,
        selectedExamFlow,
        screenBucketFlow,
    ) { query, allExams, stats, selected, bucket ->
        val filtered = examSearchEngine.search(query, allExams, limit = 30)
        val storyUi = selected?.let { exam ->
            val statItem = findStoryStat(exam, stats.exams)
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            val chance = statItem?.let {
                if (it.hasStats) examStoryEngine.computeChanceLabel(it.appeared, it.seats, stats.chanceMaxPct) else null
            }
            val yearWord = statItem?.let { examStoryEngine.yearWord(it.sittingYear, currentYear) }
            val appeared = if (statItem?.hasStats == true && yearWord != null) {
                "${statItem.appeared} appeared $yearWord"
            } else {
                null
            }
            val seats = if (statItem?.hasStats == true) "${statItem.seats} seats" else null
            SelectedExamStoryUi(exam, chance, appeared, seats)
        }
        val hours = examStoryEngine.projectedHoursPerDay(bucket, stats.hoursByScreen)
        ExamTuple(query, allExams.size, filtered, storyUi, bucket, hours)
    }

    val uiState: StateFlow<ToolsUiState> = combine(
        featureStatusDao.observeAll(),
        notificationDao.observeScheduledInbox(),
        notificationDao.observeUserTags(),
        examUiTupleFlow,
        combine(
            examSavedMsgFlow,
            backupStatusFlow,
            digestSlotsRefreshFlow,
            channelMetaFlow,
        ) { msg, bkp, tick, chMeta ->
            ToolsExtraTuple(msg, bkp, tick, chMeta)
        },
    ) { features, inbox, userTags, examTuple, extra ->
        val nbEnabled = features.firstOrNull {
            it.featureId == NotificationTagEngine.FEATURE_NOTIFICATION_BATCHING
        }?.isEnabled == true
        val uiPrefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
        val customSlotsCsv = uiPrefs.getString(
            com.focus.app.core.notifications.DailyNotificationSendWorker.KEY_NB_SCHEDULE_SLOTS,
            null,
        )
        val parsedSlots = tagEngine.parseScheduleSlotsCsv(customSlotsCsv)
        val cal = Calendar.getInstance()
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val nextSlot = tagEngine.formatMinutesSlot(tagEngine.nextDigestMinutesOfDay(nowMins, customSlotsCsv))
        val allSlots = parsedSlots.joinToString(", ") {
            tagEngine.formatMinutesSlot(it)
        }
        ToolsUiState(
            nbEnabled = nbEnabled,
            inboxItems = inbox,
            userTags = userTags,
            digestSlotsFormatted = allSlots,
            nextDigestSlot = nextSlot,
            examQuery = examTuple.query,
            totalExamCount = examTuple.totalCount,
            examResults = examTuple.results,
            selectedExamStory = examTuple.storyUi,
            screenBucketKey = examTuple.bucket,
            projectedScreenHours = examTuple.hours,
            examSavedMessage = extra.examMsg,
            backupStatusMessage = extra.backupMsg,
            channelMetaList = extra.channels,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ToolsUiState(),
    )

    private data class ToolsExtraTuple(
        val examMsg: String,
        val backupMsg: String,
        val digestTick: Int,
        val channels: List<com.focus.app.core.database.entity.NotificationChannelMetaEntity>,
    )

    private data class ExamTuple(
        val query: String,
        val totalCount: Int,
        val results: List<ExamEntry>,
        val storyUi: SelectedExamStoryUi?,
        val bucket: String,
        val hours: Int,
    )

    private fun findStoryStat(exam: ExamEntry, map: Map<String, ExamStoryItem>): ExamStoryItem? {
        map[exam.name]?.let { return it }
        val cleanName = exam.name.lowercase().replace(Regex("[^a-z0-9]"), "")
        val cleanId = exam.id.lowercase().replace(Regex("[^a-z0-9]"), "")
        return map.entries.firstOrNull { (k, _) ->
            val ck = k.lowercase().replace(Regex("[^a-z0-9]"), "")
            k.equals(exam.name, ignoreCase = true) ||
                k.equals(exam.id, ignoreCase = true) ||
                ck == cleanName ||
                ck == cleanId ||
                exam.aliases.any { it.equals(k, ignoreCase = true) }
        }?.value
    }

    fun setNotificationBatchingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val existing = featureStatusDao.getById(NotificationTagEngine.FEATURE_NOTIFICATION_BATCHING)
            val entity = (existing ?: FeatureStatusEntity(
                featureId = NotificationTagEngine.FEATURE_NOTIFICATION_BATCHING,
                name = "Notification Batching",
                isSeen = true,
                isTried = true,
                pauseExpiryTime = null,
                isEnabled = enabled,
                isOnboardingDone = true,
                isSetupDone = true,
                difficultyLevel = "NORMAL",
                rewardCoins = 0,
                isRewardCollected = false,
                strictModeExpiryTime = null,
            )).copy(isEnabled = enabled, isSeen = true, isTried = true)
            featureStatusDao.upsert(entity)
        }
    }

    fun dismissNotification(key: String) {
        viewModelScope.launch {
            FocusNotificationListener.removeCachedIntent(key)
            notificationDao.markDismissed(key)
        }
    }

    fun openAndDismissNotification(key: String) {
        viewModelScope.launch {
            runCatching { FocusNotificationListener.getCachedIntent(key)?.send() }
            FocusNotificationListener.removeCachedIntent(key)
            notificationDao.markDismissed(key)
        }
    }

    fun clearAllInbox() {
        viewModelScope.launch {
            notificationDao.markAllDismissed()
        }
    }

    fun setAppTag(packageName: String, tag: String) {
        setRuleTag(packageName = packageName, channelId = "", notificationKey = "", tag = tag)
    }

    fun setRuleTag(
        packageName: String,
        channelId: String,
        notificationKey: String,
        tag: String,
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            notificationDao.upsertUserTag(
                NotificationUserTagEntity(
                    packageName = packageName,
                    channelId = channelId,
                    notificationKey = notificationKey,
                    tag = tag,
                    userEdited = true,
                    source = "user",
                    createdAt = now,
                    modifiedAt = now,
                ),
            )
        }
    }

    fun updateDigestSlots(slotsCsv: String) {
        val slots = tagEngine.parseScheduleSlotsCsv(slotsCsv)
        val normalized = slots.joinToString(",") { tagEngine.formatMinutesSlot(it) }
        val uiPrefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
        uiPrefs.edit().putString(com.focus.app.core.notifications.DailyNotificationSendWorker.KEY_NB_SCHEDULE_SLOTS, normalized).apply()
        com.focus.app.core.notifications.DailyNotificationSendWorker.scheduleExactNext(context)
        digestSlotsRefreshFlow.value += 1
    }

    fun setExamQuery(q: String) {
        examQueryFlow.value = q
    }

    fun selectExam(exam: ExamEntry) {
        selectedExamFlow.value = exam
        examSavedMsgFlow.value = ""
    }

    fun selectScreenBucket(bucketKey: String) {
        screenBucketFlow.value = bucketKey
    }

    fun saveExamCommitment(goalMins: Int) {
        viewModelScope.launch {
            val exam = selectedExamFlow.value
            val bucket = screenBucketFlow.value
            prefs.edit()
                .putString(LocalBackupManager.KEY_OB_EXAM_ID, exam?.id.orEmpty())
                .putString(LocalBackupManager.KEY_OB_EXAM_NAME, exam?.name.orEmpty())
                .putString(LocalBackupManager.KEY_OB_SCREEN_BUCKET, bucket)
                .apply()
            focusRepository.updateConfig { it.copy(dailyStudyGoalMins = goalMins.coerceIn(15, 720)) }
            examSavedMsgFlow.value = "Saved ${exam?.name ?: "Study Plan"} · Goal ${goalMins}m/day"
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val res = runCatching { backupManager.exportToUri(uri) }
            backupStatusFlow.value = res.fold(
                onSuccess = { count -> "Exported ZIP backup ($count records saved locally)." },
                onFailure = { err -> "Export failed: ${err.message}" },
            )
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val res = runCatching { backupManager.importFromUri(uri) }
            backupStatusFlow.value = res.fold(
                onSuccess = { count -> "Restored local backup ($count records imported)." },
                onFailure = { err -> "Restore failed: ${err.message}" },
            )
        }
    }
}

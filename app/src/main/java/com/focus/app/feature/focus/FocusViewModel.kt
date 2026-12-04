package com.focus.app.feature.focus

import android.content.Context
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.focus.AfterSessionResult
import com.focus.app.core.focus.AppAccessControl
import com.focus.app.core.focus.AppRestrictionType
import com.focus.app.core.focus.FocusMode
import com.focus.app.core.focus.FocusMusicService
import com.focus.app.core.focus.FocusMusicStateHolder
import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.FocusScheduleEngine
import com.focus.app.core.focus.FocusSessionStatsEngine
import com.focus.app.core.focus.MusicPlaybackState
import com.focus.app.core.focus.MusicTrack
import com.focus.app.core.focus.PomodoroEngine
import com.focus.app.core.focus.PomodoroPhase
import com.focus.app.core.focus.PomodoroState
import com.focus.app.core.focus.ScheduleConfigStatus
import com.focus.app.core.focus.ScheduleType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusUiState(
    val config: FocusTimerConfigEntity = FocusTimerConfigEntity(),
    val tags: List<FtUserTagEntity> = emptyList(),
    val activeSession: FocusTimerSessionEntity? = null,
    val liveTiming: FocusSessionStatsEngine.LiveTimingSnapshot? = null,
    val pomodoroState: PomodoroState? = null,
    val recentSessions: List<FocusTimerSessionEntity> = emptyList(),
    val todayNetFocusMs: Long = 0L,
    val musicCatalog: List<MusicTrack> = emptyList(),
    val musicPlayback: MusicPlaybackState = MusicPlaybackState(),
    val schedules: List<FocusScheduleConfigEntity> = emptyList(),
    val allowedApps: List<FocusTimerAllowedAppEntity> = emptyList(),
    val restrictions: List<FocusTimerAppRestrictionEntity> = emptyList(),
    val afterSessionResult: AfterSessionResult? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FocusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusRepository: FocusRepository,
    private val statsEngine: FocusSessionStatsEngine,
    private val pomodoroEngine: PomodoroEngine,
    private val scheduleEngine: FocusScheduleEngine,
    private val musicStateHolder: FocusMusicStateHolder,
) : ViewModel() {

    private val afterSessionResultFlow = MutableStateFlow<AfterSessionResult?>(null)
    private val musicCatalogFlow = MutableStateFlow<List<MusicTrack>>(emptyList())

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    private val activeEventsFlow = focusRepository.observeActiveSession()
        .flatMapLatest { session ->
            if (session == null) flowOf(emptyList()) else focusRepository.observeEventsForSession(session.id)
        }

    init {
        viewModelScope.launch {
            focusRepository.ensureInitialized()
            musicCatalogFlow.value = focusRepository.getMusicCatalog()
        }
    }

    private val coreSessionFlow = combine(
        focusRepository.observeConfig(),
        focusRepository.observeTags(),
        focusRepository.observeActiveSession(),
        activeEventsFlow,
        tickerFlow,
    ) { config, tags, activeSession, events, nowMs ->
        val safeConfig = config ?: FocusTimerConfigEntity()
        val timing = activeSession?.let { statsEngine.computeLiveTiming(it, events, nowMs) }
        val pomState = activeSession?.let { pomodoroEngine.evaluateCurrentPhase(it, events, nowMs) }
        CoreTuple(safeConfig, tags, activeSession, timing, pomState)
    }

    private val secondaryDataFlow = combine(
        focusRepository.observeRecentSessions(15),
        focusRepository.observeTodayNetFocusMs(),
        musicCatalogFlow,
        musicStateHolder.state,
        focusRepository.observeSchedules(),
    ) { recent, todayMs, catalog, musicState, schedules ->
        SecondaryTuple(recent, todayMs, catalog, musicState, schedules)
    }

    val uiState: StateFlow<FocusUiState> = combine(
        coreSessionFlow,
        secondaryDataFlow,
        focusRepository.observeAllowedApps(),
        focusRepository.observeRestrictions(),
        afterSessionResultFlow,
    ) { core, secondary, allowedApps, restrictions, afterResult ->
        FocusUiState(
            config = core.config,
            tags = core.tags,
            activeSession = core.activeSession,
            liveTiming = core.timing,
            pomodoroState = core.pomState,
            recentSessions = secondary.recent,
            todayNetFocusMs = secondary.todayMs,
            musicCatalog = secondary.catalog,
            musicPlayback = secondary.musicState,
            schedules = secondary.schedules,
            allowedApps = allowedApps,
            restrictions = restrictions,
            afterSessionResult = afterResult,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FocusUiState(),
    )

    private data class CoreTuple(
        val config: FocusTimerConfigEntity,
        val tags: List<FtUserTagEntity>,
        val activeSession: FocusTimerSessionEntity?,
        val timing: FocusSessionStatsEngine.LiveTimingSnapshot?,
        val pomState: PomodoroState?,
    )

    private data class SecondaryTuple(
        val recent: List<FocusTimerSessionEntity>,
        val todayMs: Long,
        val catalog: List<MusicTrack>,
        val musicState: MusicPlaybackState,
        val schedules: List<FocusScheduleConfigEntity>,
    )

    fun setMode(mode: FocusMode) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(defaultMode = mode.name) } }
    }

    fun selectTag(tagId: Long) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(selectedTagId = tagId) } }
    }

    fun adjustTimerMinutes(deltaMins: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                val currentMins = (cfg.timerDurationMs / 60_000L).toInt()
                val nextMins = (currentMins + deltaMins).coerceIn(5, 180)
                cfg.copy(timerDurationMs = nextMins * 60_000L)
            }
        }
    }

    fun adjustBreakMinutes(deltaMins: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                val currentMins = (cfg.breakDurationMs / 60_000L).toInt()
                val nextMins = (currentMins + deltaMins).coerceIn(1, 30)
                cfg.copy(breakDurationMs = nextMins * 60_000L)
            }
        }
    }

    fun adjustLongBreakMinutes(deltaMins: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                val currentMins = (cfg.longBreakDurationMs / 60_000L).toInt()
                val nextMins = (currentMins + deltaMins).coerceIn(5, 45)
                cfg.copy(longBreakDurationMs = nextMins * 60_000L)
            }
        }
    }

    fun adjustPomodoroRounds(delta: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                val next = (cfg.pomodoroRoundsPerCycle + delta).coerceIn(1, 8)
                cfg.copy(pomodoroRoundsPerCycle = next)
            }
        }
    }

    fun setStrictMode(enabled: Boolean) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(isStrictMode = enabled) } }
    }

    fun setLauncherBlocked(enabled: Boolean) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(isLauncherBlocked = enabled) } }
    }

    fun setUninstallBlocked(enabled: Boolean) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(isUninstallBlocked = enabled) } }
    }

    fun setNotificationsBlocked(enabled: Boolean) {
        viewModelScope.launch { focusRepository.updateConfig { it.copy(isNotificationsBlocked = enabled) } }
    }

    fun startSession() {
        viewModelScope.launch {
            val session = focusRepository.startSessionFromConfig()
            val cfg = focusRepository.getConfig()
            val track = musicCatalogFlow.value.firstOrNull { it.id == cfg.selectedMusicId }
            if (track != null && track.id != "NO_SOUND") {
                startMusicService(track)
            }
            // Also refresh active session state if needed
            session.id
        }
    }

    fun pauseSession() {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch { focusRepository.pauseSession(activeId) }
    }

    fun resumeSession() {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch { focusRepository.resumeSession(activeId) }
    }

    fun takeBreak(isLongBreak: Boolean) {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch { focusRepository.startBreak(activeId, isLongBreak) }
    }

    fun finishSession() {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            val result = focusRepository.endSession(activeId, markDeleted = false)
            stopMusic()
            afterSessionResultFlow.value = result
        }
    }

    fun giveUpSession() {
        val active = uiState.value.activeSession ?: return
        if (active.isStrictMode) return
        viewModelScope.launch {
            focusRepository.endSession(active.id, markDeleted = true)
            stopMusic()
        }
    }

    fun selectMusicTrack(track: MusicTrack) {
        viewModelScope.launch {
            focusRepository.markMusicPlayed(track.id)
            if (track.id == "NO_SOUND") {
                stopMusic()
            } else {
                startMusicService(track)
            }
        }
    }

    fun stopMusic() {
        runCatching { context.startService(FocusMusicService.createStopIntent(context)) }
    }

    fun cycleAppAccess(appId: String, current: AppAccessControl) {
        val next = when (current) {
            AppAccessControl.BLOCKED -> AppAccessControl.RESTRICTED
            AppAccessControl.RESTRICTED -> AppAccessControl.ALLOWED
            AppAccessControl.ALLOWED -> AppAccessControl.BLOCKED
        }
        viewModelScope.launch { focusRepository.setAppAccessControl(appId, next) }
    }

    fun toggleYouTubeRestriction(type: AppRestrictionType, enabled: Boolean) {
        viewModelScope.launch {
            FocusDefaults.YOUTUBE_PACKAGES.forEach { ytPkg ->
                focusRepository.setAppRestriction(ytPkg, type, enabled)
            }
        }
    }

    fun createSchedule(
        name: String,
        scheduleType: ScheduleType,
        startMinutesOfDay: Int,
        durationMinutes: Int,
        daysCsv: String,
        isStrictMode: Boolean,
        isLauncherBlocked: Boolean,
    ) {
        viewModelScope.launch {
            val cfg = focusRepository.getConfig()
            focusRepository.saveSchedule(
                FocusScheduleConfigEntity(
                    name = name.ifBlank { "Deep Focus" },
                    scheduleType = scheduleType.name,
                    configStatus = ScheduleConfigStatus.ACTIVE.name,
                    startMinutesOfDay = startMinutesOfDay.coerceIn(0, 1439),
                    durationMinutes = durationMinutes.coerceIn(5, 720),
                    daysCsv = daysCsv.ifBlank { "1,2,3,4,5" },
                    tagId = cfg.selectedTagId,
                    isStrictMode = isStrictMode,
                    isLauncherBlocked = isLauncherBlocked,
                    isNotificationsBlocked = cfg.isNotificationsBlocked,
                ),
            )
        }
    }

    fun toggleScheduleEnabled(scheduleId: Long, enabled: Boolean) {
        viewModelScope.launch { focusRepository.toggleScheduleEnabled(scheduleId, enabled) }
    }

    fun deleteSchedule(scheduleId: Long) {
        viewModelScope.launch { focusRepository.deleteSchedule(scheduleId) }
    }

    fun formatStartTime(minutesOfDay: Int): String = scheduleEngine.formatMinutesOfDay(minutesOfDay)

    fun dismissAfterSessionDialog() {
        afterSessionResultFlow.value = null
    }

    private fun startMusicService(track: MusicTrack) {
        val intent = FocusMusicService.createPlayIntent(context, track)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}

package com.focus.app.feature.focus

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.database.entity.InstalledAppMetaEntity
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
import com.focus.app.core.permissions.FocusPermissionGate
import com.focus.app.core.permissions.PermissionGateRequest
import com.focus.app.core.permissions.PermissionGateResult
import com.focus.app.core.permissions.PermissionManager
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

enum class PermissionGateAction { START, RESUME, END_BREAK, DEGRADED }

data class PermissionGateUiState(
    val action: PermissionGateAction,
    val result: PermissionGateResult,
    val request: PermissionGateRequest,
    val scheduleId: Long? = null,
    val overrideDurationMs: Long? = null,
    val sessionId: Long? = null,
)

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
    val installedApps: List<InstalledAppMetaEntity> = emptyList(),
    val restrictions: List<FocusTimerAppRestrictionEntity> = emptyList(),
    val afterSessionResult: AfterSessionResult? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FocusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusRepository: FocusRepository,
    private val usageDao: UsageDao,
    private val statsEngine: FocusSessionStatsEngine,
    private val pomodoroEngine: PomodoroEngine,
    private val scheduleEngine: FocusScheduleEngine,
    private val musicStateHolder: FocusMusicStateHolder,
    private val soundEffects: com.focus.app.core.media.FocusSoundEffectsManager,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    private val afterSessionResultFlow = MutableStateFlow<AfterSessionResult?>(null)

    private val permissionGateFlow = MutableStateFlow<PermissionGateUiState?>(null)
    val permissionGateState: StateFlow<PermissionGateUiState?> = permissionGateFlow

    // Session+missing-set the user chose to continue unprotected for, so the
    // degraded dialog does not reappear on every ON_RESUME for the same set.
    private var dismissedDegradedKey: String? = null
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

    private val appsBundleFlow = combine(
        focusRepository.observeAllowedApps(),
        usageDao.observeInstalledApps(),
        focusRepository.observeRestrictions(),
    ) { allowedApps, installedApps, restrictions ->
        Triple(allowedApps, installedApps, restrictions)
    }

    val uiState: StateFlow<FocusUiState> = combine(
        coreSessionFlow,
        secondaryDataFlow,
        appsBundleFlow,
        afterSessionResultFlow,
    ) { core, secondary, (allowedApps, installedApps, restrictions), afterResult ->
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
            installedApps = installedApps,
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
                when (FocusMode.fromString(cfg.defaultMode)) {
                    FocusMode.POMODORO -> {
                        val currentMins = (cfg.pomodoroFocusDurationMs / 60_000L).toInt()
                        val nextMins = (currentMins + deltaMins).coerceIn(5, 180)
                        cfg.copy(pomodoroFocusDurationMs = nextMins * 60_000L)
                    }
                    else -> {
                        val currentMins = (cfg.timerDurationMs / 60_000L).toInt()
                        val nextMins = (currentMins + deltaMins).coerceIn(5, 180)
                        cfg.copy(timerDurationMs = nextMins * 60_000L)
                    }
                }
            }
        }
    }

    fun adjustBreakMinutes(deltaMins: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                when (FocusMode.fromString(cfg.defaultMode)) {
                    FocusMode.STOPWATCH -> {
                        val currentMins = (cfg.stopwatchBreakDurationMs / 60_000L).toInt()
                        val nextMins = (currentMins + deltaMins).coerceIn(1, 30)
                        cfg.copy(stopwatchBreakDurationMs = nextMins * 60_000L)
                    }
                    else -> {
                        val currentMins = (cfg.breakDurationMs / 60_000L).toInt()
                        val nextMins = (currentMins + deltaMins).coerceIn(1, 30)
                        cfg.copy(breakDurationMs = nextMins * 60_000L)
                    }
                }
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

    fun adjustBreaksAllowed(delta: Int) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                when (FocusMode.fromString(cfg.defaultMode)) {
                    FocusMode.STOPWATCH -> cfg.copy(stopwatchBreaksAllowed = (cfg.stopwatchBreaksAllowed + delta).coerceIn(0, 10))
                    else -> cfg.copy(breaksAllowed = (cfg.breaksAllowed + delta).coerceIn(0, 10))
                }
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

    fun startSession(scheduleId: Long? = null, overrideDurationMs: Long? = null) {
        viewModelScope.launch {
            // Auto-start / double-tap guard: never replace a live session.
            if (focusRepository.getActiveSession() != null) return@launch
            val request = gateRequestForStart(scheduleId)
            val result = FocusPermissionGate.evaluate(permissionManager.getSnapshot(), request)
            if (result.canStart && (!result.hasWarnings || warningsDismissed(result))) {
                executeStart(scheduleId, overrideDurationMs)
            } else {
                permissionGateFlow.value = PermissionGateUiState(
                    action = PermissionGateAction.START,
                    result = result,
                    request = request,
                    scheduleId = scheduleId,
                    overrideDurationMs = overrideDurationMs,
                )
            }
        }
    }

    private suspend fun executeStart(scheduleId: Long?, overrideDurationMs: Long?) {
        if (focusRepository.getActiveSession() != null) return
        val catalog = musicCatalogFlow.value.ifEmpty {
            focusRepository.getMusicCatalog().also { musicCatalogFlow.value = it }
        }
        focusRepository.startSessionFromConfig(
            scheduleId = scheduleId,
            overrideDurationMs = overrideDurationMs,
        )
        soundEffects.playSessionStart()
        com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
        val cfg = focusRepository.getConfig()
        val track = catalog.firstOrNull { it.id == cfg.selectedMusicId }
        if (track != null && track.id != "NO_SOUND") {
            startMusicService(track)
        }
    }

    private suspend fun gateRequestForStart(scheduleId: Long?): PermissionGateRequest {
        val config = focusRepository.getConfig()
        val schedule = scheduleId?.let { focusRepository.getSchedule(it) }
        return if (scheduleId != null) {
            PermissionGateRequest(
                mode = FocusMode.STOPWATCH,
                isScheduled = true,
                notificationsBlocked = schedule?.isNotificationsBlocked
                    ?: config.isNotificationsBlocked,
            )
        } else {
            PermissionGateRequest(
                mode = FocusMode.fromString(config.defaultMode),
                isScheduled = false,
                notificationsBlocked = config.isNotificationsBlocked,
            )
        }
    }

    private fun gateRequestForActive(session: FocusTimerSessionEntity): PermissionGateRequest {
        return PermissionGateRequest(
            mode = FocusMode.fromString(session.mode),
            isScheduled = session.scheduleId != null,
            notificationsBlocked = session.isNotificationsBlocked,
        )
    }

    private fun warningsDismissed(result: PermissionGateResult): Boolean {
        val signature = result.missingWarnings.joinToString(",") { it.name }
        val prefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
        return prefs.getString("permission_warning_dismissed_signature", null) == signature
    }

    private fun rememberWarningsDismissed(result: PermissionGateResult) {
        val signature = result.missingWarnings.joinToString(",") { it.name }
        context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("permission_warning_dismissed_signature", signature)
            .apply()
    }

    /** "Start/Resume anyway" — only reachable when no required permission is missing. */
    fun continuePastPermissionGate() {
        val gate = permissionGateFlow.value ?: return
        if (gate.action == PermissionGateAction.DEGRADED) {
            dismissPermissionGate()
            return
        }
        if (!gate.result.canStart) return
        rememberWarningsDismissed(gate.result)
        permissionGateFlow.value = null
        viewModelScope.launch { executeGateAction(gate) }
    }

    fun dismissPermissionGate() {
        val gate = permissionGateFlow.value
        if (gate?.action == PermissionGateAction.DEGRADED) {
            dismissedDegradedKey = degradedKey(gate)
        }
        permissionGateFlow.value = null
    }

    fun endSessionFromPermissionGate() {
        val gate = permissionGateFlow.value
        permissionGateFlow.value = null
        val activeId = gate?.sessionId ?: uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            val result = focusRepository.endSession(activeId, markDeleted = false)
            stopMusic()
            soundEffects.playSessionEnd()
            com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
            afterSessionResultFlow.value = result
        }
    }

    private suspend fun executeGateAction(gate: PermissionGateUiState) {
        when (gate.action) {
            PermissionGateAction.START -> executeStart(gate.scheduleId, gate.overrideDurationMs)
            PermissionGateAction.RESUME -> gate.sessionId?.let {
                focusRepository.resumeSession(it)
                com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
            }
            PermissionGateAction.END_BREAK -> gate.sessionId?.let {
                focusRepository.endBreak(it)
            }
            PermissionGateAction.DEGRADED -> Unit
        }
    }

    /**
     * Called on ON_RESUME (returning from Settings / re-entering the app):
     * continues a pending start/resume once required permissions are
     * granted, refreshes a still-blocked dialog, and surfaces a
     * degraded-protection warning if a required permission was revoked
     * mid-session.
     */
    fun refreshPermissionsOnResume() {
        viewModelScope.launch {
            val gate = permissionGateFlow.value
            if (gate != null && gate.action != PermissionGateAction.DEGRADED) {
                val result = FocusPermissionGate.evaluate(
                    permissionManager.getSnapshot(),
                    gate.request,
                )
                if (result.canStart && (!result.hasWarnings || warningsDismissed(result))) {
                    permissionGateFlow.value = null
                    executeGateAction(gate)
                } else {
                    permissionGateFlow.value = gate.copy(result = result)
                }
                return@launch
            }
            val active = focusRepository.getActiveSession()
            if (active == null) {
                if (gate?.action == PermissionGateAction.DEGRADED) {
                    permissionGateFlow.value = null
                }
                return@launch
            }
            val request = gateRequestForActive(active)
            val result = FocusPermissionGate.evaluate(permissionManager.getSnapshot(), request)
            if (result.missingRequired.isEmpty()) {
                if (gate?.action == PermissionGateAction.DEGRADED) {
                    permissionGateFlow.value = null
                }
                dismissedDegradedKey = null
                return@launch
            }
            val degraded = PermissionGateUiState(
                action = PermissionGateAction.DEGRADED,
                result = result,
                request = request,
                sessionId = active.id,
            )
            if (degradedKey(degraded) != dismissedDegradedKey) {
                permissionGateFlow.value = degraded
            }
        }
    }

    private fun degradedKey(gate: PermissionGateUiState): String {
        return "${gate.sessionId}:" +
            gate.result.missingRequired.joinToString(",") { it.name }
    }

    fun pauseSession() {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            focusRepository.pauseSession(activeId)
            com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
        }
    }

    fun resumeSession() {
        val active = uiState.value.activeSession ?: return
        viewModelScope.launch {
            val request = gateRequestForActive(active)
            val result = FocusPermissionGate.evaluate(permissionManager.getSnapshot(), request)
            if (result.canStart && (!result.hasWarnings || warningsDismissed(result))) {
                focusRepository.resumeSession(active.id)
                com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
            } else {
                permissionGateFlow.value = PermissionGateUiState(
                    action = PermissionGateAction.RESUME,
                    result = result,
                    request = request,
                    sessionId = active.id,
                )
            }
        }
    }

    fun takeBreak(isLongBreak: Boolean) {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            focusRepository.startBreak(activeId, isLongBreak)
            soundEffects.playBreakStart()
            com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
        }
    }

    fun finishSession() {
        val activeId = uiState.value.activeSession?.id ?: return
        viewModelScope.launch {
            val result = focusRepository.endSession(activeId, markDeleted = false)
            stopMusic()
            if (result != null && result.celebrationTier != com.focus.app.core.focus.CelebrationTier.NONE) {
                soundEffects.playStreakMilestone(1)
            } else {
                soundEffects.playSessionEnd()
            }
            com.focus.app.feature.widgets.FocusWidgetUpdater.refreshAll(context)
            afterSessionResultFlow.value = result
        }
    }

    fun endBreak() {
        val active = uiState.value.activeSession ?: return
        viewModelScope.launch {
            val request = gateRequestForActive(active)
            val result = FocusPermissionGate.evaluate(permissionManager.getSnapshot(), request)
            if (result.canStart && (!result.hasWarnings || warningsDismissed(result))) {
                focusRepository.endBreak(active.id)
            } else {
                permissionGateFlow.value = PermissionGateUiState(
                    action = PermissionGateAction.END_BREAK,
                    result = result,
                    request = request,
                    sessionId = active.id,
                )
            }
        }
    }

    fun discardAfterSession() {
        val sessionId = afterSessionResultFlow.value?.sessionId
        afterSessionResultFlow.value = null
        if (sessionId != null) {
            viewModelScope.launch {
                focusRepository.discardCompletedSession(sessionId)
            }
        }
    }

    fun saveAfterSessionNotes(notes: String) {
        val sessionId = afterSessionResultFlow.value?.sessionId
        if (sessionId != null && notes.isNotBlank()) {
            viewModelScope.launch {
                focusRepository.saveSessionNotes(sessionId, notes.trim())
            }
        }
        afterSessionResultFlow.value = null
    }

    fun setSanctuaryTheme(themeId: String) {
        viewModelScope.launch {
            focusRepository.updateConfig { cfg ->
                cfg.copy(sanctuaryThemeId = themeId)
            }
        }
    }

    fun skipScheduleToday(scheduleId: Long) {
        viewModelScope.launch {
            val todayKey = java.time.LocalDate.now().toString()
            focusRepository.skipScheduleDate(scheduleId, todayKey)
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
        runCatching { context.stopService(Intent(context, FocusMusicService::class.java)) }
        val current = musicStateHolder.state.value
        musicStateHolder.update(
            current.copy(
                isPlaying = false,
                statusMessage = if (current.selectedTrackId != "NO_SOUND") "Paused" else "No Sound",
            ),
        )
    }

    fun setAppAccessControl(appId: String, control: AppAccessControl) {
        viewModelScope.launch { focusRepository.setAppAccessControl(appId, control) }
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
        if (uiState.value.activeSession?.isStrictMode == true && !enabled) return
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
        scheduleId: Long = 0L,
        colorHex: String = "#818CF8",
        emoji: String = "\uD83D\uDCDA",
        breakDurationMs: Long = 300_000L,
        breaksAllowed: Int = 1,
        alarmEnabled: Boolean = true,
    ) {
        viewModelScope.launch {
            val cfg = focusRepository.getConfig()
            val existing = if (scheduleId > 0L) uiState.value.schedules.firstOrNull { it.id == scheduleId } else null
            focusRepository.saveSchedule(
                FocusScheduleConfigEntity(
                    id = scheduleId,
                    name = name.ifBlank { "Deep Focus" },
                    scheduleType = scheduleType.name,
                    configStatus = existing?.configStatus ?: ScheduleConfigStatus.ACTIVE.name,
                    startMinutesOfDay = startMinutesOfDay.coerceIn(0, 1439),
                    durationMinutes = durationMinutes.coerceIn(5, 720),
                    daysCsv = daysCsv.ifBlank { "1,2,3,4,5" },
                    tagId = existing?.tagId ?: cfg.selectedTagId,
                    isStrictMode = isStrictMode,
                    isLauncherBlocked = isLauncherBlocked,
                    isNotificationsBlocked = existing?.isNotificationsBlocked ?: cfg.isNotificationsBlocked,
                    streakCount = existing?.streakCount ?: 0,
                    streakUpdatedTimestamp = existing?.streakUpdatedTimestamp ?: 0L,
                    colorHex = colorHex,
                    emoji = emoji,
                    breakDurationMs = breakDurationMs.coerceIn(60_000L, 1_800_000L),
                    breaksAllowed = breaksAllowed.coerceIn(0, 10),
                    alarmEnabled = alarmEnabled,
                    alarmThemeId = existing?.alarmThemeId ?: "keep_going",
                    badAppIdsCsv = existing?.badAppIdsCsv ?: "",
                    startDateMs = existing?.startDateMs,
                    endDateMs = existing?.endDateMs,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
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

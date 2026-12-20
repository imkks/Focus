package com.focus.app.core.focus

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.ContextCompat
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusScheduleDayWiseEntity
import com.focus.app.core.database.entity.FocusScheduleDeleteEntryEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionAppUsageEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FocusTimerSessionStatsEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.database.entity.MusicFileLastPlayedEntity
import com.focus.app.core.monitor.ActiveFocusSessionSnapshot
import com.focus.app.core.monitor.FocusMonitorService
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.core.usage.UsageSyncManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalFocusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusDao: FocusDao,
    private val usageDao: UsageDao,
    private val statsEngine: FocusSessionStatsEngine,
    private val pomodoroEngine: PomodoroEngine,
    private val afterSessionEngine: AfterSessionEngine,
    private val scheduleEngine: FocusScheduleEngine,
    private val alarmScheduler: FocusAlarmScheduler,
    private val usageSyncManager: UsageSyncManager,
    private val permissionManager: PermissionManager,
    private val musicStateHolder: FocusMusicStateHolder,
    private val prefs: SharedPreferences,
    private val gson: Gson,
) : FocusRepository {

    companion object {
        private const val KEY_YT_FOCUS_BLOCK_MIGRATED_V1 = "yt_focus_block_migrated_v1"
    }

    private data class SeedMusicJson(
        val key: String = "",
        val name: String = "",
        val url: String = "",
    )

    private val initMutex = Mutex()
    // Serializes session mutations so alarm/monitor/notification/UI actions
    // cannot interleave. Public entry points take the lock and delegate to
    // *Locked helpers, which never call public entry points (Mutex is not
    // re-entrant).
    private val sessionMutex = Mutex()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    override suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (focusDao.getTags().isEmpty()) {
                val now = System.currentTimeMillis()
                val defaults = listOf(
                    FtUserTagEntity(id = 1L, tagName = "Study", colorHex = "#4CAF50", isDefault = true, createdAt = now),
                    FtUserTagEntity(id = 2L, tagName = "Work", colorHex = "#2196F3", isDefault = true, createdAt = now),
                    FtUserTagEntity(id = 3L, tagName = "Reading", colorHex = "#9C27B0", isDefault = true, createdAt = now),
                    FtUserTagEntity(id = 4L, tagName = "Coding", colorHex = "#FF9800", isDefault = true, createdAt = now),
                    FtUserTagEntity(id = 5L, tagName = "Deep Focus", colorHex = "#009688", isDefault = true, createdAt = now),
                )
                focusDao.upsertDefaultTags(defaults)
            }
            if (focusDao.getConfig() == null) {
                focusDao.upsertConfig(FocusTimerConfigEntity())
            }
            if (focusDao.getAllowedApps().isEmpty()) {
                val now = System.currentTimeMillis()
                val installedDistracting = usageDao.getInstalledDistractingAppIds().toSet()
                val seeds = (installedDistracting + FocusDefaults.PRE_SELECTED_DISTRACTING_APPS + FocusDefaults.YOUTUBE_PACKAGES)
                seeds.forEach { appId ->
                    focusDao.upsertAllowedApp(FocusTimerAllowedAppEntity(appId, AppAccessControl.BLOCKED.name, now))
                }
                FocusDefaults.YOUTUBE_PACKAGES.forEach { ytPkg ->
                    focusDao.upsertRestriction(
                        FocusTimerAppRestrictionEntity(
                            appId = ytPkg,
                            restrictionType = AppRestrictionType.YOUTUBE_SHORTS.name,
                            isEnabled = true,
                            updatedAt = now,
                        ),
                    )
                }
                prefs.edit().putBoolean(KEY_YT_FOCUS_BLOCK_MIGRATED_V1, true).apply()
            } else if (!prefs.getBoolean(KEY_YT_FOCUS_BLOCK_MIGRATED_V1, false)) {
                val now = System.currentTimeMillis()
                val existingApps = focusDao.getAllowedApps().associateBy { it.appId }
                val restrictions = FocusDefaults.YOUTUBE_PACKAGES.flatMap { focusDao.getRestrictionsForApp(it) }
                val hasStudyMode = restrictions.any {
                    it.restrictionType == AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS.name && it.isEnabled
                }
                if (!hasStudyMode) {
                    FocusDefaults.YOUTUBE_PACKAGES.forEach { ytPkg ->
                        val cur = existingApps[ytPkg]
                        if (cur == null || cur.accessControl == AppAccessControl.RESTRICTED.name) {
                            focusDao.upsertAllowedApp(
                                FocusTimerAllowedAppEntity(ytPkg, AppAccessControl.BLOCKED.name, now),
                            )
                        }
                    }
                }
                prefs.edit().putBoolean(KEY_YT_FOCUS_BLOCK_MIGRATED_V1, true).apply()
            }
        }
    }

    override fun observeConfig(): Flow<FocusTimerConfigEntity?> = flow {
        ensureInitialized()
        emitAll(focusDao.observeConfig())
    }

    override fun observeTags(): Flow<List<FtUserTagEntity>> = flow {
        ensureInitialized()
        emitAll(focusDao.observeTags())
    }

    override fun observeActiveSession(): Flow<FocusTimerSessionEntity?> = focusDao.observeActiveSession()

    override fun observeEventsForSession(sessionId: Long): Flow<List<FocusTimerEventEntity>> {
        return focusDao.observeEventsForSession(sessionId)
    }

    override fun observeRecentSessions(limit: Int): Flow<List<FocusTimerSessionEntity>> {
        return focusDao.observeRecentSessions(limit)
    }

    override fun observeTodayNetFocusMs(): Flow<Long> {
        val todayKey = synchronized(dateFormat) { dateFormat.format(Date()) }
        return focusDao.observeTotalNetFocusForDate(todayKey)
    }

    override fun observeAllowedApps(): Flow<List<FocusTimerAllowedAppEntity>> = flow {
        ensureInitialized()
        emitAll(focusDao.observeAllowedApps())
    }

    override fun observeRestrictions(): Flow<List<FocusTimerAppRestrictionEntity>> = flow {
        ensureInitialized()
        emitAll(focusDao.observeRestrictions())
    }

    override fun observeSchedules(): Flow<List<FocusScheduleConfigEntity>> = focusDao.observeActiveSchedules()

    override suspend fun getConfig(): FocusTimerConfigEntity {
        ensureInitialized()
        return focusDao.getConfig() ?: FocusTimerConfigEntity()
    }

    override suspend fun updateConfig(transform: (FocusTimerConfigEntity) -> FocusTimerConfigEntity) {
        val current = getConfig()
        focusDao.upsertConfig(transform(current).copy(id = 1))
    }

    override suspend fun addTag(name: String, colorHex: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return 1L
        ensureInitialized()
        val id = focusDao.insertTag(
            FtUserTagEntity(
                tagName = trimmed,
                colorHex = colorHex,
                isDefault = false,
            ),
        )
        return if (id > 0L) id else (focusDao.getTags().firstOrNull { it.tagName.equals(trimmed, true) }?.id ?: 1L)
    }

    override suspend fun getMusicCatalog(): List<MusicTrack> = withContext(Dispatchers.IO) {
        val noSound = MusicTrack(
            id = "NO_SOUND",
            title = "No Sound",
            subtitle = "Silent focus session",
            category = "None",
            localFileName = "",
            remoteUrl = "",
        )
        val bundledAssetNames = runCatching {
            context.assets.list("focus_music")?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())

        val parsed = runCatching {
            context.assets.open("seed/music.json").bufferedReader().use { reader ->
                val listType = object : TypeToken<List<SeedMusicJson>>() {}.type
                val items: List<SeedMusicJson> = gson.fromJson(reader, listType) ?: emptyList()
                items.filter { item ->
                    item.key.isNotBlank() && bundledAssetNames.contains("${item.key}.mp3")
                }.map { item ->
                    val cat = when {
                        item.key.startsWith("binaural") -> "Binaural"
                        item.key.endsWith("noise") -> "Noise"
                        else -> "Ambience"
                    }
                    MusicTrack(
                        id = item.key,
                        title = item.name.ifBlank { item.key },
                        subtitle = "$cat · Bundled Offline",
                        category = cat,
                        localFileName = "${item.key}.mp3",
                        remoteUrl = item.url,
                    )
                }
            }
        }.getOrElse { emptyList() }
        listOf(noSound) + parsed
    }

    override suspend fun markMusicPlayed(musicId: String) {
        focusDao.upsertMusicLastPlayed(MusicFileLastPlayedEntity(musicId, System.currentTimeMillis()))
        updateConfig { it.copy(selectedMusicId = musicId) }
    }

    override suspend fun setAppAccessControl(appId: String, control: AppAccessControl) {
        focusDao.upsertAllowedApp(FocusTimerAllowedAppEntity(appId, control.name, System.currentTimeMillis()))
    }

    override suspend fun setAppRestriction(appId: String, type: AppRestrictionType, enabled: Boolean) {
        val now = System.currentTimeMillis()
        focusDao.upsertRestriction(FocusTimerAppRestrictionEntity(appId, type.name, enabled, now))
        // Apply implication & Focus access rules immediately
        if (type == AppRestrictionType.YOUTUBE_DISTRACTING_CHANNELS) {
            if (enabled) {
                focusDao.upsertRestriction(
                    FocusTimerAppRestrictionEntity(appId, AppRestrictionType.YOUTUBE_SHORTS.name, true, now),
                )
                val existing = focusDao.getAllowedApps().firstOrNull { it.appId == appId }
                if (existing == null || existing.accessControl == AppAccessControl.BLOCKED.name) {
                    focusDao.upsertAllowedApp(
                        FocusTimerAllowedAppEntity(appId, AppAccessControl.RESTRICTED.name, now),
                    )
                }
            } else {
                val existing = focusDao.getAllowedApps().firstOrNull { it.appId == appId }
                if (existing?.accessControl == AppAccessControl.RESTRICTED.name) {
                    focusDao.upsertAllowedApp(
                        FocusTimerAllowedAppEntity(appId, AppAccessControl.BLOCKED.name, now),
                    )
                }
            }
        }
    }

    override suspend fun getActiveSession(): FocusTimerSessionEntity? = focusDao.getActiveSession()

    override suspend fun getSchedule(scheduleId: Long): FocusScheduleConfigEntity? =
        focusDao.getScheduleById(scheduleId)

    override suspend fun getEventsForSession(sessionId: Long): List<FocusTimerEventEntity> {
        return focusDao.getEventsForSession(sessionId)
    }

    override suspend fun getActiveFocusSessionSnapshot(nowMs: Long): ActiveFocusSessionSnapshot {
        val allowedEntries = focusDao.getAllowedApps()
        val installedDistracting = usageDao.getInstalledDistractingAppIds().toSet()
        val accessSets = resolveFocusAccessSets(
            allowedEntries = allowedEntries,
            installedDistractingIds = installedDistracting,
            isExempt = ::isExemptFromAutoFocusBlock,
        )
        val blocked = accessSets.blocked
        val restricted = accessSets.restricted
        val allowedSet = accessSets.allowed

        val activeSession = focusDao.getActiveSession()
        if (activeSession != null) {
            val events = focusDao.getEventsForSession(activeSession.id)
            val pomState = pomodoroEngine.evaluateCurrentPhase(activeSession, events, nowMs)
            val isOnBreak = pomState.phase == PomodoroPhase.SHORT_BREAK ||
                pomState.phase == PomodoroPhase.LONG_BREAK
            val isPaused = pomState.phase == PomodoroPhase.PAUSED
            return ActiveFocusSessionSnapshot(
                isActive = !isPaused,
                isOnBreak = isOnBreak,
                isPaused = isPaused,
                isLauncherBlocked = activeSession.isLauncherBlocked,
                isNotificationsBlocked = !isPaused && !isOnBreak && activeSession.isNotificationsBlocked,
                blockedApps = blocked,
                restrictedApps = restricted,
            )
        }

        // Fallback: check if any Focus Schedule window is active right now
        val schedules = focusDao.getActiveSchedules()
        for (schedule in schedules) {
            val deletedKeys = focusDao.getDeletedEntriesForSchedule(schedule.id)
                .map { it.deletedDateKey }
                .toSet()
            val window = scheduleEngine.computeActiveWindow(schedule, nowMs, deletedKeys)
            if (window != null) {
                val customBadApps = schedule.badAppIdsCsv
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val effectiveBlocked = if (customBadApps.isNotEmpty()) {
                    blocked + customBadApps - restricted - allowedSet
                } else {
                    blocked
                }
                return ActiveFocusSessionSnapshot(
                    isActive = true,
                    isOnBreak = false,
                    isPaused = false,
                    isLauncherBlocked = schedule.isLauncherBlocked,
                    isNotificationsBlocked = schedule.isNotificationsBlocked,
                    blockedApps = effectiveBlocked,
                    restrictedApps = restricted,
                )
            }
        }

        return ActiveFocusSessionSnapshot()
    }

    override suspend fun startSessionFromConfig(
        scheduleId: Long?,
        overrideDurationMs: Long?,
    ): FocusTimerSessionEntity = sessionMutex.withLock {
        startSessionLocked(scheduleId, overrideDurationMs)
    }

    private suspend fun startSessionLocked(
        scheduleId: Long?,
        overrideDurationMs: Long?,
    ): FocusTimerSessionEntity = withContext(Dispatchers.IO) {
        ensureInitialized()
        val existing = focusDao.getActiveSession()
        if (existing != null) {
            endSessionLocked(existing.id, markDeleted = false)
        }

        val config = getConfig()
        val now = System.currentTimeMillis()
        val schedule = scheduleId?.let { focusDao.getScheduleById(it) }
        val mode = if (schedule != null) {
            FocusMode.STOPWATCH
        } else {
            FocusMode.fromString(config.defaultMode)
        }
        val durationMs = overrideDurationMs?.takeIf { it > 0L } ?: when {
            schedule != null -> schedule.durationMinutes.coerceAtLeast(5) * 60_000L
            mode == FocusMode.POMODORO -> config.pomodoroFocusDurationMs
            mode == FocusMode.TIMER -> config.timerDurationMs
            else -> config.timerDurationMs
        }
        val breakDurMs = when {
            schedule != null -> schedule.breakDurationMs
            mode == FocusMode.STOPWATCH -> config.stopwatchBreakDurationMs
            else -> config.breakDurationMs
        }
        val breaksAllowed = when {
            schedule != null -> schedule.breaksAllowed
            mode == FocusMode.STOPWATCH -> config.stopwatchBreaksAllowed
            else -> config.breaksAllowed
        }
        val expectedEnd = when {
            schedule != null -> now + durationMs
            mode == FocusMode.STOPWATCH -> null
            else -> now + durationMs
        }

        val session = FocusTimerSessionEntity(
            tagId = schedule?.tagId ?: config.selectedTagId,
            mode = mode.name,
            status = FocusSessionStatus.ACTIVE.name,
            startTime = now,
            expectedEndTime = expectedEnd,
            durationMs = durationMs,
            breakDurationMs = breakDurMs,
            longBreakDurationMs = config.longBreakDurationMs,
            breaksAllowed = breaksAllowed,
            pomodoroRoundsPerCycle = config.pomodoroRoundsPerCycle,
            isStrictMode = schedule?.isStrictMode ?: config.isStrictMode,
            isLauncherBlocked = schedule?.isLauncherBlocked ?: config.isLauncherBlocked,
            isUninstallBlocked = config.isUninstallBlocked,
            isNotificationsBlocked = schedule?.isNotificationsBlocked ?: config.isNotificationsBlocked,
            scheduleId = scheduleId,
            createdAt = now,
        )
        val insertedId = focusDao.insertSession(session)
        val savedSession = session.copy(id = insertedId)

        if (schedule != null && expectedEnd != null) {
            val todayKey = synchronized(dateFormat) { dateFormat.format(Date(now)) }
            focusDao.insertScheduleDayWise(
                FocusScheduleDayWiseEntity(
                    scheduleId = schedule.id,
                    dateKey = todayKey,
                    scheduledStartMs = now,
                    scheduledEndMs = expectedEnd,
                    status = "ACTIVE",
                ),
            )
        }

        val triggerAt = expectedEnd
        alarmScheduler.scheduleSessionAlarms(savedSession, triggerAt, isPaused = false)
        startTimerNotificationService()
        if (permissionManager.hasUsageStatsPermission()) {
            runCatching { FocusMonitorService.start(context) }
        }
        savedSession
    }

    override suspend fun pauseSession(sessionId: Long) {
        sessionMutex.withLock { pauseSessionLocked(sessionId) }
    }

    private suspend fun pauseSessionLocked(sessionId: Long) = withContext(Dispatchers.IO) {
        val session = focusDao.getSessionById(sessionId) ?: return@withContext
        if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) return@withContext
        val now = System.currentTimeMillis()
        val state = pomodoroEngine.evaluateCurrentPhase(
            session,
            focusDao.getEventsForSession(sessionId),
            now,
        )
        if (state.phase == PomodoroPhase.PAUSED || state.phase == PomodoroPhase.COMPLETED) {
            return@withContext
        }
        focusDao.insertEvent(
            FocusTimerEventEntity(
                sessionId = sessionId,
                eventType = FocusEventType.FT_PAUSE_EVENT.code,
                timestamp = now,
            ),
        )
        alarmScheduler.scheduleSessionAlarms(session, triggerAtMs = null, isPaused = true)
        stopFocusMusicService(paused = true)
    }

    override suspend fun resumeSession(sessionId: Long) {
        sessionMutex.withLock { resumeSessionLocked(sessionId) }
    }

    private suspend fun resumeSessionLocked(sessionId: Long) = withContext(Dispatchers.IO) {
        val session = focusDao.getSessionById(sessionId) ?: return@withContext
        if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) return@withContext
        val now = System.currentTimeMillis()
        val eventsBefore = focusDao.getEventsForSession(sessionId)
        val stateBefore = pomodoroEngine.evaluateCurrentPhase(session, eventsBefore, now)
        // Resume is only valid from pause or from a break (ending it early).
        if (stateBefore.phase != PomodoroPhase.PAUSED &&
            stateBefore.phase != PomodoroPhase.SHORT_BREAK &&
            stateBefore.phase != PomodoroPhase.LONG_BREAK
        ) {
            return@withContext
        }
        focusDao.insertEvent(
            FocusTimerEventEntity(
                sessionId = sessionId,
                eventType = FocusEventType.FT_RESUME_EVENT.code,
                timestamp = now,
            ),
        )
        FocusAlarmReceiver.cancelAlertNotifications(context)
        val events = focusDao.getEventsForSession(sessionId)
        val phaseState = pomodoroEngine.evaluateCurrentPhase(session, events, now)
        // expectedEndTime tracks the end of the phase resumed into: focus
        // end for TIMER/POMODORO, break end when resuming a paused break,
        // null for open-ended Stopwatch focus (scheduled sessions keep
        // their schedule end, ended by the schedule alarm).
        val newExpectedEnd: Long? = when {
            phaseState.phase == PomodoroPhase.FOCUS &&
                FocusMode.fromString(session.mode) == FocusMode.STOPWATCH ->
                if (session.scheduleId != null) session.expectedEndTime else null
            phaseState.phaseEndMs > 0L -> phaseState.phaseEndMs
            else -> null
        }
        val updatedSession = if (newExpectedEnd != session.expectedEndTime) {
            session.copy(expectedEndTime = newExpectedEnd).also { focusDao.updateSession(it) }
        } else {
            session
        }
        val triggerAt = phaseState.phaseEndMs.takeIf { it > now }
        alarmScheduler.scheduleSessionAlarms(updatedSession, triggerAt, isPaused = false)
    }

    override suspend fun startBreak(sessionId: Long, isLongBreak: Boolean) {
        sessionMutex.withLock { startBreakLocked(sessionId, isLongBreak, bypassBreakLimit = false) }
    }

    private suspend fun startBreakLocked(
        sessionId: Long,
        isLongBreak: Boolean,
        bypassBreakLimit: Boolean,
    ) = withContext(Dispatchers.IO) {
        val session = focusDao.getSessionById(sessionId) ?: return@withContext
        if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) return@withContext
        val now = System.currentTimeMillis()
        val state = pomodoroEngine.evaluateCurrentPhase(
            session,
            focusDao.getEventsForSession(sessionId),
            now,
        )
        // Breaks only start from focus; manual breaks respect the allowance.
        // Automatic Pomodoro cycle breaks bypass it (a manual-break limit).
        if (state.phase != PomodoroPhase.FOCUS) return@withContext
        if (!bypassBreakLimit && state.breaksUsed >= session.breaksAllowed) return@withContext
        val type = if (isLongBreak) {
            FocusEventType.FT_START_LONG_BREAK_EVENT
        } else {
            FocusEventType.FT_START_BREAK_EVENT
        }
        val breakLen = if (isLongBreak) session.longBreakDurationMs else session.breakDurationMs
        focusDao.insertEvent(
            FocusTimerEventEntity(
                sessionId = sessionId,
                eventType = type.code,
                timestamp = now,
                durationMs = breakLen,
            ),
        )
        val breakEnd = now + breakLen
        val updatedSession = session.copy(expectedEndTime = breakEnd)
            .also { focusDao.updateSession(it) }
        alarmScheduler.scheduleSessionAlarms(updatedSession, breakEnd, isPaused = false)
    }

    override suspend fun endBreak(sessionId: Long) {
        sessionMutex.withLock { endBreakLocked(sessionId) }
    }

    private suspend fun endBreakLocked(sessionId: Long) = withContext(Dispatchers.IO) {
        val session = focusDao.getSessionById(sessionId) ?: return@withContext
        if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) return@withContext
        val now = System.currentTimeMillis()
        val events = focusDao.getEventsForSession(sessionId)
        val state = pomodoroEngine.evaluateCurrentPhase(session, events, now)
        if (state.phase != PomodoroPhase.SHORT_BREAK && state.phase != PomodoroPhase.LONG_BREAK) {
            return@withContext
        }
        resumeSessionLocked(sessionId)
    }

    override suspend fun handlePhaseAlarmTransition(sessionId: Long): String? =
        sessionMutex.withLock { handlePhaseAlarmTransitionLocked(sessionId) }

    private suspend fun handlePhaseAlarmTransitionLocked(sessionId: Long): String? =
        withContext(Dispatchers.IO) {
            val session = focusDao.getSessionById(sessionId) ?: return@withContext null
            if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) {
                return@withContext null
            }
            val now = System.currentTimeMillis()
            val mode = FocusMode.fromString(session.mode)
            val events = focusDao.getEventsForSession(sessionId)
            val state = pomodoroEngine.evaluateCurrentPhase(session, events, now)

            // Phase-aware: due break resumes for every mode; due focus ends
            // only TIMER, starts a break for POMODORO, never ends STOPWATCH.
            // Paused/completed/not-yet-due is a no-op, so stale alarms or
            // monitor polls cannot flap phases.
            when (PhaseTransitionDecider.decide(mode, state.phase, state.remainingPhaseMs)) {
                PhaseTransitionAction.NONE -> null
                PhaseTransitionAction.END_SESSION -> {
                    endSessionLocked(sessionId, markDeleted = false)
                    "Focus Timer Complete!"
                }
                PhaseTransitionAction.START_BREAK -> {
                    val nextPhase = pomodoroEngine.nextPhaseAfterFocus(
                        completedFocusRounds = state.completedFocusRounds + 1,
                        roundsPerCycle = session.pomodoroRoundsPerCycle,
                    )
                    startBreakLocked(
                        sessionId,
                        isLongBreak = nextPhase == PomodoroPhase.LONG_BREAK,
                        bypassBreakLimit = true,
                    )
                    if (nextPhase == PomodoroPhase.LONG_BREAK) {
                        "Round complete — Long Break started"
                    } else {
                        "Round complete — Short Break started"
                    }
                }
                PhaseTransitionAction.RESUME_FROM_BREAK -> {
                    resumeSessionLocked(sessionId)
                    "Break finished — Back to Focus!"
                }
            }
        }

    override suspend fun checkAndAutoPauseForInactivity(sessionId: Long): Boolean =
        sessionMutex.withLock { checkAndAutoPauseForInactivityLocked(sessionId) }

    private suspend fun checkAndAutoPauseForInactivityLocked(sessionId: Long): Boolean =
        withContext(Dispatchers.IO) {
            val session = focusDao.getSessionById(sessionId) ?: return@withContext false
            if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) {
                return@withContext false
            }
            val now = System.currentTimeMillis()
            val events = focusDao.getEventsForSession(sessionId)
            val state = pomodoroEngine.evaluateCurrentPhase(session, events, now)
            if (state.phase == PomodoroPhase.PAUSED) return@withContext false

            val lastFtTs = events.lastOrNull()?.timestamp ?: session.startTime
            val productivePkgs = usageDao.getInstalledProductiveAppIds()
            val lastProductiveTs = if (productivePkgs.isNotEmpty()) {
                usageDao.getLatestEventTimestampForPackages(productivePkgs) ?: 0L
            } else {
                0L
            }
            val lastActivityTs = maxOf(lastFtTs, lastProductiveTs)

            if (statsEngine.shouldAutoPauseForInactivity(lastActivityTs, now)) {
                pauseSessionLocked(sessionId)
                true
            } else {
                val thresholdMs = FocusDefaults.FT_INACTIVITY_THRESHOLD_HOURS * 3_600_000L
                val remainingToIdleMs = (thresholdMs - (now - lastActivityTs)).coerceAtLeast(60_000L)
                alarmScheduler.rescheduleInactivityCheck(sessionId, now + remainingToIdleMs + 300_000L)
                false
            }
        }

    override suspend fun endSession(sessionId: Long, markDeleted: Boolean): AfterSessionResult? =
        sessionMutex.withLock { endSessionLocked(sessionId, markDeleted) }

    private suspend fun endSessionLocked(
        sessionId: Long,
        markDeleted: Boolean,
    ): AfterSessionResult? =
withContext(Dispatchers.IO) {
            val session = focusDao.getSessionById(sessionId) ?: return@withContext null
            if (FocusSessionStatus.fromString(session.status) != FocusSessionStatus.ACTIVE) return@withContext null

            val now = System.currentTimeMillis()
            val events = focusDao.getEventsForSession(sessionId)
            alarmScheduler.cancelSessionAlarms(sessionId)
            FocusAlarmReceiver.cancelAlertNotifications(context)
            stopTimerNotificationService()
            stopFocusMusicService(paused = false)

            if (markDeleted) {
                focusDao.updateSession(
                    session.copy(
                        status = FocusSessionStatus.DELETED.name,
                        endTime = now,
                    ),
                )
                return@withContext null
            }

            val todayKey = synchronized(dateFormat) { dateFormat.format(Date(now)) }
            val previousTodayMs = focusDao.getTotalNetFocusForDate(todayKey)
            val stats = statsEngine.calculateSessionStats(
                sessionStartMs = session.startTime,
                sessionEndMs = now,
                mode = FocusMode.fromString(session.mode),
                expectedEndMs = session.expectedEndTime,
                breakDurationMs = session.breakDurationMs,
                longBreakDurationMs = session.longBreakDurationMs,
                events = events,
            )

            focusDao.updateSession(
                session.copy(
                    status = FocusSessionStatus.COMPLETED.name,
                    endTime = now,
                ),
            )

            if (stats.dailySegments.isNotEmpty()) {
                val statEntities = stats.dailySegments.map { seg ->
                    FocusTimerSessionStatsEntity(
                        sessionId = sessionId,
                        dateKey = seg.dateKey,
                        dayStartMs = seg.dayStartMs,
                        netFocusMs = seg.netFocusMs,
                        totalBreakMs = seg.totalBreakMs,
                        excessBreakCreditMs = seg.excessBreakCreditMs,
                        tagId = session.tagId,
                        createdAt = now,
                    )
                }
                focusDao.insertSessionStats(statEntities)
            }

            // Record filtered (>6s) distracting/allowed app usage during session window
            val trackedApps = focusDao.getAllowedApps().map { it.appId }.distinct()
            val rawUsage = mutableMapOf<String, Long>()
            for (pkg in trackedApps) {
                val ms = usageSyncManager.queryAppUsageInWindow(pkg, session.startTime, now)
                if (ms > 0L) rawUsage[pkg] = ms
            }
            val filtered = statsEngine.filterSessionAppUsage(rawUsage)
            if (filtered.isNotEmpty()) {
                focusDao.insertSessionAppUsages(
                    filtered.map { (pkg, ms) ->
                        FocusTimerSessionAppUsageEntity(
                            sessionId = sessionId,
                            appId = pkg,
                            usageMs = ms,
                            createdAt = now,
                        )
                    },
                )
            }

            val productivePkgs = usageDao.getInstalledProductiveAppIds().toSet()
            var productiveMs = 0L
            var distractingMs = 0L
            filtered.forEach { (pkg, ms) ->
                if (pkg in productivePkgs) productiveMs += ms else distractingMs += ms
            }

            // Update Focus Schedule streak (+1/day on REPEAT schedules)
            val scheduleId = session.scheduleId
            if (scheduleId != null) {
                val schedule = focusDao.getScheduleById(scheduleId)
                if (schedule != null) {
                    val todayMidnight = usageSyncManager.startOfDayMillis(now)
                    val (newStreak, newTs) = scheduleEngine.computeUpdatedStreak(
                        currentStreak = schedule.streakCount,
                        streakUpdatedTimestamp = schedule.streakUpdatedTimestamp,
                        todayMidnightMs = todayMidnight,
                        scheduleType = ScheduleType.fromString(schedule.scheduleType),
                    )
                    if (newStreak != schedule.streakCount || newTs != schedule.streakUpdatedTimestamp) {
                        focusDao.updateSchedule(
                            schedule.copy(
                                streakCount = newStreak,
                                streakUpdatedTimestamp = newTs,
                                updatedAt = now,
                            ),
                        )
                    }
                    focusDao.getScheduleDayWise(scheduleId, todayKey)?.let { dayWise ->
                        focusDao.updateScheduleDayWise(
                            dayWise.copy(completedSessionId = sessionId, status = "COMPLETED"),
                        )
                    }
                }
            }

            val config = getConfig()
            val examName = prefs.getString("OB_SELECTED_EXAM_NAME", null)
            val baseResult = afterSessionEngine.evaluate(
                previousTodayFocusMs = previousTodayMs,
                sessionFocusMs = stats.totalNetFocusMs,
                dailyGoalMins = config.dailyStudyGoalMins,
                examName = examName,
            )
            baseResult.copy(
                sessionId = sessionId,
                sessionStartMs = session.startTime,
                productiveAppUsageMs = productiveMs,
                distractingAppUsageMs = distractingMs,
                sessionAppsCount = filtered.size,
            )
        }

    override suspend fun discardCompletedSession(sessionId: Long) = sessionMutex.withLock {
        withContext(Dispatchers.IO) {
        val session = focusDao.getSessionById(sessionId) ?: return@withContext
        focusDao.updateSession(session.copy(status = FocusSessionStatus.DELETED.name))
        focusDao.deleteSessionStatsForSession(sessionId)
            focusDao.deleteSessionAppUsageForSession(sessionId)
        }
    }

    override suspend fun saveSessionNotes(sessionId: Long, notes: String) = withContext(Dispatchers.IO) {
        if (sessionId <= 0L) return@withContext
        focusDao.updateSessionNotes(sessionId, notes.trim())
    }

    override suspend fun endActiveSessionOnClockTamper(): Boolean = sessionMutex.withLock {
        val active = focusDao.getActiveSession() ?: return@withLock false
        endSessionLocked(active.id, markDeleted = false)
        true
    }

    override suspend fun saveSchedule(schedule: FocusScheduleConfigEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = if (schedule.id == 0L) {
            focusDao.insertSchedule(schedule.copy(createdAt = now, updatedAt = now))
        } else {
            focusDao.updateSchedule(schedule.copy(updatedAt = now))
            schedule.id
        }
        val saved = focusDao.getScheduleById(id) ?: schedule.copy(id = id)
        alarmScheduler.scheduleNextWindowFor(saved, now)
        id
    }

    override suspend fun toggleScheduleEnabled(scheduleId: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        val existing = focusDao.getScheduleById(scheduleId) ?: return@withContext
        val newStatus = if (enabled) ScheduleConfigStatus.ACTIVE.name else ScheduleConfigStatus.DRAFT.name
        val updated = existing.copy(configStatus = newStatus, updatedAt = System.currentTimeMillis())
        focusDao.updateSchedule(updated)
        if (enabled) {
            alarmScheduler.scheduleNextWindowFor(updated)
        } else {
            alarmScheduler.cancelScheduleAlarms(scheduleId)
        }
    }

    override suspend fun deleteSchedule(scheduleId: Long) = withContext(Dispatchers.IO) {
        val existing = focusDao.getScheduleById(scheduleId) ?: return@withContext
        focusDao.updateSchedule(
            existing.copy(
                configStatus = ScheduleConfigStatus.DELETED.name,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        alarmScheduler.cancelScheduleAlarms(scheduleId)
    }

    override suspend fun skipScheduleDate(scheduleId: Long, dateKey: String) = withContext(Dispatchers.IO) {
        focusDao.insertDeleteEntry(
            FocusScheduleDeleteEntryEntity(
                scheduleId = scheduleId,
                deletedDateKey = dateKey,
            ),
        )
        val schedule = focusDao.getScheduleById(scheduleId) ?: return@withContext
        alarmScheduler.scheduleNextWindowFor(schedule)
    }

    private fun startTimerNotificationService() {
        val intent = Intent(context, FocusTimerNotificationService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private fun stopTimerNotificationService() {
        runCatching {
            context.stopService(Intent(context, FocusTimerNotificationService::class.java))
        }
    }

    private fun stopFocusMusicService(paused: Boolean = false) {
        runCatching {
            context.stopService(Intent(context, FocusMusicService::class.java))
        }
        val cur = musicStateHolder.state.value
        if (cur.isPlaying) {
            val msg = if (paused && cur.selectedTrackId != "NO_SOUND") "Paused" else "Music stopped"
            musicStateHolder.update(cur.copy(isPlaying = false, statusMessage = msg))
        }
    }

    private fun isExemptFromAutoFocusBlock(appId: String): Boolean {
        val lower = appId.lowercase(Locale.ROOT)
        if (lower == context.packageName.lowercase(Locale.ROOT)) return true
        if (appId in FocusDefaults.UNSUPPORTED_APPS) return true
        if (FocusDefaults.LAUNCHER_PACKAGE_TOKENS.any { lower.contains(it) }) return true
        return lower == "com.android.settings" ||
            lower.contains("dialer") ||
            lower.contains("telecom") ||
            lower.contains("packageinstaller") ||
            lower.contains("permissioncontroller") ||
            lower.contains("inputmethod")
    }
}

internal data class FocusAccessSets(
    val blocked: Set<String>,
    val restricted: Set<String>,
    val allowed: Set<String>,
)

internal fun resolveFocusAccessSets(
    allowedEntries: List<FocusTimerAllowedAppEntity>,
    installedDistractingIds: Set<String>,
    isExempt: (String) -> Boolean,
): FocusAccessSets {
    val blocked = mutableSetOf<String>()
    val restricted = mutableSetOf<String>()
    val allowed = mutableSetOf<String>()

    allowedEntries.forEach { entry ->
        when (AppAccessControl.fromString(entry.accessControl)) {
            AppAccessControl.BLOCKED -> blocked.add(entry.appId)
            AppAccessControl.RESTRICTED -> restricted.add(entry.appId)
            AppAccessControl.ALLOWED -> allowed.add(entry.appId)
        }
    }

    // Only distracting/pre-selected apps default to blocked unless explicitly ALLOWED/RESTRICTED;
    // regular/neutral installed apps stay allowed by default.
    val defaultDistractingPool = if (allowedEntries.isEmpty()) {
        installedDistractingIds + FocusDefaults.PRE_SELECTED_DISTRACTING_APPS + FocusDefaults.YOUTUBE_PACKAGES
    } else {
        installedDistractingIds
    }
    for (appId in defaultDistractingPool) {
        if (appId !in allowed && appId !in restricted && !isExempt(appId)) {
            blocked.add(appId)
        }
    }

    return FocusAccessSets(blocked = blocked, restricted = restricted, allowed = allowed)
}

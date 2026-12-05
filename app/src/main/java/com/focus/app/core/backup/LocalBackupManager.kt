package com.focus.app.core.backup

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.focus.FocusAlarmScheduler
import com.focus.app.core.notifications.DailyNotificationSendWorker
import com.focus.app.core.stamps.StudyStampPipeline
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local SAF ZIP/JSON exporter & importer (zero cloud/network dependencies).
 */
@Singleton
class LocalBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLimitDao: AppLimitDao,
    private val blockingDao: BlockingDao,
    private val focusDao: FocusDao,
    private val growthDao: GrowthDao,
    private val notificationDao: NotificationDao,
    private val usageDao: UsageDao,
    private val stampPipeline: StudyStampPipeline,
    private val alarmScheduler: FocusAlarmScheduler,
    private val prefs: SharedPreferences,
    private val gson: Gson,
) {

    companion object {
        const val KEY_OB_EXAM_ID = "OB_SELECTED_EXAM_ID"
        const val KEY_OB_EXAM_NAME = "OB_SELECTED_EXAM_NAME"
        const val KEY_OB_SCREEN_BUCKET = "OB_SCREEN_BUCKET_KEY"
    }

    suspend fun exportToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val limits = appLimitDao.getAll()
        val domains = blockingDao.observeBlockedDomains().first()
        val websiteConfigs = blockingDao.observeWebsiteConfigs().first()
        val allowedKeywords = blockingDao.observeAllowedKeywords().first()
        val allowedWebsites = blockingDao.observeAllowedWebsites().first()
        val focusCfg = focusDao.getConfig()
        val focusTags = focusDao.getTags()
        val focusAllowed = focusDao.getAllowedApps()
        val focusRestrictions = focusDao.getAllEnabledRestrictions()
        val focusSchedules = focusDao.getActiveSchedules()
        val focusSessions = focusDao.getAllSessions()
        val focusEvents = focusDao.getAllEvents()
        val focusStats = focusDao.getAllSessionStats()
        val goals = growthDao.getGoalsInRange(0L, Long.MAX_VALUE)
        val stamps = growthDao.getAllActiveStamps()
        val notifTags = notificationDao.getAllUserTags()
        val totalUsage = usageDao.getAllTotalUsage()
        val beforeUsage = usageDao.getAllBeforeRegainUsage()
        val userCategories = usageDao.getAllUserCategories()

        val uiPrefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
        val onboarding = OnboardingProfileBackup(
            selectedExamId = prefs.getString(KEY_OB_EXAM_ID, "").orEmpty(),
            selectedExamName = prefs.getString(KEY_OB_EXAM_NAME, "").orEmpty(),
            screenBucketKey = prefs.getString(KEY_OB_SCREEN_BUCKET, "h3_6").orEmpty(),
            dailyGoalMins = focusCfg?.dailyStudyGoalMins ?: 120,
            selectedSanctuaryTheme = uiPrefs.getString("selected_sanctuary_theme", "nocturnal_aurora").orEmpty(),
            nbScheduleSlotsCsv = uiPrefs.getString(DailyNotificationSendWorker.KEY_NB_SCHEDULE_SLOTS, "").orEmpty(),
            streakRemindersEnabled = uiPrefs.getBoolean("streak_reminders_enabled", true),
        )

        val attachments = linkedMapOf<String, ByteArray>()
        stamps.forEach { stamp ->
            val fullFile = stampPipeline.fullImageFile(stamp.fileName)
            if (fullFile.exists()) {
                attachments["study_snaps/${stamp.fileName}"] = fullFile.readBytes()
            }
            val thumbFile = stampPipeline.thumbImageFile(stamp.fileName)
            if (thumbFile.exists()) {
                attachments["study_snaps/thumbs/${stamp.fileName}"] = thumbFile.readBytes()
            }
        }

        val payload = FocusBackupPayload(
            appLimits = limits,
            blockedDomains = domains,
            websiteConfigs = websiteConfigs,
            allowedKeywords = allowedKeywords,
            allowedWebsites = allowedWebsites,
            focusConfig = focusCfg,
            focusTags = focusTags,
            focusAllowedApps = focusAllowed,
            focusRestrictions = focusRestrictions,
            focusSchedules = focusSchedules,
            focusSessions = focusSessions,
            focusEvents = focusEvents,
            focusSessionStats = focusStats,
            dailyStudyGoals = goals,
            studyStamps = stamps,
            notificationUserTags = notifTags,
            userTotalUsage = totalUsage,
            beforeRegainUsage = beforeUsage,
            userAppCategories = userCategories,
            onboardingProfile = onboarding,
        )

        val json = gson.toJson(payload)
        val zipBytes = BackupZipCodec.encodeBackupZip(json, attachments)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(zipBytes)
        } ?: error("Unable to open output stream for backup URI")

        limits.size + domains.size + focusSchedules.size + focusSessions.size +
            stamps.size + goals.size + notifTags.size
    }

    suspend fun importFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read backup URI")

        val decoded = BackupZipCodec.decodeBackupArchive(rawBytes)
        val json = decoded?.jsonPayload ?: rawBytes.toString(Charsets.UTF_8)
        val payload = gson.fromJson(json, FocusBackupPayload::class.java)
            ?: error("Invalid backup payload")

        payload.appLimits.forEach { appLimitDao.upsert(it) }
        payload.blockedDomains.forEach { blockingDao.upsertBlockedDomain(it) }
        payload.websiteConfigs.forEach { blockingDao.upsertWebsiteConfig(it) }
        payload.allowedKeywords.forEach { blockingDao.upsertAllowedKeyword(it) }
        payload.allowedWebsites.forEach { blockingDao.upsertAllowedWebsite(it) }
        payload.focusConfig?.let { focusDao.upsertConfig(it.copy(id = 1)) }
        payload.focusTags.forEach { focusDao.insertTag(it) }
        payload.focusAllowedApps.forEach { focusDao.upsertAllowedApp(it) }
        payload.focusRestrictions.forEach { focusDao.upsertRestriction(it) }
        payload.focusSchedules.forEach { focusDao.insertSchedule(it) }
        if (payload.focusSessions.isNotEmpty()) {
            focusDao.insertSessions(payload.focusSessions)
        }
        if (payload.focusEvents.isNotEmpty()) {
            focusDao.insertEvents(payload.focusEvents)
        }
        if (payload.focusSessionStats.isNotEmpty()) {
            focusDao.insertSessionStatsList(payload.focusSessionStats)
        }
        if (payload.dailyStudyGoals.isNotEmpty()) {
            growthDao.upsertGoals(payload.dailyStudyGoals)
        }
        val attachments = decoded?.attachmentsByPath.orEmpty()
        payload.studyStamps.forEach { stamp ->
            attachments["study_snaps/${stamp.fileName}"]?.let { bytes ->
                stampPipeline.fullImageFile(stamp.fileName).writeBytes(bytes)
            }
            attachments["study_snaps/thumbs/${stamp.fileName}"]?.let { bytes ->
                stampPipeline.thumbImageFile(stamp.fileName).writeBytes(bytes)
            }
            growthDao.upsertStamp(stamp)
        }
        if (payload.notificationUserTags.isNotEmpty()) {
            notificationDao.upsertUserTags(payload.notificationUserTags)
        }
        if (payload.userTotalUsage.isNotEmpty()) {
            usageDao.upsertTotalUsageList(payload.userTotalUsage)
        }
        if (payload.beforeRegainUsage.isNotEmpty()) {
            usageDao.upsertBeforeRegainUsageList(payload.beforeRegainUsage)
        }
        if (payload.userAppCategories.isNotEmpty()) {
            usageDao.upsertUserCategories(payload.userAppCategories)
        }
        payload.onboardingProfile?.let { ob ->
            prefs.edit()
                .putString(KEY_OB_EXAM_ID, ob.selectedExamId)
                .putString(KEY_OB_EXAM_NAME, ob.selectedExamName)
                .putString(KEY_OB_SCREEN_BUCKET, ob.screenBucketKey)
                .apply()
            val uiPrefs = context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE)
            uiPrefs.edit()
                .putString("selected_sanctuary_theme", ob.selectedSanctuaryTheme.ifBlank { "nocturnal_aurora" })
                .putString(DailyNotificationSendWorker.KEY_NB_SCHEDULE_SLOTS, ob.nbScheduleSlotsCsv)
                .putBoolean("streak_reminders_enabled", ob.streakRemindersEnabled)
                .apply()
        }

        alarmScheduler.rescheduleAll()
        DailyNotificationSendWorker.scheduleExactNext(context)
        payload.appLimits.size + payload.blockedDomains.size + payload.focusSchedules.size +
            payload.focusSessions.size + payload.studyStamps.size + payload.dailyStudyGoals.size
    }
}

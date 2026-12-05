package com.focus.app.core.backup

import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.database.entity.BeforeRegainUsageEntity
import com.focus.app.core.database.entity.BlockedDomainDetailsEntity
import com.focus.app.core.database.entity.BlockedWebsiteConfigEntity
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FocusTimerEventEntity
import com.focus.app.core.database.entity.FocusTimerSessionEntity
import com.focus.app.core.database.entity.FocusTimerSessionStatsEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.database.entity.NotificationUserTagEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
import com.focus.app.core.database.entity.StudyStampEntity
import com.focus.app.core.database.entity.UserAppCategoryEntity
import com.focus.app.core.database.entity.UserTotalUsageEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class OnboardingProfileBackup(
    val selectedExamId: String = "",
    val selectedExamName: String = "",
    val screenBucketKey: String = "h3_6",
    val dailyGoalMins: Int = 120,
    val selectedSanctuaryTheme: String = "nocturnal_aurora",
    val nbScheduleSlotsCsv: String = "",
    val streakRemindersEnabled: Boolean = true,
)

data class FocusBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val appLimits: List<AppLimitEntity> = emptyList(),
    val blockedDomains: List<BlockedDomainDetailsEntity> = emptyList(),
    val websiteConfigs: List<BlockedWebsiteConfigEntity> = emptyList(),
    val allowedKeywords: List<ProductiveModeAllowedKeywordEntity> = emptyList(),
    val allowedWebsites: List<PMAllowedWebsiteEntity> = emptyList(),
    val focusConfig: FocusTimerConfigEntity? = null,
    val focusTags: List<FtUserTagEntity> = emptyList(),
    val focusAllowedApps: List<FocusTimerAllowedAppEntity> = emptyList(),
    val focusRestrictions: List<FocusTimerAppRestrictionEntity> = emptyList(),
    val focusSchedules: List<FocusScheduleConfigEntity> = emptyList(),
    val focusSessions: List<FocusTimerSessionEntity> = emptyList(),
    val focusEvents: List<FocusTimerEventEntity> = emptyList(),
    val focusSessionStats: List<FocusTimerSessionStatsEntity> = emptyList(),
    val dailyStudyGoals: List<DailyStudyGoalEntity> = emptyList(),
    val studyStamps: List<StudyStampEntity> = emptyList(),
    val notificationUserTags: List<NotificationUserTagEntity> = emptyList(),
    val userTotalUsage: List<UserTotalUsageEntity> = emptyList(),
    val beforeRegainUsage: List<BeforeRegainUsageEntity> = emptyList(),
    val userAppCategories: List<UserAppCategoryEntity> = emptyList(),
    val onboardingProfile: OnboardingProfileBackup? = null,
)

data class DecodedBackupArchive(
    val jsonPayload: String,
    val attachmentsByPath: Map<String, ByteArray> = emptyMap(),
)

object BackupZipCodec {
    private const val BACKUP_ENTRY_NAME = "focus_backup.json"

    fun encodeBackupZip(
        jsonPayload: String,
        attachmentsByPath: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(BACKUP_ENTRY_NAME))
            zos.write(jsonPayload.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            attachmentsByPath.forEach { (path, bytes) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    fun decodeBackupArchive(bytes: ByteArray): DecodedBackupArchive? {
        var json: String? = null
        val attachments = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val data = zis.readBytes()
                    if (entry.name == BACKUP_ENTRY_NAME || (json == null && entry.name.endsWith(".json"))) {
                        json = data.toString(Charsets.UTF_8)
                    } else {
                        attachments[entry.name] = data
                    }
                }
                entry = zis.nextEntry
            }
        }
        return json?.let { DecodedBackupArchive(it, attachments) }
    }

    fun decodeBackupZip(bytes: ByteArray): String? = decodeBackupArchive(bytes)?.jsonPayload
}

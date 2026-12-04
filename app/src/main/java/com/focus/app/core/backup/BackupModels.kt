package com.focus.app.core.backup

import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.database.entity.BlockedDomainDetailsEntity
import com.focus.app.core.database.entity.BlockedWebsiteConfigEntity
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import com.focus.app.core.database.entity.FocusScheduleConfigEntity
import com.focus.app.core.database.entity.FocusTimerAllowedAppEntity
import com.focus.app.core.database.entity.FocusTimerAppRestrictionEntity
import com.focus.app.core.database.entity.FocusTimerConfigEntity
import com.focus.app.core.database.entity.FtUserTagEntity
import com.focus.app.core.database.entity.NotificationUserTagEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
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
)

data class FocusBackupPayload(
    val schemaVersion: Int = 1,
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
    val dailyStudyGoals: List<DailyStudyGoalEntity> = emptyList(),
    val notificationUserTags: List<NotificationUserTagEntity> = emptyList(),
    val onboardingProfile: OnboardingProfileBackup? = null,
)

object BackupZipCodec {
    private const val BACKUP_ENTRY_NAME = "focus_backup.json"

    fun encodeBackupZip(jsonPayload: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(BACKUP_ENTRY_NAME))
            zos.write(jsonPayload.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    fun decodeBackupZip(bytes: ByteArray): String? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == BACKUP_ENTRY_NAME || entry.name.endsWith(".json")) {
                    return zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        return null
    }
}

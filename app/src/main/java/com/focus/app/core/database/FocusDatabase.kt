package com.focus.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.AppHeartbeatEntity
import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.database.entity.AppUsageEntity
import com.focus.app.core.database.entity.AppUsageTodayEntity
import com.focus.app.core.database.entity.BeforeRegainUsageEntity
import com.focus.app.core.database.entity.BlockedDomainDetailsEntity
import com.focus.app.core.database.entity.BlockedWebsiteConfigEntity
import com.focus.app.core.database.entity.DailyStudyGoalEntity
import com.focus.app.core.database.entity.DistractingAppEntity
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.FeatureStatusEntity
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
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.database.entity.MusicFileLastPlayedEntity
import com.focus.app.core.database.entity.NotificationChannelMetaEntity
import com.focus.app.core.database.entity.NotificationCurrentTagEntity
import com.focus.app.core.database.entity.NotificationHistoryEntity
import com.focus.app.core.database.entity.NotificationMetaEntity
import com.focus.app.core.database.entity.NotificationUserTagEntity
import com.focus.app.core.database.entity.PMAllowedWebsiteEntity
import com.focus.app.core.database.entity.PMChannelEventDataEntity
import com.focus.app.core.database.entity.PMWhitelistedKeywordEntity
import com.focus.app.core.database.entity.PhoneLockUnlockEventEntity
import com.focus.app.core.database.entity.ProductiveModeAllowedKeywordEntity
import com.focus.app.core.database.entity.ProductiveModeChannelMetaEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import com.focus.app.core.database.entity.ProductiveModeTagEntity
import com.focus.app.core.database.entity.RegainAppCategoryEntity
import com.focus.app.core.database.entity.StudyStampEntity
import com.focus.app.core.database.entity.UserAppCategoryEntity
import com.focus.app.core.database.entity.UserSelectedLauncherEntity
import com.focus.app.core.database.entity.UserTotalUsageEntity
import com.focus.app.core.database.entity.WebsiteMetaDataEntity

/**
 * Consolidated local-first Room database for Focus.
 * Additional entities and DAOs are added progressively across Milestones M4-M6.
 */
@Database(
    entities = [
        SeedMetaEntity::class,
        EventDataEntity::class,
        AppUsageEntity::class,
        AppUsageTodayEntity::class,
        InstalledAppMetaEntity::class,
        UserAppCategoryEntity::class,
        RegainAppCategoryEntity::class,
        DistractingAppEntity::class,
        BeforeRegainUsageEntity::class,
        UserTotalUsageEntity::class,
        ProductiveModeEventEntity::class,
        PhoneLockUnlockEventEntity::class,
        AppHeartbeatEntity::class,
        FeatureStatusEntity::class,
        AppLimitEntity::class,
        UserSelectedLauncherEntity::class,
        BlockedDomainDetailsEntity::class,
        BlockedWebsiteConfigEntity::class,
        ProductiveModeChannelMetaEntity::class,
        ProductiveModeAllowedKeywordEntity::class,
        PMWhitelistedKeywordEntity::class,
        PMAllowedWebsiteEntity::class,
        WebsiteMetaDataEntity::class,
        ProductiveModeTagEntity::class,
        PMChannelEventDataEntity::class,
        FtUserTagEntity::class,
        FocusTimerSessionEntity::class,
        FocusTimerEventEntity::class,
        FocusTimerConfigEntity::class,
        FocusTimerAllowedAppEntity::class,
        FocusTimerAppRestrictionEntity::class,
        FocusTimerSessionStatsEntity::class,
        FocusTimerSessionAppUsageEntity::class,
        MusicFileLastPlayedEntity::class,
        FocusScheduleConfigEntity::class,
        FocusScheduleDayWiseEntity::class,
        FocusScheduleDeleteEntryEntity::class,
        DailyStudyGoalEntity::class,
        StudyStampEntity::class,
        NotificationMetaEntity::class,
        NotificationUserTagEntity::class,
        NotificationChannelMetaEntity::class,
        NotificationHistoryEntity::class,
        NotificationCurrentTagEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun seedMetaDao(): SeedMetaDao
    abstract fun usageDao(): UsageDao
    abstract fun phoneUnlockDao(): PhoneUnlockDao
    abstract fun featureStatusDao(): FeatureStatusDao
    abstract fun appLimitDao(): AppLimitDao
    abstract fun blockingDao(): BlockingDao
    abstract fun focusDao(): FocusDao
    abstract fun growthDao(): GrowthDao
    abstract fun notificationDao(): NotificationDao
}

package com.focus.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.dao.UsageDao
import com.focus.app.core.database.entity.AppHeartbeatEntity
import com.focus.app.core.database.entity.AppLimitEntity
import com.focus.app.core.database.entity.AppUsageEntity
import com.focus.app.core.database.entity.AppUsageTodayEntity
import com.focus.app.core.database.entity.BeforeRegainUsageEntity
import com.focus.app.core.database.entity.DistractingAppEntity
import com.focus.app.core.database.entity.EventDataEntity
import com.focus.app.core.database.entity.FeatureStatusEntity
import com.focus.app.core.database.entity.InstalledAppMetaEntity
import com.focus.app.core.database.entity.PhoneLockUnlockEventEntity
import com.focus.app.core.database.entity.ProductiveModeEventEntity
import com.focus.app.core.database.entity.RegainAppCategoryEntity
import com.focus.app.core.database.entity.UserAppCategoryEntity
import com.focus.app.core.database.entity.UserSelectedLauncherEntity
import com.focus.app.core.database.entity.UserTotalUsageEntity

/**
 * Consolidated local-first Room database for Focus.
 * Additional entities and DAOs are added progressively across Milestones M3-M6.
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
    ],
    version = 3,
    exportSchema = false,
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun seedMetaDao(): SeedMetaDao
    abstract fun usageDao(): UsageDao
    abstract fun phoneUnlockDao(): PhoneUnlockDao
    abstract fun featureStatusDao(): FeatureStatusDao
    abstract fun appLimitDao(): AppLimitDao
}

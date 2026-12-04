package com.focus.app.core.di

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import com.focus.app.core.database.FocusDatabase
import com.focus.app.core.database.SeedMetaDao
import com.focus.app.core.database.dao.AppLimitDao
import com.focus.app.core.database.dao.BlockingDao
import com.focus.app.core.database.dao.FeatureStatusDao
import com.focus.app.core.database.dao.FocusDao
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.dao.NotificationDao
import com.focus.app.core.database.dao.PhoneUnlockDao
import com.focus.app.core.database.dao.UsageDao
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module providing the consolidated local Room database, DAOs, and preferences.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFocusDatabase(@ApplicationContext context: Context): FocusDatabase {
        return Room.databaseBuilder(
            context,
            FocusDatabase::class.java,
            "focus.db",
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideSeedMetaDao(database: FocusDatabase): SeedMetaDao = database.seedMetaDao()

    @Provides
    fun provideUsageDao(database: FocusDatabase): UsageDao = database.usageDao()

    @Provides
    fun providePhoneUnlockDao(database: FocusDatabase): PhoneUnlockDao = database.phoneUnlockDao()

    @Provides
    fun provideFeatureStatusDao(database: FocusDatabase): FeatureStatusDao = database.featureStatusDao()

    @Provides
    fun provideAppLimitDao(database: FocusDatabase): AppLimitDao = database.appLimitDao()

    @Provides
    fun provideBlockingDao(database: FocusDatabase): BlockingDao = database.blockingDao()

    @Provides
    fun provideFocusDao(database: FocusDatabase): FocusDao = database.focusDao()

    @Provides
    fun provideGrowthDao(database: FocusDatabase): GrowthDao = database.growthDao()

    @Provides
    fun provideNotificationDao(database: FocusDatabase): NotificationDao = database.notificationDao()

    @Provides
    @Singleton
    fun provideSharedPreferences(@ApplicationContext context: Context): SharedPreferences {
        return context.getSharedPreferences("focus_app_prefs", Context.MODE_PRIVATE)
    }

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()
}

package com.focus.app.core.di

import com.focus.app.core.focus.FocusRepository
import com.focus.app.core.focus.LocalFocusRepository
import com.focus.app.core.limits.LimitRepository
import com.focus.app.core.limits.LocalLimitRepository
import com.focus.app.core.usage.LocalUsageRepository
import com.focus.app.core.usage.UsageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindUsageRepository(impl: LocalUsageRepository): UsageRepository

    @Binds
    @Singleton
    abstract fun bindLimitRepository(impl: LocalLimitRepository): LimitRepository

    @Binds
    @Singleton
    abstract fun bindFocusRepository(impl: LocalFocusRepository): FocusRepository
}

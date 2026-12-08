package com.adnan.personallifetracker.feature.wellbeing.di

import com.adnan.personallifetracker.feature.wellbeing.data.AndroidUsageStatsRepository
import com.adnan.personallifetracker.feature.wellbeing.domain.UsageStatsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WellbeingModule {
    @Binds
    @Singleton
    abstract fun bindUsageStatsRepository(impl: AndroidUsageStatsRepository): UsageStatsRepository
}

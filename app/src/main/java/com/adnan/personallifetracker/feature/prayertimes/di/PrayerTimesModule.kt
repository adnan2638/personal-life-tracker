package com.adnan.personallifetracker.feature.prayertimes.di

import com.adnan.personallifetracker.feature.prayertimes.data.DataStorePrayerSettingsRepository
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PrayerTimesModule {
    @Binds
    @Singleton
    abstract fun bindPrayerSettingsRepository(impl: DataStorePrayerSettingsRepository): PrayerSettingsRepository
}

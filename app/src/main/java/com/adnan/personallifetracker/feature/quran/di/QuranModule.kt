package com.adnan.personallifetracker.feature.quran.di

import com.adnan.personallifetracker.feature.quran.data.DataStoreDailySurahPreferencesRepository
import com.adnan.personallifetracker.feature.quran.data.QuranRepositoryImpl
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferencesRepository
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class QuranModule {
    @Binds
    @Singleton
    abstract fun bindQuranRepository(impl: QuranRepositoryImpl): QuranRepository

    @Binds
    @Singleton
    abstract fun bindDailySurahPreferencesRepository(
        impl: DataStoreDailySurahPreferencesRepository,
    ): DailySurahPreferencesRepository
}

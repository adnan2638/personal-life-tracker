package com.adnan.personallifetracker.feature.tafsir.di

import com.adnan.personallifetracker.feature.tafsir.data.TafsirRepositoryImpl
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TafsirModule {
    @Binds
    @Singleton
    abstract fun bindTafsirRepository(impl: TafsirRepositoryImpl): TafsirRepository
}

package com.adnan.personallifetracker.feature.salah.di

import com.adnan.personallifetracker.feature.salah.data.SalahRepositoryImpl
import com.adnan.personallifetracker.feature.salah.domain.SalahRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SalahModule {
    @Binds
    @Singleton
    abstract fun bindSalahRepository(impl: SalahRepositoryImpl): SalahRepository
}

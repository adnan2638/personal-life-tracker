package com.adnan.personallifetracker.feature.routines.di

import com.adnan.personallifetracker.feature.routines.data.RoutineRepositoryImpl
import com.adnan.personallifetracker.feature.routines.domain.RoutineRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RoutineModule {
    @Binds
    @Singleton
    abstract fun bindRoutineRepository(impl: RoutineRepositoryImpl): RoutineRepository
}

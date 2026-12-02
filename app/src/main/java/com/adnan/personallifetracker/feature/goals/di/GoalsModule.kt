package com.adnan.personallifetracker.feature.goals.di

import com.adnan.personallifetracker.feature.goals.data.RoomGoalRepository
import com.adnan.personallifetracker.feature.goals.data.local.GoalDao
import com.adnan.personallifetracker.feature.goals.domain.GoalRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object GoalsModule {
    @Provides
    @Singleton
    fun provideGoalRepository(goalDao: GoalDao): GoalRepository = RoomGoalRepository(goalDao)
}

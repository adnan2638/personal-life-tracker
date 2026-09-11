package com.adnan.personallifetracker.feature.habits.di

import com.adnan.personallifetracker.feature.habits.data.RoomHabitRepository
import com.adnan.personallifetracker.feature.habits.data.local.HabitDao
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object HabitsModule {
    @Provides
    @Singleton
    fun provideHabitRepository(habitDao: HabitDao): HabitRepository =
        RoomHabitRepository(habitDao)
}


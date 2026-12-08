package com.adnan.personallifetracker.feature.pomodoro.di

import com.adnan.personallifetracker.core.notifications.AndroidPomodoroNotifier
import com.adnan.personallifetracker.core.scheduling.AndroidPomodoroAlarmScheduler
import com.adnan.personallifetracker.feature.pomodoro.data.PomodoroRepositoryImpl
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroAlarmScheduler
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroNotifier
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PomodoroModule {
    @Binds
    @Singleton
    abstract fun bindPomodoroRepository(impl: PomodoroRepositoryImpl): PomodoroRepository

    @Binds
    @Singleton
    abstract fun bindPomodoroAlarmScheduler(impl: AndroidPomodoroAlarmScheduler): PomodoroAlarmScheduler

    @Binds
    @Singleton
    abstract fun bindPomodoroNotifier(impl: AndroidPomodoroNotifier): PomodoroNotifier
}

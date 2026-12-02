package com.adnan.personallifetracker.feature.reminders.di

import com.adnan.personallifetracker.core.notifications.AndroidReminderNotifier
import com.adnan.personallifetracker.core.notifications.ReminderNotificationChannels
import com.adnan.personallifetracker.core.scheduling.AndroidReminderAlarmScheduler
import com.adnan.personallifetracker.feature.habits.data.local.HabitDao
import com.adnan.personallifetracker.feature.reminders.data.LegacyHabitReminderBridge
import com.adnan.personallifetracker.feature.reminders.data.RoomReminderRepository
import com.adnan.personallifetracker.feature.reminders.data.RoomReminderTargetRepository
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderDao
import com.adnan.personallifetracker.feature.reminders.domain.DeleteReminderUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ObserveReminderStatusUseCase
import com.adnan.personallifetracker.feature.reminders.domain.PruneOrphanedRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.RecordReminderDeliveryUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderAlarmScheduler
import com.adnan.personallifetracker.feature.reminders.domain.ReminderNotifier
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderEnabledUseCase
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderUseCase
import com.adnan.personallifetracker.feature.tasks.data.local.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RemindersModule {

    @Provides
    @Singleton
    fun provideReminderRepository(reminderDao: ReminderDao): ReminderRepository =
        RoomReminderRepository(reminderDao)

    @Provides
    @Singleton
    fun provideReminderTargetRepository(
        taskDao: TaskDao,
        habitDao: HabitDao,
    ): ReminderTargetRepository = RoomReminderTargetRepository(taskDao, habitDao)

    @Provides
    @Singleton
    fun provideReminderAlarmScheduler(
        impl: AndroidReminderAlarmScheduler,
    ): ReminderAlarmScheduler = impl

    @Provides
    @Singleton
    fun provideReminderNotifier(
        impl: AndroidReminderNotifier,
        channels: ReminderNotificationChannels,
    ): ReminderNotifier {
        channels.ensureCreated()
        return impl
    }

    @Provides
    @Singleton
    fun provideReconcileRemindersUseCase(
        repository: ReminderRepository,
        targetRepository: ReminderTargetRepository,
        alarmScheduler: ReminderAlarmScheduler,
        notifier: ReminderNotifier,
    ): ReconcileRemindersUseCase = ReconcileRemindersUseCase(
        reminderRepository = repository,
        targetRepository = targetRepository,
        alarmScheduler = alarmScheduler,
        notifier = notifier,
    )

    @Provides
    @Singleton
    fun provideSetReminderUseCase(
        repository: ReminderRepository,
        targetRepository: ReminderTargetRepository,
    ): SetReminderUseCase = SetReminderUseCase(repository, targetRepository)

    @Provides
    @Singleton
    fun provideSetReminderEnabledUseCase(
        repository: ReminderRepository,
    ): SetReminderEnabledUseCase = SetReminderEnabledUseCase(repository)

    @Provides
    @Singleton
    fun provideDeleteReminderUseCase(repository: ReminderRepository): DeleteReminderUseCase =
        DeleteReminderUseCase(repository)

    @Provides
    @Singleton
    fun providePruneOrphanedRemindersUseCase(
        repository: ReminderRepository,
        targetRepository: ReminderTargetRepository,
    ): PruneOrphanedRemindersUseCase = PruneOrphanedRemindersUseCase(repository, targetRepository)

    @Provides
    @Singleton
    fun provideObserveReminderStatusUseCase(
        repository: ReminderRepository,
        targetRepository: ReminderTargetRepository,
        alarmScheduler: ReminderAlarmScheduler,
        notifier: ReminderNotifier,
    ): ObserveReminderStatusUseCase = ObserveReminderStatusUseCase(
        reminderRepository = repository,
        targetRepository = targetRepository,
        alarmScheduler = alarmScheduler,
        notifier = notifier,
    )

    @Provides
    @Singleton
    fun provideRecordReminderDeliveryUseCase(
        repository: ReminderRepository,
    ): RecordReminderDeliveryUseCase = RecordReminderDeliveryUseCase(repository)

    @Provides
    @Singleton
    fun provideLegacyHabitReminderBridge(
        repository: ReminderRepository,
    ): LegacyHabitReminderBridge = LegacyHabitReminderBridge(repository)
}

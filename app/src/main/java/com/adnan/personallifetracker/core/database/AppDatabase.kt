package com.adnan.personallifetracker.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.adnan.personallifetracker.feature.tasks.data.local.TaskCategoryDao
import com.adnan.personallifetracker.feature.tasks.data.local.TaskCategoryEntity
import com.adnan.personallifetracker.feature.tasks.data.local.TaskDao
import com.adnan.personallifetracker.feature.tasks.data.local.TaskEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitCompletionEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitDao
import com.adnan.personallifetracker.feature.goals.data.local.GoalDao
import com.adnan.personallifetracker.feature.goals.data.local.GoalEntity
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroDao
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroSessionEntity
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroTimerStateEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranConfigEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranDailyCompletionEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranDao
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderDao
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderEntity

@Database(
    entities = [
        TaskEntity::class,
        TaskCategoryEntity::class,
        HabitEntity::class,
        HabitCompletionEntity::class,
        GoalEntity::class,
        ReminderEntity::class,
        PomodoroTimerStateEntity::class,
        PomodoroSessionEntity::class,
        QuranConfigEntity::class,
        QuranDailyCompletionEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun taskCategoryDao(): TaskCategoryDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
    abstract fun reminderDao(): ReminderDao
    abstract fun pomodoroDao(): PomodoroDao
    abstract fun quranDao(): QuranDao
}

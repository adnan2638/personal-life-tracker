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

@Database(
    entities = [
        TaskEntity::class,
        TaskCategoryEntity::class,
        HabitEntity::class,
        HabitCompletionEntity::class,
        GoalEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun taskCategoryDao(): TaskCategoryDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
}

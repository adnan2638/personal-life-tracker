package com.adnan.personallifetracker.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.adnan.personallifetracker.core.database.AppDatabase
import com.adnan.personallifetracker.feature.tasks.data.local.TaskCategoryDao
import com.adnan.personallifetracker.feature.tasks.data.local.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    private val migration1To2 = object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS habit (id TEXT NOT NULL, name TEXT NOT NULL, notes TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, archivedAt INTEGER, PRIMARY KEY(id))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_habit_archivedAt ON habit(archivedAt)")
        db.execSQL("CREATE TABLE IF NOT EXISTS habit_completion (habitId TEXT NOT NULL, date TEXT NOT NULL, completedAt INTEGER NOT NULL, PRIMARY KEY(habitId, date))")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_habit_completion_habitId ON habit_completion(habitId)")
    } }
    @Provides @Singleton fun provideDatabase(@ApplicationContext context: Context): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "personal-life-tracker.db").addMigrations(migration1To2).build()
    @Provides fun provideTaskDao(database: AppDatabase): TaskDao = database.taskDao()
    @Provides fun provideTaskCategoryDao(database: AppDatabase): TaskCategoryDao = database.taskCategoryDao()
    @Provides fun provideHabitDao(database: AppDatabase): com.adnan.personallifetracker.feature.habits.data.local.HabitDao = database.habitDao()
}

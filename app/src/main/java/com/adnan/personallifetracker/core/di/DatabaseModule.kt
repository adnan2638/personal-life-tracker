package com.adnan.personallifetracker.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.adnan.personallifetracker.core.database.AppDatabase
import com.adnan.personallifetracker.feature.goals.data.local.GoalDao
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
    private val migration2To3 = object : Migration(2, 3) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE habit ADD COLUMN frequency TEXT NOT NULL DEFAULT 'WEEKLY'")
        db.execSQL("ALTER TABLE habit ADD COLUMN targetPerWeek INTEGER NOT NULL DEFAULT 7")
        db.execSQL("ALTER TABLE habit ADD COLUMN expectedTime TEXT")
        db.execSQL("ALTER TABLE habit ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
    } }
    /**
     * Adds the standalone `goal` table. Goals are independent of tasks and habits, so no
     * existing table is touched and no historical row is rewritten.
     * The DDL must match Room's generated schema exactly, including index names.
     */
    private val migration3To4 = object : Migration(3, 4) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal` (" +
                "`id` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`notes` TEXT, " +
                "`progress` INTEGER NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`targetDate` TEXT, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "`completedAt` INTEGER, " +
                "`archivedAt` INTEGER, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_status` ON `goal` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_archivedAt` ON `goal` (`archivedAt`)")
    } }
    @Provides @Singleton fun provideDatabase(@ApplicationContext context: Context): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "personal-life-tracker.db").addMigrations(migration1To2, migration2To3, migration3To4).build()
    @Provides fun provideTaskDao(database: AppDatabase): TaskDao = database.taskDao()
    @Provides fun provideTaskCategoryDao(database: AppDatabase): TaskCategoryDao = database.taskCategoryDao()
    @Provides fun provideHabitDao(database: AppDatabase): com.adnan.personallifetracker.feature.habits.data.local.HabitDao = database.habitDao()
    @Provides fun provideGoalDao(database: AppDatabase): GoalDao = database.goalDao()
}

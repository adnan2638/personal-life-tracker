package com.adnan.personallifetracker.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.adnan.personallifetracker.core.database.AppDatabase
import com.adnan.personallifetracker.feature.goals.data.local.GoalDao
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroDao
import com.adnan.personallifetracker.feature.quran.data.local.QuranDao
import com.adnan.personallifetracker.feature.routines.data.local.RoutineDao
import com.adnan.personallifetracker.feature.salah.data.local.SalahDao
import com.adnan.personallifetracker.feature.study.data.local.StudyDao
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirDao
import com.adnan.personallifetracker.feature.tasks.data.local.TaskCategoryDao
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderDao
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
    /**
     * Adds the standalone `reminder` table (Batch 8). No existing table is altered and no
     * historical row is rewritten, so task/habit/goal data is preserved untouched.
     * The DDL must match Room's generated schema exactly, including index names.
     */
    private val migration4To5 = object : Migration(4, 5) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminder` (" +
                "`id` TEXT NOT NULL, " +
                "`targetType` TEXT NOT NULL, " +
                "`targetId` TEXT NOT NULL, " +
                "`enabled` INTEGER NOT NULL, " +
                "`scheduledDate` TEXT NOT NULL, " +
                "`scheduledTime` TEXT NOT NULL, " +
                "`repeatRule` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "`lastFiredAt` INTEGER, " +
                "`targetArchived` INTEGER NOT NULL, " +
                "`targetCompleted` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reminder_target` ON `reminder` (`targetType`, `targetId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_enabled` ON `reminder` (`enabled`)")
    } }
    private val migration5To6 = object : Migration(5, 6) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pomodoro_timer_state` (" +
                "`id` TEXT NOT NULL, " +
                "`sessionType` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`endAtMillis` INTEGER, " +
                "`remainingMillis` INTEGER NOT NULL, " +
                "`completedFocusInCycle` INTEGER NOT NULL, " +
                "`linkedTaskId` TEXT, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pomodoro_session` (" +
                "`id` TEXT NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`sessionType` TEXT NOT NULL, " +
                "`durationMinutes` INTEGER NOT NULL, " +
                "`linkedTaskId` TEXT, " +
                "`completedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_pomodoro_session_date` ON `pomodoro_session` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_pomodoro_session_linkedTaskId` ON `pomodoro_session` (`linkedTaskId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quran_config` (" +
                "`id` TEXT NOT NULL, " +
                "`startDate` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quran_daily_completion` (" +
                "`date` TEXT NOT NULL, " +
                "`surahNumber` INTEGER NOT NULL, " +
                "`completedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`date`, `surahNumber`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_quran_daily_completion_date` ON `quran_daily_completion` (`date`)")
    } }
    private val migration6To7 = object : Migration(6, 7) { override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quran_reading_state` (" +
                "`id` TEXT NOT NULL, `startSurah` INTEGER NOT NULL, `startAyah` INTEGER NOT NULL, " +
                "`dailyAyahTarget` INTEGER NOT NULL, `currentSurah` INTEGER NOT NULL, `currentAyah` INTEGER NOT NULL, " +
                "`totalAyahsRead` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quran_reading_log` (" +
                "`id` TEXT NOT NULL, `date` TEXT NOT NULL, `surahNumber` INTEGER NOT NULL, " +
                "`startAyah` INTEGER NOT NULL, `endAyah` INTEGER NOT NULL, `ayahCount` INTEGER NOT NULL, " +
                "`completedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_quran_reading_log_date` ON `quran_reading_log` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_quran_reading_log_surahNumber` ON `quran_reading_log` (`surahNumber`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `salah_record` (" +
                "`date` TEXT NOT NULL, `prayer` TEXT NOT NULL, `completed` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`date`, `prayer`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_salah_record_date` ON `salah_record` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tafsir_position` (" +
                "`id` TEXT NOT NULL, `lastSurah` INTEGER NOT NULL, `lastAyah` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tafsir_entry` (" +
                "`id` TEXT NOT NULL, `date` TEXT NOT NULL, `surahNumber` INTEGER NOT NULL, " +
                "`startAyah` INTEGER NOT NULL, `endAyah` INTEGER NOT NULL, `notes` TEXT, " +
                "`completedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tafsir_entry_date` ON `tafsir_entry` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tafsir_entry_surahNumber` ON `tafsir_entry` (`surahNumber`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `study_subject` (" +
                "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`archivedAt` INTEGER, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_subject_archivedAt` ON `study_subject` (`archivedAt`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `study_timer_state` (" +
                "`id` TEXT NOT NULL, `subjectId` TEXT, `subjectName` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                "`startedAtMillis` INTEGER, `accumulatedMillis` INTEGER NOT NULL, `lastResumedAtMillis` INTEGER, " +
                "`deepFocusLinked` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `study_session` (" +
                "`id` TEXT NOT NULL, `date` TEXT NOT NULL, `subjectId` TEXT, `subjectName` TEXT NOT NULL, " +
                "`durationMinutes` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, " +
                "`deepFocusLinked` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_session_date` ON `study_session` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_session_subjectId` ON `study_session` (`subjectId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine_item` (" +
                "`id` TEXT NOT NULL, `dayOfWeek` INTEGER NOT NULL, `category` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, `sets` INTEGER, `reps` INTEGER, `weightKg` REAL, " +
                "`sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `archivedAt` INTEGER, PRIMARY KEY(`id`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_item_dayOfWeek` ON `routine_item` (`dayOfWeek`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_item_archivedAt` ON `routine_item` (`archivedAt`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine_completion` (" +
                "`date` TEXT NOT NULL, `itemId` TEXT NOT NULL, `completedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`date`, `itemId`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_routine_completion_date` ON `routine_completion` (`date`)")
    } }
    @Provides @Singleton fun provideDatabase(@ApplicationContext context: Context): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "personal-life-tracker.db").addMigrations(migration1To2, migration2To3, migration3To4, migration4To5, migration5To6, migration6To7).build()
    @Provides fun provideTaskDao(database: AppDatabase): TaskDao = database.taskDao()
    @Provides fun provideTaskCategoryDao(database: AppDatabase): TaskCategoryDao = database.taskCategoryDao()
    @Provides fun provideHabitDao(database: AppDatabase): com.adnan.personallifetracker.feature.habits.data.local.HabitDao = database.habitDao()
    @Provides fun provideGoalDao(database: AppDatabase): GoalDao = database.goalDao()
    @Provides fun provideReminderDao(database: AppDatabase): ReminderDao = database.reminderDao()
    @Provides fun providePomodoroDao(database: AppDatabase): PomodoroDao = database.pomodoroDao()
    @Provides fun provideQuranDao(database: AppDatabase): QuranDao = database.quranDao()
    @Provides fun provideSalahDao(database: AppDatabase): SalahDao = database.salahDao()
    @Provides fun provideTafsirDao(database: AppDatabase): TafsirDao = database.tafsirDao()
    @Provides fun provideStudyDao(database: AppDatabase): StudyDao = database.studyDao()
    @Provides fun provideRoutineDao(database: AppDatabase): RoutineDao = database.routineDao()
}

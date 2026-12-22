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
import com.adnan.personallifetracker.feature.quran.data.local.QuranReadingLogEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranReadingStateEntity
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderDao
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderEntity
import com.adnan.personallifetracker.feature.routines.data.local.RoutineCompletionEntity
import com.adnan.personallifetracker.feature.routines.data.local.RoutineDao
import com.adnan.personallifetracker.feature.routines.data.local.RoutineItemEntity
import com.adnan.personallifetracker.feature.salah.data.local.SalahDao
import com.adnan.personallifetracker.feature.salah.data.local.SalahRecordEntity
import com.adnan.personallifetracker.feature.study.data.local.StudyDao
import com.adnan.personallifetracker.feature.study.data.local.StudySessionEntity
import com.adnan.personallifetracker.feature.study.data.local.StudySubjectEntity
import com.adnan.personallifetracker.feature.study.data.local.StudyTimerStateEntity
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirDao
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirEntryEntity
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirPositionEntity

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
        QuranReadingStateEntity::class,
        QuranReadingLogEntity::class,
        SalahRecordEntity::class,
        TafsirPositionEntity::class,
        TafsirEntryEntity::class,
        StudySubjectEntity::class,
        StudyTimerStateEntity::class,
        StudySessionEntity::class,
        RoutineItemEntity::class,
        RoutineCompletionEntity::class,
    ],
    version = 7,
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
    abstract fun salahDao(): SalahDao
    abstract fun tafsirDao(): TafsirDao
    abstract fun studyDao(): StudyDao
    abstract fun routineDao(): RoutineDao
}

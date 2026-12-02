package com.adnan.personallifetracker.feature.settings.domain

/**
 * Pure domain snapshot of all persistent Room tables in schema v4 (`task_category`, `task`,
 * `habit`, `habit_completion`, `goal`), including soft-archived historical rows.
 *
 * Kept free of Room and Android imports so serialization, validation, and referential-integrity
 * checks are deterministic and unit-testable in pure Kotlin.
 */
data class BackupPayload(
    val formatId: String = FORMAT_ID,
    val backupFormatVersion: Int = CURRENT_FORMAT_VERSION,
    val roomSchemaVersion: Int = CURRENT_ROOM_SCHEMA_VERSION,
    val appVersionName: String,
    val exportedAtEpochMillis: Long,
    val categories: List<BackupCategoryRecord>,
    val tasks: List<BackupTaskRecord>,
    val habits: List<BackupHabitRecord>,
    val habitCompletions: List<BackupHabitCompletionRecord>,
    val goals: List<BackupGoalRecord>,
    /** Batch 8: reminder configuration (optional section; absent in older backup files). */
    val reminders: List<BackupReminderRecord> = emptyList(),
) {
    val summary: BackupRecordCounts
        get() = BackupRecordCounts(
            categoriesCount = categories.size,
            tasksCount = tasks.size,
            habitsCount = habits.size,
            habitCompletionsCount = habitCompletions.size,
            goalsCount = goals.size,
            remindersCount = reminders.size,
        )

    companion object {
        const val FORMAT_ID = "com.adnan.personallifetracker.backup"
        const val CURRENT_FORMAT_VERSION = 1
        const val CURRENT_ROOM_SCHEMA_VERSION = 5
    }
}

data class BackupRecordCounts(
    val categoriesCount: Int = 0,
    val tasksCount: Int = 0,
    val habitsCount: Int = 0,
    val habitCompletionsCount: Int = 0,
    val goalsCount: Int = 0,
    val remindersCount: Int = 0,
) {
    val totalRecords: Int
        get() = categoriesCount + tasksCount + habitsCount + habitCompletionsCount +
            goalsCount + remindersCount
}

data class BackupCategoryRecord(
    val id: String,
    val name: String,
    val activeName: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
)

data class BackupTaskRecord(
    val id: String,
    val title: String,
    val notes: String?,
    val categoryId: String?,
    val date: String,
    val startAt: Long?,
    val deadlineAt: Long?,
    val priority: String,
    val estimatedDurationMinutes: Int?,
    val status: String,
    val completionTiming: String?,
    val completedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

data class BackupHabitRecord(
    val id: String,
    val name: String,
    val notes: String?,
    val frequency: String,
    val targetPerWeek: Int,
    val expectedTime: String?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
)

data class BackupHabitCompletionRecord(
    val habitId: String,
    val date: String,
    val completedAt: Long,
)

data class BackupGoalRecord(
    val id: String,
    val title: String,
    val notes: String?,
    val progress: Int,
    val status: String,
    val targetDate: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val archivedAt: Long?,
)

/**
 * Reminder row as stored in a backup.
 *
 * Added in Batch 8 as an *optional* section so backup format version 1 files written before
 * reminders existed remain readable; a missing section simply means "no reminders".
 */
data class BackupReminderRecord(
    val id: String,
    val targetType: String,
    val targetId: String,
    val enabled: Boolean,
    val scheduledDate: String,
    val scheduledTime: String,
    val repeatRule: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastFiredAt: Long?,
)

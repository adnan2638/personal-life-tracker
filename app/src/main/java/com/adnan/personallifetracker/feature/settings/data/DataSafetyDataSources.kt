package com.adnan.personallifetracker.feature.settings.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.adnan.personallifetracker.core.database.AppDatabase
import com.adnan.personallifetracker.feature.goals.data.local.GoalEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitCompletionEntity
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitEntity
import com.adnan.personallifetracker.feature.settings.domain.BackupCategoryRecord
import com.adnan.personallifetracker.feature.settings.domain.BackupDocumentGateway
import com.adnan.personallifetracker.feature.settings.domain.BackupGoalRecord
import com.adnan.personallifetracker.feature.settings.domain.BackupHabitCompletionRecord
import com.adnan.personallifetracker.feature.settings.domain.BackupHabitRecord
import com.adnan.personallifetracker.feature.settings.domain.BackupPayload
import com.adnan.personallifetracker.feature.settings.domain.BackupRecordCounts
import com.adnan.personallifetracker.feature.settings.domain.BackupTaskRecord
import com.adnan.personallifetracker.feature.settings.domain.DataSafetyRepository
import com.adnan.personallifetracker.feature.tasks.data.local.TaskCategoryEntity
import com.adnan.personallifetracker.feature.tasks.data.local.TaskEntity
import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Room-backed implementation of [DataSafetyRepository].
 *
 * Both export and restore run inside `database.withTransaction` so:
 *  - Export reads a consistent point-in-time snapshot across all 6 tables (Batch 8 added the
 *    `reminder` table).
 *  - Restore deletes child tables before parent tables and inserts parent tables before
 *    child tables (`task_category -> task`, `habit -> habit_completion`, `goal`, `reminder`),
 *    preserving foreign-key constraints and rolling back atomically on any failure.
 */
@Singleton
class RoomDataSafetyRepository @Inject constructor(
    private val database: AppDatabase,
) : DataSafetyRepository {

    override suspend fun getLocalRecordCounts(): BackupRecordCounts =
        database.withTransaction {
            BackupRecordCounts(
                categoriesCount = database.taskCategoryDao().countAll(),
                tasksCount = database.taskDao().countAll(),
                habitsCount = database.habitDao().countAllHabits(),
                habitCompletionsCount = database.habitDao().countAllCompletions(),
                goalsCount = database.goalDao().countAll(),
                remindersCount = database.reminderDao().countAll(),
            )
        }

    override suspend fun exportSnapshot(
        appVersionName: String,
        exportedAtEpochMillis: Long,
    ): BackupPayload = database.withTransaction {
        val categories = database.taskCategoryDao().getAllForBackup().map { it.toBackupRecord() }
        val tasks = database.taskDao().getAllForBackup().map { it.toBackupRecord() }
        val habits = database.habitDao().getAllHabitsForBackup().map { it.toBackupRecord() }
        val completions = database.habitDao().getAllCompletionsForBackup().map { it.toBackupRecord() }
        val goals = database.goalDao().getAllForBackup().map { it.toBackupRecord() }
        val reminders = database.reminderDao().getAllForBackup().map { it.toBackupRecord() }

        BackupPayload(
            appVersionName = appVersionName,
            exportedAtEpochMillis = exportedAtEpochMillis,
            categories = categories,
            tasks = tasks,
            habits = habits,
            habitCompletions = completions,
            goals = goals,
            reminders = reminders,
        )
    }

    override suspend fun restoreSnapshotAtomically(validatedPayload: BackupPayload) {
        val categoryEntities = validatedPayload.categories.map { it.toEntity() }
        val taskEntities = validatedPayload.tasks.map { it.toEntity() }
        val habitEntities = validatedPayload.habits.map { it.toEntity() }
        val completionEntities = validatedPayload.habitCompletions.map { it.toEntity() }
        val goalEntities = validatedPayload.goals.map { it.toEntity() }
        val reminderEntities = validatedPayload.reminders.map { it.toEntity() }

        database.withTransaction {
            // Delete child rows first so foreign-key relationships are never violated.
            database.taskDao().deleteAll()
            database.taskCategoryDao().deleteAll()
            database.habitDao().deleteAllCompletions()
            database.habitDao().deleteAllHabits()
            database.goalDao().deleteAll()
            database.reminderDao().deleteAll()

            // Insert parent rows before child rows.
            if (categoryEntities.isNotEmpty()) {
                database.taskCategoryDao().insertAll(categoryEntities)
            }
            if (taskEntities.isNotEmpty()) {
                database.taskDao().insertAll(taskEntities)
            }
            if (habitEntities.isNotEmpty()) {
                database.habitDao().insertAllHabits(habitEntities)
            }
            if (completionEntities.isNotEmpty()) {
                database.habitDao().insertAllCompletions(completionEntities)
            }
            if (goalEntities.isNotEmpty()) {
                database.goalDao().insertAll(goalEntities)
            }
            if (reminderEntities.isNotEmpty()) {
                database.reminderDao().upsertAll(reminderEntities)
            }
        }
    }
}

/**
 * Storage Access Framework (`ContentResolver`) implementation of [BackupDocumentGateway].
 * Uses system document pickers only — requires zero storage permissions and never logs content.
 */
@Singleton
class ContentResolverBackupDocumentGateway @Inject constructor(
    @ApplicationContext private val context: Context,
) : BackupDocumentGateway {

    override suspend fun writeUtf8Text(documentUri: String, content: String) =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(documentUri)
            // Use "wt" (write + truncate) with fallback to "w" for providers that reject "wt".
            val outputStream = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")
            }.getOrElse {
                context.contentResolver.openOutputStream(uri)
            } ?: throw IOException("Unable to open output stream.")

            outputStream.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
        }

    override suspend fun readUtf8TextBounded(documentUri: String, maxBytes: Int): String =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(documentUri)
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to open input stream.")

            inputStream.use { stream ->
                val buffer = ByteArray(8192)
                val out = ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException("Backup file exceeds size limit.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }
}

// ── Entity <-> Backup Record Mappers ────────────────────────────────────────

private fun TaskCategoryEntity.toBackupRecord() = BackupCategoryRecord(
    id = id,
    name = name,
    activeName = activeName,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

private fun BackupCategoryRecord.toEntity() = TaskCategoryEntity(
    id = id,
    name = name,
    activeName = if (archivedAt == null) (activeName ?: name.trim().lowercase()) else null,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

private fun TaskEntity.toBackupRecord() = BackupTaskRecord(
    id = id,
    title = title,
    notes = notes,
    categoryId = categoryId,
    date = date,
    startAt = startAt,
    deadlineAt = deadlineAt,
    priority = priority.name,
    estimatedDurationMinutes = estimatedDurationMinutes,
    status = status.name,
    completionTiming = completionTiming?.name,
    completedAt = completedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

private fun BackupTaskRecord.toEntity() = TaskEntity(
    id = id,
    title = title,
    notes = notes,
    categoryId = categoryId,
    date = date,
    startAt = startAt,
    deadlineAt = deadlineAt,
    priority = TaskPriority.valueOf(priority),
    estimatedDurationMinutes = estimatedDurationMinutes,
    status = TaskStatus.valueOf(status),
    completionTiming = completionTiming?.let(CompletionTiming::valueOf),
    completedAt = completedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

private fun HabitEntity.toBackupRecord() = BackupHabitRecord(
    id = id,
    name = name,
    notes = notes,
    frequency = frequency,
    targetPerWeek = targetPerWeek,
    expectedTime = expectedTime,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

private fun BackupHabitRecord.toEntity() = HabitEntity(
    id = id,
    name = name,
    notes = notes,
    frequency = frequency,
    targetPerWeek = targetPerWeek,
    expectedTime = expectedTime,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

private fun HabitCompletionEntity.toBackupRecord() = BackupHabitCompletionRecord(
    habitId = habitId,
    date = date,
    completedAt = completedAt,
)

private fun BackupHabitCompletionRecord.toEntity() = HabitCompletionEntity(
    habitId = habitId,
    date = date,
    completedAt = completedAt,
)

private fun GoalEntity.toBackupRecord() = BackupGoalRecord(
    id = id,
    title = title,
    notes = notes,
    progress = progress,
    status = status,
    targetDate = targetDate,
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt,
    archivedAt = archivedAt,
)

private fun BackupGoalRecord.toEntity() = GoalEntity(
    id = id,
    title = title,
    notes = notes,
    progress = progress,
    status = status,
    targetDate = targetDate,
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt,
    archivedAt = archivedAt,
)

private fun ReminderEntity.toBackupRecord() = com.adnan.personallifetracker.feature.settings.domain.BackupReminderRecord(
    id = id,
    targetType = targetType,
    targetId = targetId,
    enabled = enabled,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    repeatRule = repeatRule,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastFiredAt = lastFiredAt,
)

/**
 * Restored reminders are re-armed by the reconciliation authority immediately after the restore
 * transaction commits, so `targetArchived`/`targetCompleted` caches are recomputed rather than
 * trusted from the file.
 */
private fun com.adnan.personallifetracker.feature.settings.domain.BackupReminderRecord.toEntity() = ReminderEntity(
    id = id,
    targetType = targetType,
    targetId = targetId,
    enabled = enabled,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    repeatRule = repeatRule,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastFiredAt = lastFiredAt,
    targetArchived = false,
    targetCompleted = false,
)

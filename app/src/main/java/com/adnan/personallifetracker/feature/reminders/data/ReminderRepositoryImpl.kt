package com.adnan.personallifetracker.feature.reminders.data

import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.feature.habits.data.local.HabitDao
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderDao
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetSnapshot
import com.adnan.personallifetracker.feature.tasks.data.local.TaskDao
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * Room-backed reminder storage.
 *
 * Note the deliberate absence of any Android scheduling calls: this repository only persists
 * reminder state. Alarms are reconciled from this table by the scheduling layer, which keeps a
 * single authority for alarm state and makes reconciliation idempotent.
 */
class RoomReminderRepository(private val reminderDao: ReminderDao) : ReminderRepository {

    override fun observeAll(): Flow<List<Reminder>> =
        reminderDao.observeAll().map { rows -> rows.mapNotNull { row -> row.toDomain() } }

    override fun observeForTarget(targetType: ReminderTargetType, targetId: String): Flow<Reminder?> =
        reminderDao.observeAll().map { rows ->
            rows.firstOrNull { it.targetType == targetType.name && it.targetId == targetId }?.toDomain()
        }

    override suspend fun findForTarget(targetType: ReminderTargetType, targetId: String): Reminder? =
        reminderDao.findByTarget(targetType.name, targetId)?.toDomain()

    override suspend fun findById(id: String): Reminder? = reminderDao.findById(id)?.toDomain()

    override suspend fun getAllEnabled(): List<Reminder> =
        reminderDao.getAllEnabled().mapNotNull { it.toDomain() }

    override suspend fun getAll(): List<Reminder> =
        reminderDao.getAllForBackup().mapNotNull { it.toDomain() }

    override suspend fun upsert(reminder: Reminder) {
        val existing = reminderDao.findById(reminder.id)
        reminderDao.upsert(
            reminder.toEntity(
                targetArchived = existing?.targetArchived ?: false,
                targetCompleted = existing?.targetCompleted ?: false,
            ),
        )
    }

    override suspend fun upsertAll(reminders: List<Reminder>) {
        val existingById = reminderDao.getAllForBackup().associateBy { it.id }
        reminderDao.upsertAll(
            reminders.map { reminder ->
                val existing = existingById[reminder.id]
                reminder.toEntity(
                    targetArchived = existing?.targetArchived ?: false,
                    targetCompleted = existing?.targetCompleted ?: false,
                )
            },
        )
    }

    override suspend fun deleteForTarget(targetType: ReminderTargetType, targetId: String) =
        reminderDao.deleteByTarget(targetType.name, targetId)

    override suspend fun deleteById(id: String) = reminderDao.deleteById(id)

    override suspend fun countAll(): Int = reminderDao.countAll()

    override suspend fun deleteAll() = reminderDao.deleteAll()
}

/**
 * Reads minimal target state (title, archived, completed) for the owning Task/Habit.
 *
 * This is a read-only projection used for notification text and eligibility. It never writes to
 * the task or habit tables, so the separate Task and Habit domain models are untouched.
 */
class RoomReminderTargetRepository(
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
) : ReminderTargetRepository {

    override suspend fun loadTaskTarget(targetId: String): ReminderTargetSnapshot? {
        val task = taskDao.findById(targetId) ?: return null
        return ReminderTargetSnapshot(
            targetType = ReminderTargetType.TASK,
            targetId = task.id,
            title = task.title,
            detail = task.notes?.trim()?.ifBlank { null },
            archived = task.deletedAt != null,
            completed = task.status == TaskStatus.COMPLETED,
        )
    }

    override suspend fun loadHabitTarget(targetId: String): ReminderTargetSnapshot? {
        val habit = habitDao.findById(targetId) ?: return null
        return ReminderTargetSnapshot(
            targetType = ReminderTargetType.HABIT,
            targetId = habit.id,
            title = habit.name,
            detail = habit.expectedTime?.let { time ->
                runCatching {
                    java.time.LocalTime.parse(time)
                        .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
                }.getOrNull()?.let { "Scheduled for $it." }
            },
            archived = habit.archivedAt != null,
            completed = false,
        )
    }

    override fun observeTargetChanges(): Flow<Unit> =
        merge(
            taskDao.observeActive().map { Unit },
            habitDao.observeActive().map { Unit },
        )
}

/**
 * Applies a legacy habit `reminderEnabled` / `expectedTime` edit to the reminder table.
 *
 * This is the only bridge between the pre-Batch-8 habit fields and the reminder system, and it
 * exists purely for backward compatibility: the habit form keeps its original toggle, and that
 * toggle is translated into a real DAILY reminder instead of remaining inert.
 */
class LegacyHabitReminderBridge(
    private val reminderRepository: ReminderRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun syncHabitReminder(
        habitId: String,
        reminderEnabled: Boolean,
        expectedTime: String?,
        habitCreatedAt: Long,
    ) {
        val parsedTime = expectedTime?.trim()?.ifBlank { null }?.let {
            runCatching { java.time.LocalTime.parse(it) }.getOrNull()
        }
        val existing = reminderRepository.findForTarget(ReminderTargetType.HABIT, habitId)

        // Compatibility adoption only: if a real reminder row already exists, the reminder editor
        // owns that schedule and the legacy habit flag must never overwrite it.
        if (existing != null) return

        if (reminderEnabled && parsedTime != null) {
            val reminder = Reminder(
                id = Reminder.idFor(ReminderTargetType.HABIT, habitId),
                targetType = ReminderTargetType.HABIT,
                targetId = habitId,
                enabled = true,
                scheduledDate = java.time.LocalDate.now(),
                scheduledTime = parsedTime,
                repeat = ReminderRepeat.DAILY,
                createdAt = habitCreatedAt,
                updatedAt = now(),
                lastFiredAt = null,
            )
            reminderRepository.upsert(reminder)
        }
    }
}

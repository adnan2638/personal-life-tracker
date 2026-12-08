package com.adnan.personallifetracker.feature.reminders.domain

import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderRules
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import java.time.LocalDate
import java.time.LocalTime

/**
 * Creates or updates the reminder for one Task or Habit.
 *
 * Validation rules:
 *  - one reminder per target (the id is derived from target type + id, and the table is unique),
 *  - the target must exist (a reminder can never be orphaned),
 *  - ONCE reminders must be in the future; DAILY reminders only need a valid local time,
 *  - the stored local date acts as the "not before" date for DAILY reminders.
 */
class SetReminderUseCase(
    private val reminderRepository: ReminderRepository,
    private val targetRepository: ReminderTargetRepository,
    private val now: () -> Long = System::currentTimeMillis,
    private val zoneId: () -> java.time.ZoneId = { java.time.ZoneId.systemDefault() },
) {
    suspend operator fun invoke(command: SetReminderCommand): Reminder {
        val target = loadTarget(command.targetType, command.targetId)
        require(target != null) { "Cannot attach a reminder to a missing ${command.targetType.name.lowercase()}." }
        require(!target.archived) { "Archived items cannot be given a reminder." }

        if (command.repeat == ReminderRepeat.ONCE) {
            val timestamp = now()
            val triggerAt = java.time.ZonedDateTime
                .of(command.scheduledDate, command.scheduledTime, zoneId())
                .toInstant()
                .toEpochMilli()
            require(triggerAt > timestamp) { "A one-time reminder must be in the future." }
        }

        val id = Reminder.idFor(command.targetType, command.targetId)
        val existing = reminderRepository.findById(id)
        val timestamp = now()
        val reminder = Reminder(
            id = id,
            targetType = command.targetType,
            targetId = command.targetId,
            enabled = command.enabled,
            scheduledDate = command.scheduledDate,
            scheduledTime = command.scheduledTime,
            repeat = command.repeat,
            createdAt = existing?.createdAt ?: timestamp,
            updatedAt = timestamp,
            lastFiredAt = existing?.lastFiredAt,
        )
        reminderRepository.upsert(reminder)
        return reminder
    }

    private suspend fun loadTarget(type: ReminderTargetType, id: String): ReminderTargetSnapshot? =
        when (type) {
            ReminderTargetType.TASK -> targetRepository.loadTaskTarget(id)
            ReminderTargetType.HABIT -> targetRepository.loadHabitTarget(id)
        }
}

/** Enables or disables an existing reminder without losing its configured date/time. */
class SetReminderEnabledUseCase(
    private val reminderRepository: ReminderRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(targetType: ReminderTargetType, targetId: String, enabled: Boolean): Reminder? {
        val existing = reminderRepository.findForTarget(targetType, targetId) ?: return null
        val updated = existing.copy(enabled = enabled, updatedAt = now())
        reminderRepository.upsert(updated)
        return updated
    }
}

/** Removes a reminder entirely; the platform alarm is cancelled by the next reconciliation. */
class DeleteReminderUseCase(
    private val reminderRepository: ReminderRepository,
) {
    suspend operator fun invoke(targetType: ReminderTargetType, targetId: String) {
        reminderRepository.deleteForTarget(targetType, targetId)
    }
}

/**
 * Removes timestamps/state that a stale target leaves behind (for example a deleted task).
 * Called by reconciliation so an orphaned reminder row cannot exist indefinitely.
 */
class PruneOrphanedRemindersUseCase(
    private val reminderRepository: ReminderRepository,
    private val targetRepository: ReminderTargetRepository,
) {
    suspend operator fun invoke(): Int {
        var pruned = 0
        reminderRepository.getAll().forEach { reminder ->
            val target = when (reminder.targetType) {
                ReminderTargetType.TASK -> targetRepository.loadTaskTarget(reminder.targetId)
                ReminderTargetType.HABIT -> targetRepository.loadHabitTarget(reminder.targetId)
            }
            if (target == null) {
                reminderRepository.deleteById(reminder.id)
                pruned++
            }
        }
        return pruned
    }
}

/**
 * Describes a reminder for one target, combining stored configuration with platform permission
 * state so the UI can always answer "will this actually notify me?".
 */
class ObserveReminderStatusUseCase(
    private val reminderRepository: ReminderRepository,
    private val targetRepository: ReminderTargetRepository,
    private val alarmScheduler: ReminderAlarmScheduler,
    private val notifier: ReminderNotifier,
    private val zoneId: () -> java.time.ZoneId = { java.time.ZoneId.systemDefault() },
) {
    suspend operator fun invoke(
        targetType: ReminderTargetType,
        targetId: String,
        targetArchived: Boolean,
        targetCompleted: Boolean,
    ): com.adnan.personallifetracker.core.domain.reminder.ReminderStatus {
        val reminder = reminderRepository.findForTarget(targetType, targetId)
        val nowMillis = System.currentTimeMillis()
        val zone = zoneId()
        val eligible = ReminderRules.isTargetEligible(targetType, targetArchived, targetCompleted)
        val nextAt = reminder?.let { ReminderRules.nextTriggerAt(it, nowMillis, zone) }
        return com.adnan.personallifetracker.core.domain.reminder.ReminderStatus(
            targetType = targetType,
            targetId = targetId,
            hasReminder = reminder != null,
            enabled = reminder?.enabled == true,
            repeat = reminder?.repeat,
            scheduledLabel = reminder?.formattedSchedule(),
            nextTriggerAtMillis = nextAt,
            lastFiredAt = reminder?.lastFiredAt,
            targetEligible = eligible,
            notificationsAllowed = notifier.areNotificationsAllowed(),
            exactAlarmsAllowed = alarmScheduler.canScheduleExactAlarms(),
        )
    }
}

/**
 * Applies the outcome of a delivered alarm to stored state.
 *
 * Delivery must never be mistaken for user activity: this only advances/retires the reminder and
 * never writes a task completion or habit completion record.
 */
class RecordReminderDeliveryUseCase(
    private val reminderRepository: ReminderRepository,
    private val zoneId: () -> java.time.ZoneId = { java.time.ZoneId.systemDefault() },
) {
    suspend operator fun invoke(reminderId: String, firedAtMillis: Long): Reminder? {
        val reminder = reminderRepository.findById(reminderId) ?: return null
        val advanced = ReminderRules.advanceAfterFiring(reminder, firedAtMillis, zoneId())
        reminderRepository.upsert(advanced)
        return advanced
    }
}

/**
 * Reconciles every reminder with the platform alarm registry.
 *
 * This is the single scheduling authority: it derives the desired alarm set from database state
 * and applies it, so repeated calls are safe (idempotent) and no second scheduling path exists.
 */
class ReconcileRemindersUseCase(
    private val reminderRepository: ReminderRepository,
    private val targetRepository: ReminderTargetRepository,
    private val alarmScheduler: ReminderAlarmScheduler,
    private val notifier: ReminderNotifier,
    private val zoneId: () -> java.time.ZoneId = { java.time.ZoneId.systemDefault() },
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(): ReminderSyncReport {
        val nowMillis = now()
        val zone = zoneId()
        var scheduled = 0
        var cancelled = 0
        var skipped = 0

        val reminders = reminderRepository.getAll()
        reminders.forEach { reminder ->
            val target = when (reminder.targetType) {
                ReminderTargetType.TASK -> targetRepository.loadTaskTarget(reminder.targetId)
                ReminderTargetType.HABIT -> targetRepository.loadHabitTarget(reminder.targetId)
            }

            if (target == null) {
                // Target was deleted: cancel the alarm and drop the row.
                alarmScheduler.cancel(reminder.id)
                reminderRepository.deleteById(reminder.id)
                cancelled++
                return@forEach
            }

            val eligible = ReminderRules.isTargetEligible(
                reminder.targetType,
                targetArchived = target.archived,
                targetCompleted = target.completed,
            )
            val nextAt = if (eligible) {
                ReminderRules.nextTriggerAt(reminder, nowMillis, zone)
            } else {
                null
            }

            if (nextAt == null) {
                alarmScheduler.cancel(reminder.id)
                if (reminder.enabled) cancelled++ else skipped++
            } else {
                alarmScheduler.schedule(reminder, nextAt)
                scheduled++
            }
            // Deliberately no reminder-row write here. Reconciliation derives alarms from the
            // stored state; writing the same row back would re-trigger the reminder-table
            // observer and create an endless schedule/write loop (which also kept cancelling a
            // due alarm the instant its trigger time arrived).
        }

        return ReminderSyncReport(
            scheduledCount = scheduled,
            cancelledCount = cancelled,
            skippedCount = skipped,
            exactAlarmsAllowed = alarmScheduler.canScheduleExactAlarms(),
            notificationsAllowed = notifier.areNotificationsAllowed(),
            ranAt = nowMillis,
        )
    }
}

/** Parses user text into the local values the reminder editor needs. */
object ReminderInputParser {
    fun parseDate(text: String): LocalDate? =
        runCatching { LocalDate.parse(text.trim()) }.getOrNull()

    fun parseTime(text: String): LocalTime? =
        runCatching { LocalTime.parse(text.trim()) }.getOrNull()
}

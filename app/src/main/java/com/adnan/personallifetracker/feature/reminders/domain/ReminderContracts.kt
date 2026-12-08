package com.adnan.personallifetracker.feature.reminders.domain

import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import kotlinx.coroutines.flow.Flow

/** Persistence boundary for reminder configuration (Room is the source of truth). */
interface ReminderRepository {
    fun observeAll(): Flow<List<Reminder>>
    fun observeForTarget(targetType: ReminderTargetType, targetId: String): Flow<Reminder?>
    suspend fun findForTarget(targetType: ReminderTargetType, targetId: String): Reminder?
    suspend fun findById(id: String): Reminder?
    suspend fun getAllEnabled(): List<Reminder>
    suspend fun getAll(): List<Reminder>
    suspend fun upsert(reminder: Reminder)
    suspend fun upsertAll(reminders: List<Reminder>)
    suspend fun deleteForTarget(targetType: ReminderTargetType, targetId: String)
    suspend fun deleteById(id: String)
    suspend fun countAll(): Int
    suspend fun deleteAll()
}

/**
 * Read-only projection of a Task or Habit for reminder purposes.
 *
 * Keeping this a projection (rather than exposing entities) means the reminders feature reads
 * target state without owning or modifying Task/Habit business rules.
 */
data class ReminderTargetSnapshot(
    val targetType: ReminderTargetType,
    val targetId: String,
    val title: String,
    val detail: String?,
    val archived: Boolean,
    val completed: Boolean,
)

interface ReminderTargetRepository {
    suspend fun loadTaskTarget(targetId: String): ReminderTargetSnapshot?
    suspend fun loadHabitTarget(targetId: String): ReminderTargetSnapshot?

    /**
     * Emits whenever the set or contents of reminder-eligible targets may have changed.
     *
     * The scheduling layer uses this to cancel alarms as soon as a task is completed/deleted or
     * a habit is archived, instead of waiting for the next app start or periodic health check.
     * Implementations must be side-effect free; reconciliation remains the only scheduling
     * authority.
     */
    fun observeTargetChanges(): Flow<Unit>
}

/**
 * Platform scheduling boundary (AlarmManager on Android; a recording fake in unit tests).
 *
 * Implementations must be idempotent per reminder id: scheduling twice replaces the previous
 * alarm, and cancelling an unknown id is a no-op.
 */
interface ReminderAlarmScheduler {
    /** Schedules one alarm for [reminder] at [triggerAtMillis] (replacing any existing alarm). */
    fun schedule(reminder: Reminder, triggerAtMillis: Long)

    /** Cancels any alarm associated with [reminderId]. */
    fun cancel(reminderId: String)

    /** True when OS-level exact alarms are permitted for this app. */
    fun canScheduleExactAlarms(): Boolean
}

/** Notification delivery boundary (NotificationManagerCompat on Android). */
interface ReminderNotifier {
    /** True when the user has allowed notifications for the app. */
    fun areNotificationsAllowed(): Boolean

    /** Shows a reminder notification. Never mutates task/habit activity state. */
    fun show(reminder: Reminder, content: com.adnan.personallifetracker.core.domain.reminder.ReminderNotificationContent)
}

/** Result of one reconciliation pass, used by diagnostics and the status screen. */
data class ReminderSyncReport(
    val scheduledCount: Int = 0,
    val cancelledCount: Int = 0,
    val skippedCount: Int = 0,
    val exactAlarmsAllowed: Boolean = true,
    val notificationsAllowed: Boolean = true,
    val ranAt: Long = 0L,
) {
    val summary: String
        get() = buildString {
            append("$scheduledCount scheduled")
            if (cancelledCount > 0) append(", $cancelledCount cancelled")
            if (skippedCount > 0) append(", $skippedCount inactive")
        }
}

/** Command accepted by the reminder editor for both targets. */
data class SetReminderCommand(
    val targetType: ReminderTargetType,
    val targetId: String,
    val scheduledDate: java.time.LocalDate,
    val scheduledTime: java.time.LocalTime,
    val repeat: ReminderRepeat,
    val enabled: Boolean = true,
)

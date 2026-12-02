package com.adnan.personallifetracker.core.domain.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The two independent domain models that can own a reminder.
 *
 * Tasks and Habits keep their own separate models and rules; a reminder only *references*
 * a target by type + id and never merges Task and Habit state.
 */
enum class ReminderTargetType { TASK, HABIT }

/**
 * Repetition model for a reminder.
 *
 * [ONCE] fires exactly once at the stored local date/time and is then disabled.
 * [DAILY] fires at the stored local time every day, recomputed in the device's current zone.
 */
enum class ReminderRepeat { ONCE, DAILY }

/**
 * A user-controlled reminder attached to one Task or one Habit.
 *
 * Deliberately free of Room/Android types so occurrence computation and delivery rules are
 * deterministically unit-testable in pure Kotlin.
 *
 * Invariants:
 *  - [id] is always [idFor] of ([targetType], [targetId]) so at most one reminder exists per target.
 *  - [scheduledDate] + [scheduledTime] are *local* wall-clock values; the absolute instant is
 *    derived in the device's current zone at schedule time (so DST/zone changes cannot leave a
 *    DAILY reminder permanently adrift).
 *  - A reminder is data, never proof that the activity happened.
 */
data class Reminder(
    val id: String,
    val targetType: ReminderTargetType,
    val targetId: String,
    val enabled: Boolean,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val repeat: ReminderRepeat,
    val createdAt: Long,
    val updatedAt: Long,
    val lastFiredAt: Long? = null,
) {
    /** Absolute trigger instant for the stored date/time in [zoneId]. */
    fun triggerAt(zoneId: ZoneId): Long =
        ZonedDateTime.of(scheduledDate, scheduledTime, zoneId).toInstant().toEpochMilli()

    /** Human-readable local date/time, e.g. `Mon, 1 Dec 2026 · 9:30 AM`. */
    fun formattedSchedule(): String {
        val date = scheduledDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))
        val time = scheduledTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
        return "$date · $time"
    }

    /** 24-hour `HH:mm` representation persisted in the database. */
    fun timeOfDayText(): String = scheduledTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))

    /** ISO-8601 local date persisted in the database. */
    fun dateText(): String = scheduledDate.toString()

    companion object {
        /** Deterministic reminder id for a target; guarantees one reminder per Task/Habit. */
        fun idFor(targetType: ReminderTargetType, targetId: String): String = when (targetType) {
            ReminderTargetType.TASK -> "task:$targetId"
            ReminderTargetType.HABIT -> "habit:$targetId"
        }
    }
}

/**
 * Pure occurrence and delivery rules for [Reminder].
 *
 * Reliability contract implemented here:
 *  - Every scheduling decision is derived from stored reminder state (never from wall-clock
 *    side effects), so reconciliation is idempotent.
 *  - A repeating reminder always resolves to the *next future* occurrence in the current zone.
 *  - A fired alarm that is stale by more than [STALE_TOLERANCE_MILLIS] (for example after a
 *    device reboot at 3 AM) is dropped instead of delivering a misleading notification.
 */
object ReminderRules {

    /** Upper bound when searching for the next DAILY occurrence (defensive, avoids unbounded loops). */
    const val MAX_SEARCH_DAYS: Int = 400

    /** Alarm deliveries older than this are treated as stale and are not shown. */
    const val STALE_TOLERANCE_MILLIS: Long = 24L * 60L * 60L * 1000L

    /** Absolute instant of the next occurrence that should be scheduled, or null if none. */
    fun nextTriggerAt(reminder: Reminder, nowMillis: Long, zoneId: ZoneId): Long? {
        if (!reminder.enabled) return null
        return when (reminder.repeat) {
            ReminderRepeat.ONCE -> reminder.triggerAt(zoneId).takeIf { it > nowMillis }
            ReminderRepeat.DAILY -> nextDailyTriggerAt(reminder, nowMillis, zoneId)
        }
    }

    private fun nextDailyTriggerAt(reminder: Reminder, nowMillis: Long, zoneId: ZoneId): Long? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        var date = if (reminder.scheduledDate.isAfter(today)) reminder.scheduledDate else today
        var iterations = 0
        while (iterations <= MAX_SEARCH_DAYS) {
            val at = ZonedDateTime.of(date, reminder.scheduledTime, zoneId).toInstant().toEpochMilli()
            if (at > nowMillis) return at
            date = date.plusDays(1)
            iterations++
        }
        return null
    }

    /**
     * Whether the target still deserves a notification.
     *
     * Tasks: archived/deleted tasks and completed tasks never notify.
     * Habits: archived habits never notify (a habit can still notify on a day it is completed,
     * because the completion may legitimately happen after the reminder).
     */
    fun isTargetEligible(
        targetType: ReminderTargetType,
        targetArchived: Boolean,
        targetCompleted: Boolean,
    ): Boolean = when (targetType) {
        ReminderTargetType.TASK -> !targetArchived && !targetCompleted
        ReminderTargetType.HABIT -> !targetArchived
    }

    /** The occurrence instant the currently firing alarm is meant to represent. */
    fun intendedOccurrenceAt(reminder: Reminder, firedAtMillis: Long, zoneId: ZoneId): Long? {
        val today = Instant.ofEpochMilli(firedAtMillis).atZone(zoneId).toLocalDate()
        val date = when (reminder.repeat) {
            ReminderRepeat.ONCE -> reminder.scheduledDate
            ReminderRepeat.DAILY ->
                if (reminder.scheduledDate.isAfter(today)) reminder.scheduledDate else today
        }
        return ZonedDateTime.of(date, reminder.scheduledTime, zoneId).toInstant().toEpochMilli()
    }

    /** True when an alarm delivery should actually produce a notification. */
    fun shouldDeliver(
        reminder: Reminder,
        firedAtMillis: Long,
        zoneId: ZoneId,
        staleToleranceMillis: Long = STALE_TOLERANCE_MILLIS,
    ): Boolean {
        if (!reminder.enabled) return false
        val intended = intendedOccurrenceAt(reminder, firedAtMillis, zoneId) ?: return false
        if (firedAtMillis < intended) return false
        return firedAtMillis - intended <= staleToleranceMillis
    }

    /**
     * State of a reminder immediately after it fired.
     *
     * [ReminderRepeat.ONCE] becomes disabled (so the UI never claims a one-off reminder is
     * still armed); [ReminderRepeat.DAILY] advances its stored date past the delivered
     * occurrence so the next reconciliation schedules the following day.
     */
    fun advanceAfterFiring(reminder: Reminder, firedAtMillis: Long, zoneId: ZoneId): Reminder =
        when (reminder.repeat) {
            ReminderRepeat.ONCE -> reminder.copy(
                enabled = false,
                lastFiredAt = firedAtMillis,
                updatedAt = firedAtMillis,
            )
            ReminderRepeat.DAILY -> {
                val intended = intendedOccurrenceAt(reminder, firedAtMillis, zoneId)
                val intendedDate = intended
                    ?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
                    ?: reminder.scheduledDate
                reminder.copy(
                    scheduledDate = intendedDate.plusDays(1),
                    lastFiredAt = firedAtMillis,
                    updatedAt = firedAtMillis,
                )
            }
        }
}

/**
 * Notification text for a reminder, derived only from stored target data.
 */
data class ReminderNotificationContent(
    val title: String,
    val body: String,
    val targetType: ReminderTargetType,
    val targetId: String,
)

object ReminderNotificationText {

    fun forTarget(
        targetType: ReminderTargetType,
        targetId: String,
        targetTitle: String,
        targetDetail: String? = null,
    ): ReminderNotificationContent {
        val safeTitle = targetTitle.trim().ifBlank { "Untitled" }
        val prefix = when (targetType) {
            ReminderTargetType.TASK -> "Scheduled now: "
            ReminderTargetType.HABIT -> "Time to check in: "
        }
        val suffix = when (targetType) {
            ReminderTargetType.TASK -> "Open the app to start or update it."
            ReminderTargetType.HABIT -> "Open the app to mark it complete."
        }
        val detail = targetDetail?.trim()?.ifBlank { null }
        val body = buildString {
            append(prefix)
            append(safeTitle)
            append(". ")
            if (detail != null) {
                append(detail)
                append(' ')
            }
            append(suffix)
        }
        return ReminderNotificationContent(
            title = when (targetType) {
                ReminderTargetType.TASK -> "Task reminder"
                ReminderTargetType.HABIT -> "Habit reminder"
            },
            body = body,
            targetType = targetType,
            targetId = targetId,
        )
    }
}

/**
 * A notification tap target, communicated between the notification dispatcher, the activity
 * intent, and the navigation graph without leaking Android types into the domain.
 */
data class ReminderNotificationTarget(
    val targetType: ReminderTargetType,
    val targetId: String,
) {
    /** In-app route for the owning model; Task and Habit routes stay separate. */
    val route: String
        get() = when (targetType) {
            ReminderTargetType.TASK -> "tasks/$targetId"
            ReminderTargetType.HABIT -> "habits/$targetId"
        }
}

/**
 * User-visible reminder status for a target, computed from stored state.
 */
data class ReminderStatus(
    val targetType: ReminderTargetType,
    val targetId: String,
    val hasReminder: Boolean = false,
    val enabled: Boolean = false,
    val repeat: ReminderRepeat? = null,
    val scheduledLabel: String? = null,
    val nextTriggerAtMillis: Long? = null,
    val lastFiredAt: Long? = null,
    val targetEligible: Boolean = true,
    val notificationsAllowed: Boolean = false,
    val exactAlarmsAllowed: Boolean = false,
) {
    /** True only when a notification will actually be delivered. */
    val isArmed: Boolean
        get() = hasReminder && enabled && targetEligible && nextTriggerAtMillis != null && notificationsAllowed

    val summaryLabel: String
        get() = when {
            !hasReminder -> "No reminder set"
            !enabled -> "Reminder off"
            !targetEligible -> "Reminder paused (item finished or archived)"
            !notificationsAllowed -> "Reminder set — notifications are blocked in system settings"
            nextTriggerAtMillis == null -> "Reminder has no upcoming occurrence"
            scheduledLabel != null -> "Next: $scheduledLabel"
            else -> "Reminder armed"
        }
}

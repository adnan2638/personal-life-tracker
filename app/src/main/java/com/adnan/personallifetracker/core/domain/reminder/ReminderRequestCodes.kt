package com.adnan.personallifetracker.core.domain.reminder

/**
 * Stable PendingIntent request codes for reminders.
 *
 * Kept as pure Kotlin (no Android types) so the "same reminder always maps to the same alarm
 * slot" invariant can be unit-tested without a device. The namespace offset keeps reminder
 * request codes away from unrelated PendingIntents in the app.
 */
object ReminderRequestCodes {
    private const val REQUEST_CODE_BASE = 10_000

    fun forReminder(reminderId: String): Int =
        (REQUEST_CODE_BASE + reminderId.hashCode()) and 0x7FFFFFFF
}
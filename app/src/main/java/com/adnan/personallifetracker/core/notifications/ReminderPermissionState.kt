package com.adnan.personallifetracker.core.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Snapshot of the two OS permissions that determine whether a reminder can actually be delivered.
 *
 * Explained separately because they fail differently: without `POST_NOTIFICATIONS` nothing is
 * shown at all, while without exact-alarm access the notification still arrives but may be late.
 */
data class ReminderPermissionState(
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
) {
    /** True when a scheduled reminder is guaranteed to be shown (possibly late without exact). */
    val canDeliver: Boolean get() = notificationsGranted

    val notificationStatusLabel: String
        get() = if (notificationsGranted) "Allowed" else "Blocked — reminders cannot be shown"

    val exactAlarmStatusLabel: String
        get() = if (exactAlarmsGranted) {
            "Allowed — reminders arrive on time"
        } else {
            "Not allowed — reminders may arrive a few minutes late"
        }

    companion object {
        fun read(context: Context, exactAlarmsGranted: Boolean): ReminderPermissionState =
            ReminderPermissionState(
                notificationsGranted = areNotificationsGranted(context),
                exactAlarmsGranted = exactAlarmsGranted,
            )

        fun areNotificationsGranted(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                return androidx.core.app.NotificationManagerCompat.from(context)
                    .areNotificationsEnabled()
            }
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }

        /** Only API 33+ requires a runtime request for notifications. */
        fun runtimePermissionRequired(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        val NOTIFICATION_PERMISSION: String = Manifest.permission.POST_NOTIFICATIONS
    }
}

package com.adnan.personallifetracker.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.adnan.personallifetracker.MainActivity
import com.adnan.personallifetracker.R
import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderNotificationContent
import com.adnan.personallifetracker.core.domain.reminder.ReminderNotificationTarget
import com.adnan.personallifetracker.core.scheduling.ReminderLog
import com.adnan.personallifetracker.feature.reminders.domain.ReminderNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates and owns the reminder notification channel.
 *
 * Two separate channel ids are used so a habit check-in can be muted independently of a task
 * reminder (users control reminders per category, not all-or-nothing).
 */
@Singleton
class ReminderNotificationChannels @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun ensureCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_TASK_REMINDERS,
                "Task reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Scheduled reminders for your tasks"
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_HABIT_REMINDERS,
                "Habit check-ins",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Scheduled check-ins for your habits"
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_POMODORO,
                "Pomodoro timer",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Completion alerts for Pomodoro focus and break sessions"
                setShowBadge(true)
            },
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    companion object {
        const val CHANNEL_TASK_REMINDERS = "reminders_tasks"
        const val CHANNEL_HABIT_REMINDERS = "reminders_habits"
        const val CHANNEL_POMODORO = "pomodoro_sessions"
    }
}

/**
 * NotificationManagerCompat-backed delivery.
 *
 * Reliability notes:
 *  - `POST_NOTIFICATIONS` is checked before every post, so a blocked state cannot throw and
 *    cannot silently swallow a reminder.
 *  - Each reminder replaces its own notification (stable id), so editing and re-firing do not
 *    stack duplicates.
 *  - The tap PendingIntent opens `MainActivity` with the target type/id, which the activity
 *    forwards to the navigation graph as a deep link.
 */
@Singleton
class AndroidReminderNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val channels: ReminderNotificationChannels,
) : ReminderNotifier {

    override fun areNotificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    override fun show(reminder: Reminder, content: ReminderNotificationContent) {
        if (!areNotificationsAllowed()) return
        channels.ensureCreated()

        val target = ReminderNotificationTarget(content.targetType, content.targetId)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_DEEP_LINK_ROUTE, target.route)
        }
        val notificationId = reminder.id.hashCode() and 0x7FFFFFFF
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channel = when (content.targetType) {
            com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType.TASK ->
                ReminderNotificationChannels.CHANNEL_TASK_REMINDERS
            com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType.HABIT ->
                ReminderNotificationChannels.CHANNEL_HABIT_REMINDERS
        }

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()

        ReminderLog.d(
            "Notification posting attempted: id=${reminder.id}, " +
                "notificationId=$notificationId, channel=$channel",
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }.onSuccess {
            ReminderLog.d("Notification posted: id=${reminder.id}, notificationId=$notificationId")
        }.onFailure { error ->
            ReminderLog.e(
                "Notification post failed: id=${reminder.id}, notificationId=$notificationId",
                error,
            )
        }
    }
}

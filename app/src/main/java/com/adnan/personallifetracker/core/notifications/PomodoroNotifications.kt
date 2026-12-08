package com.adnan.personallifetracker.core.notifications

import android.Manifest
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
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroNotifier
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroSessionType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPomodoroNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val channels: ReminderNotificationChannels,
) : PomodoroNotifier {

    override fun showSessionCompleted(completedType: PomodoroSessionType) {
        if (!canPostNotifications()) return
        channels.ensureCreated()

        val (title, body) = when (completedType) {
            PomodoroSessionType.FOCUS -> "Focus session complete" to "Time for a break. Your 25-minute focus session is logged."
            PomodoroSessionType.SHORT_BREAK -> "Short break finished" to "Ready to start your next 25-minute focus session."
            PomodoroSessionType.LONG_BREAK -> "Long break finished" to "Refreshed and ready for a new Pomodoro cycle."
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_DEEP_LINK_ROUTE, "track/pomodoro")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ReminderNotificationChannels.CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private companion object {
        const val NOTIFICATION_ID = 90401
    }
}

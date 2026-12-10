package com.adnan.personallifetracker.feature.deepfocus.platform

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
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ongoing low-priority status notification shown while a session runs. It carries no
 * session-ending action — there is no early exit anywhere: a session always runs to its
 * scheduled end time, at which point the notification dismisses itself (setTimeoutAfter)
 * alongside the session's automatic expiry. It degrades silently when the notification
 * permission is not granted.
 */
@Singleton
class AndroidDeepFocusNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeepFocusNotifier {

    override fun showSessionActive(endAtEpochMillis: Long) {
        val remainingMillis = endAtEpochMillis - System.currentTimeMillis()
        // Already past the scheduled end time — the session is over; show nothing.
        if (remainingMillis <= 0L) return
        if (!canPostNotifications()) return
        ensureChannel()

        val endLabel = runCatching {
            Instant.ofEpochMilli(endAtEpochMillis)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
        }.getOrDefault("")

        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_DEEP_LINK_ROUTE, "settings/deep-focus")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle("Deep Focus active")
            .setContentText(if (endLabel.isEmpty()) "Apps stay blocked until the session ends." else "Apps stay blocked until $endLabel")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            // Self-dismiss exactly when the session's scheduled end time passes, even if the
            // app process and the accessibility service are not running at that moment.
            .setTimeoutAfter(remainingMillis)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    override fun cancelSessionNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Deep Focus sessions",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Ongoing status while a Deep Focus session blocks distracting apps"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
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
        const val CHANNEL_ID = "deep_focus_sessions"
        const val NOTIFICATION_ID = 90501
    }
}

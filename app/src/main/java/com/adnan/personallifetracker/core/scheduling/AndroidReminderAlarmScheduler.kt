package com.adnan.personallifetracker.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.feature.reminders.domain.ReminderAlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Exported constants for the reminder alarm plumbing. Kept in one place so the receiver,
 * the notification dispatcher, and the deep-link handling cannot drift apart.
 */
object ReminderAlarmContract {
    const val ACTION_FIRE_REMINDER = "com.adnan.personallifetracker.action.FIRE_REMINDER"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_TARGET_TYPE = "extra_target_type"
    const val EXTRA_TARGET_ID = "extra_target_id"

    /** Request-code namespace offset so reminder ids never collide with other PendingIntents. */
    private const val REQUEST_CODE_BASE = 10_000

    /**
     * Stable positive request code per reminder. Masking the hash keeps it in a safe range for
     * `PendingIntent` while remaining deterministic across process restarts (so cancel always
     * targets the same alarm that schedule created).
     */
    fun requestCodeFor(reminderId: String): Int =
        (REQUEST_CODE_BASE + reminderId.hashCode()) and 0x7FFFFFFF

    fun intentFor(context: Context, reminder: Reminder): Intent =
        Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_TARGET_TYPE, reminder.targetType.name)
            putExtra(EXTRA_TARGET_ID, reminder.targetId)
            // Distinct data URI keeps PendingIntents distinct even if extras are ignored.
            data = android.net.Uri.parse("plt-reminder://${reminder.id}")
            setPackage(context.packageName)
        }
}

/**
 * AlarmManager-backed [ReminderAlarmScheduler].
 *
 * Reliability choices:
 *  - `setExactAndAllowWhileIdle` is used when the OS permits exact alarms, because reminders are
 *    a concrete user-facing schedule.
 *  - When exact alarms are not permitted (API 31+ without `SCHEDULE_EXACT_ALARM`, or a user
 *    revoking it later), it degrades to `setAndAllowWhileIdle` so the reminder still arrives,
 *    possibly slightly late, instead of being dropped. The UI reports this degraded state.
 *  - Every alarm uses a stable request code derived from the reminder id, so scheduling is
 *    idempotent and cancelling always targets the same PendingIntent.
 */
@Singleton
class AndroidReminderAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderAlarmScheduler {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override fun schedule(reminder: Reminder, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = alarmPendingIntent(reminder, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return

        val exact = canScheduleExactAlarms()
        try {
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            // Exact-alarm permission can be revoked between the check and the call.
            runCatching {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
    }

    override fun cancel(reminderId: String) {
        val manager = alarmManager ?: return
        val requestCode = ReminderAlarmContract.requestCodeFor(reminderId)
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmContract.ACTION_FIRE_REMINDER
            data = android.net.Uri.parse("plt-reminder://$reminderId")
            setPackage(context.packageName)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            manager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun alarmPendingIntent(reminder: Reminder, flags: Int): PendingIntent? {
        val requestCode = ReminderAlarmContract.requestCodeFor(reminder.id)
        val intent = ReminderAlarmContract.intentFor(context, reminder)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

package com.adnan.personallifetracker.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.feature.reminders.domain.ReminderAlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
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

    /**
     * Stable positive request code per reminder. Delegates to the pure-Kotlin
     * [com.adnan.personallifetracker.core.domain.reminder.ReminderRequestCodes] so the mapping
     * is deterministic across process restarts (cancel always targets the alarm that schedule
     * created) and can be unit-tested without Android.
     */
    fun requestCodeFor(reminderId: String): Int =
        com.adnan.personallifetracker.core.domain.reminder.ReminderRequestCodes
            .forReminder(reminderId)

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
        val manager = alarmManager
        if (manager == null) {
            ReminderLog.e("Cannot schedule reminder ${reminder.id}: AlarmManager unavailable")
            return
        }
        val pendingIntent = alarmPendingIntent(reminder, PendingIntent.FLAG_UPDATE_CURRENT)
        if (pendingIntent == null) {
            ReminderLog.e("Cannot schedule reminder ${reminder.id}: PendingIntent unavailable")
            return
        }

        val exact = canScheduleExactAlarms()
        val localTime = Instant.ofEpochMilli(triggerAtMillis).atZone(ZoneId.systemDefault())
        ReminderLog.d(
            "Scheduling reminder id=${reminder.id} at $localTime " +
                "(triggerAt=$triggerAtMillis, exact=$exact)",
        )
        try {
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            ReminderLog.d("Reminder scheduled: id=${reminder.id}, exact=$exact")
        } catch (error: SecurityException) {
            // Exact-alarm permission can be revoked between the check and the call.
            ReminderLog.w("Exact alarm rejected for ${reminder.id}; falling back to inexact", error)
            runCatching {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }.onSuccess {
                ReminderLog.d("Reminder scheduled (inexact fallback): id=${reminder.id}")
            }.onFailure { fallbackError ->
                ReminderLog.e("Inexact fallback failed for ${reminder.id}", fallbackError)
            }
        } catch (error: Throwable) {
            ReminderLog.e("Failed to schedule reminder ${reminder.id}", error)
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
            ReminderLog.d("Reminder cancelled: id=$reminderId, requestCode=$requestCode")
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

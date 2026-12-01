package com.adnan.personallifetracker.core.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adnan.personallifetracker.feature.reminders.domain.RecordReminderDeliveryUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderNotifier
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
import com.adnan.personallifetracker.core.domain.reminder.ReminderNotificationText
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderRules
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import dagger.hilt.android.AndroidEntryPoint
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives a fired reminder alarm.
 *
 * Asynchronous work runs on its own scope because `onReceive` must return quickly; Hilt injects
 * the collaborators via `@AndroidEntryPoint`. Delivery is conditional:
 *  - the reminder must still exist and still be enabled,
 *  - the owning task/habit must still be eligible (not archived, not completed),
 *  - the alarm must not be stale (see [ReminderRules.shouldDeliver]).
 *
 * Nothing here records activity: delivery updates only `lastFiredAt` / the next occurrence.
 */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var targetRepository: ReminderTargetRepository
    @Inject lateinit var notifier: ReminderNotifier
    @Inject lateinit var recordDelivery: RecordReminderDeliveryUseCase

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderAlarmContract.ACTION_FIRE_REMINDER) return
        val reminderId = intent.getStringExtra(ReminderAlarmContract.EXTRA_REMINDER_ID) ?: return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                deliver(reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun deliver(reminderId: String) {
        val firedAt = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val reminder = reminderRepository.findById(reminderId) ?: return
        if (!reminder.enabled) return
        if (!ReminderRules.shouldDeliver(reminder, firedAt, zone)) {
            // Stale alarm (e.g. fired while the device was off): do not mislead the user, but do
            // advance DAILY state so the next occurrence is scheduled instead of repeating.
            if (reminder.repeat == ReminderRepeat.DAILY) {
                recordDelivery(reminderId, firedAt)
            }
            return
        }

        val target = when (reminder.targetType) {
            ReminderTargetType.TASK -> targetRepository.loadTaskTarget(reminder.targetId)
            ReminderTargetType.HABIT -> targetRepository.loadHabitTarget(reminder.targetId)
        }
        if (target == null) {
            reminderRepository.deleteById(reminderId)
            return
        }
        if (!ReminderRules.isTargetEligible(reminder.targetType, target.archived, target.completed)) return

        if (notifier.areNotificationsAllowed()) {
            notifier.show(
                reminder,
                ReminderNotificationText.forTarget(
                    targetType = reminder.targetType,
                    targetId = reminder.targetId,
                    targetTitle = target.title,
                    targetDetail = target.detail,
                ),
            )
        }

        recordDelivery(reminderId, firedAt)
    }
}

/**
 * Reschedules every reminder after events that clear the OS alarm registry:
 * `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, and
 * `LOCKED_BOOT_COMPLETED` (direct-boot is not enabled, so the boot broadcast is the trigger).
 */
@AndroidEntryPoint
class ReminderRescheduleReceiver : BroadcastReceiver() {

    @Inject lateinit var reconcile: ReconcileRemindersUseCase

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in RESCHEDULE_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                reconcile()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
        )
    }
}

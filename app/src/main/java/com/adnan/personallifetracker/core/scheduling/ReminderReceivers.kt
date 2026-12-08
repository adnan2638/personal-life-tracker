package com.adnan.personallifetracker.core.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adnan.personallifetracker.core.domain.reminder.ReminderNotificationText
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderRules
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.feature.pomodoro.domain.CompletePomodoroIfDueUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroAlarmScheduler
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroNotifier
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroStatus
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.RecordReminderDeliveryUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderNotifier
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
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
    @Inject lateinit var reconcileReminders: ReconcileRemindersUseCase

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderAlarmContract.ACTION_FIRE_REMINDER) {
            ReminderLog.w("Ignoring unexpected broadcast action=${intent.action}")
            return
        }
        val reminderId = intent.getStringExtra(ReminderAlarmContract.EXTRA_REMINDER_ID)
        if (reminderId == null) {
            ReminderLog.w("Alarm received without a reminder id")
            return
        }
        ReminderLog.d("Alarm received: id=$reminderId")

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                deliver(reminderId)
            } catch (error: Throwable) {
                ReminderLog.e("Alarm delivery failed: id=$reminderId", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun deliver(reminderId: String) {
        val firedAt = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val reminder = reminderRepository.findById(reminderId)
        if (reminder == null) {
            ReminderLog.w("Alarm dropped: reminder no longer exists: id=$reminderId")
            return
        }
        if (!reminder.enabled) {
            ReminderLog.d("Alarm dropped: reminder disabled: id=$reminderId")
            return
        }
        if (!ReminderRules.shouldDeliver(reminder, firedAt, zone)) {
            // Stale alarm (e.g. fired while the device was off): do not mislead the user, but do
            // advance DAILY state so the next occurrence is scheduled instead of repeating.
            ReminderLog.d("Alarm dropped as stale: id=$reminderId, firedAt=$firedAt")
            if (reminder.repeat == ReminderRepeat.DAILY) {
                recordDelivery(reminderId, firedAt)
                reconcileReminders()
            }
            return
        }

        val target = when (reminder.targetType) {
            ReminderTargetType.TASK -> targetRepository.loadTaskTarget(reminder.targetId)
            ReminderTargetType.HABIT -> targetRepository.loadHabitTarget(reminder.targetId)
        }
        if (target == null) {
            ReminderLog.d("Alarm dropped: target missing: id=$reminderId")
            reminderRepository.deleteById(reminderId)
            return
        }
        if (!ReminderRules.isTargetEligible(reminder.targetType, target.archived, target.completed)) {
            ReminderLog.d(
                "Alarm dropped: target ineligible: id=$reminderId, " +
                    "archived=${target.archived}, completed=${target.completed}",
            )
            // The target observer normally handles this; reconcile here as a safety net so the
            // stale alarm cannot remain registered.
            reconcileReminders()
            return
        }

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
        } else {
            ReminderLog.w("Notification skipped: notifications are blocked: id=$reminderId")
        }

        val advanced = recordDelivery(reminderId, firedAt)
        ReminderLog.d(
            "Delivery recorded: id=$reminderId, repeat=${reminder.repeat}, " +
                "nextDate=${advanced?.scheduledDate}",
        )
        // Do not rely solely on the reminder-table observer to arm the next DAILY occurrence:
        // the process may be reclaimed as soon as this broadcast finishes.
        reconcileReminders()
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
    @Inject lateinit var pomodoroRepository: PomodoroRepository
    @Inject lateinit var pomodoroAlarmScheduler: PomodoroAlarmScheduler
    @Inject lateinit var pomodoroNotifier: PomodoroNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in RESCHEDULE_ACTIONS) return
        ReminderLog.d("Reschedule broadcast received: action=$action")

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                reconcile()
                reconcilePomodoroTimer()
            } catch (error: Throwable) {
                ReminderLog.e("Reschedule after $action failed", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun reconcilePomodoroTimer() {
        val timer = pomodoroRepository.getTimerState()
        if (timer.status != PomodoroStatus.RUNNING) return
        val endAt = timer.endAtMillis ?: return
        if (System.currentTimeMillis() >= endAt) {
            CompletePomodoroIfDueUseCase(
                repository = pomodoroRepository,
                alarmScheduler = pomodoroAlarmScheduler,
                notifier = pomodoroNotifier,
            ).invoke(forceFromAlarm = false)
        } else {
            pomodoroAlarmScheduler.schedule(endAt, timer.sessionType)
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

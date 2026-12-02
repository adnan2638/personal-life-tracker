package com.adnan.personallifetracker.feature.reminders.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderStatus
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.core.notifications.ReminderPermissionState
import com.adnan.personallifetracker.core.scheduling.ReminderReconcileWorker
import com.adnan.personallifetracker.feature.reminders.domain.DeleteReminderUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ObserveReminderStatusUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderAlarmScheduler
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderSyncReport
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderEnabledUseCase
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderCommand
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReminderStatusUiState(
    val statuses: Map<String, ReminderStatus> = emptyMap(),
    val error: String? = null,
)

data class ReminderCenterUiState(
    val taskReminders: List<ReminderStatus> = emptyList(),
    val habitReminders: List<ReminderStatus> = emptyList(),
    val permissions: ReminderPermissionState = ReminderPermissionState(),
    val lastReport: ReminderSyncReport? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
)

/**
 * Owns every reminder mutation in the UI layer.
 *
 * Design note: use cases here only write to Room; alarms are always produced by the single
 * reconciliation authority that observes the reminder table. This is why "cancel" and "reschedule"
 * can never disagree with the database.
 */
@HiltViewModel
class ReminderViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val setReminder: SetReminderUseCase,
    private val setEnabled: SetReminderEnabledUseCase,
    private val deleteReminder: DeleteReminderUseCase,
    private val observeStatus: ObserveReminderStatusUseCase,
    private val reconcileReminders: ReconcileRemindersUseCase,
    private val alarmScheduler: ReminderAlarmScheduler,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)
    private val _message = MutableStateFlow<String?>(null)
    private val _report = MutableStateFlow<ReminderSyncReport?>(null)

    /** Per-target status, keyed by `Reminder.id`, refreshed from stored state. */
    private val _statuses = MutableStateFlow<Map<String, ReminderStatus>>(emptyMap())
    val status: StateFlow<ReminderStatusUiState> = combine(_statuses, _error) { statuses, error ->
        ReminderStatusUiState(statuses, error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReminderStatusUiState(),
    )

    val centerState: StateFlow<ReminderCenterUiState> =
        combine(reminderRepository.observeAll(), _report, _error, _message) { reminders, report, error, message ->
            val permissions = ReminderPermissionState.read(
                context = context,
                exactAlarmsGranted = alarmScheduler.canScheduleExactAlarms(),
            )
            val nowMillis = System.currentTimeMillis()
            val zone = java.time.ZoneId.systemDefault()
            val statuses = reminders.map { reminder ->
                ReminderStatus(
                    targetType = reminder.targetType,
                    targetId = reminder.targetId,
                    hasReminder = true,
                    enabled = reminder.enabled,
                    repeat = reminder.repeat,
                    scheduledLabel = reminder.formattedSchedule(),
                    nextTriggerAtMillis = com.adnan.personallifetracker.core.domain.reminder.ReminderRules
                        .nextTriggerAt(reminder, nowMillis, zone),
                    lastFiredAt = reminder.lastFiredAt,
                    targetEligible = true,
                    notificationsAllowed = permissions.notificationsGranted,
                    exactAlarmsAllowed = permissions.exactAlarmsGranted,
                )
            }
            ReminderCenterUiState(
                taskReminders = statuses.filter { it.targetType == ReminderTargetType.TASK },
                habitReminders = statuses.filter { it.targetType == ReminderTargetType.HABIT },
                permissions = permissions,
                lastReport = report,
                isLoading = false,
                error = error,
                message = message,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReminderCenterUiState(),
        )

    /** Called by the Task/Habit forms to load the current reminder into the editor. */
    fun loadDraft(
        targetType: ReminderTargetType,
        targetId: String,
        targetArchived: Boolean,
        targetCompleted: Boolean,
        onLoaded: (ReminderDraft) -> Unit,
    ) {
        viewModelScope.launch {
            val reminder = reminderRepository.findForTarget(targetType, targetId)
            val status = runCatching {
                observeStatus(targetType, targetId, targetArchived, targetCompleted)
            }.getOrNull()
            if (status != null) {
                _statuses.value = _statuses.value + (Reminder.idFor(targetType, targetId) to status)
            }
            onLoaded(
                if (reminder == null) {
                    ReminderDraft().copy(
                        time = defaultTimeFor(targetType, targetId),
                    )
                } else {
                    ReminderDraft(
                        enabled = reminder.enabled,
                        date = reminder.scheduledDate,
                        time = reminder.scheduledTime,
                        repeat = reminder.repeat,
                        isPersisted = true,
                    )
                },
            )
        }
    }

    /**
     * Persists the reminder editor state. Called from the same "Save" action as the task/habit
     * so a user never ends up with saved fields but a forgotten reminder.
     */
    fun persistDraft(
        targetType: ReminderTargetType,
        targetId: String,
        draft: ReminderDraft,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val outcome = runCatching {
                if (!draft.enabled && !draft.isPersisted) {
                    // Nothing was ever configured: nothing to write.
                    onDone()
                    return@runCatching
                }
                if (!draft.enabled) {
                    setEnabled(targetType, targetId, false)
                } else {
                    setReminder(
                        SetReminderCommand(
                            targetType = targetType,
                            targetId = targetId,
                            scheduledDate = draft.date,
                            scheduledTime = draft.time,
                            repeat = draft.repeat,
                            enabled = true,
                        ),
                    )
                }
                runCatching { reconcileReminders() }
                onDone()
            }
            outcome.onFailure { _error.value = it.message }
        }
    }

    fun toggleEnabled(targetType: ReminderTargetType, targetId: String, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                setEnabled(targetType, targetId, enabled)
                reconcileReminders()
            }.onFailure { _error.value = it.message }
        }
    }

    fun cancelReminder(targetType: ReminderTargetType, targetId: String) {
        viewModelScope.launch {
            runCatching {
                deleteReminder(targetType, targetId)
                // Cancel immediately as well: the observer would do it on the next emission, but
                // an explicit cancel keeps the OS registry consistent even if the observer is
                // not currently collecting (app in background).
                alarmScheduler.cancel(Reminder.idFor(targetType, targetId))
                reconcileReminders()
                _message.value = "Reminder removed."
            }.onFailure { _error.value = it.message }
        }
    }

    /** Manual "re-check now" action from Settings → Reminders. */
    fun runSync() {
        viewModelScope.launch {
            runCatching { reconcileReminders() }
                .onSuccess { report ->
                    _report.value = report
                    _message.value = "Reminder check: ${report.summary}"
                    ReminderReconcileWorker.enqueue(context)
                }
                .onFailure { _error.value = it.message }
        }
    }

    fun clearMessages() {
        _error.value = null
        _message.value = null
    }

    private fun defaultTimeFor(targetType: ReminderTargetType, targetId: String) =
        java.time.LocalTime.of(9, 0)
}

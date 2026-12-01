package com.adnan.personallifetracker.feature.reminders.presentation

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderStatus
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.core.notifications.ReminderPermissionState
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Draft state of the reminder editor, owned by the calling form so it participates in the same
 * single "save" action as the rest of the task/habit fields.
 */
data class ReminderDraft(
    val enabled: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.of(9, 0),
    val repeat: ReminderRepeat = ReminderRepeat.ONCE,
    /** True when an existing reminder row exists for this target. */
    val isPersisted: Boolean = false,
) {
    fun dateText(): String = date.toString()
    fun timeText(): String = time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
}

/** Builds an editor draft from a stored reminder status (used by status-driven editors). */
fun reminderDraftFromStatus(status: ReminderStatus?): ReminderDraft =
    ReminderDraft(
        enabled = status?.enabled ?: false,
        isPersisted = status?.hasReminder ?: false,
        repeat = status?.repeat ?: ReminderRepeat.ONCE,
    )

/**
 * Reminder editor embedded in the Task and Habit forms.
 *
 * Behaviour:
 *  - The reminder is optional; "off" simply removes the alarm at the next reconciliation.
 *  - Date and time are editable inline with a Material time picker; one-time vs daily recurrence
 *    is explicit rather than inferred.
 *  - The permission banner is always truthful about whether delivery will actually happen, with
 *    a one-tap path to the OS settings that control it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSection(
    draft: ReminderDraft,
    onDraftChange: (ReminderDraft) -> Unit,
    targetType: ReminderTargetType,
    notificationError: String? = null,
) {
    val context = LocalContext.current
    var showTimePicker by remember { mutableStateOf(false) }
    var notificationsAllowed by remember {
        mutableStateOf(ReminderPermissionState.areNotificationsGranted(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
    }

    // Exact-alarm permission lives in a system settings screen (API 31+); it cannot be requested.
    val exactAlarmsAllowed = remember { canUseExactAlarms(context) }

    val timeState = rememberTimePickerState(
        initialHour = draft.time.hour,
        initialMinute = draft.time.minute,
        is24Hour = false,
    )

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Reminder", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = when (targetType) {
                        ReminderTargetType.TASK -> "Notify me when it's time to work on this task"
                        ReminderTargetType.HABIT -> "Notify me when it's time for this habit"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = draft.enabled,
                onCheckedChange = { enabled ->
                    onDraftChange(draft.copy(enabled = enabled))
                    if (enabled && !notificationsAllowed && ReminderPermissionState.runtimePermissionRequired()) {
                        permissionLauncher.launch(ReminderPermissionState.NOTIFICATION_PERMISSION)
                    }
                },
                modifier = Modifier.semantics { contentDescription = "Reminder enabled" },
            )
        }

        if (draft.enabled) {
            OutlinedTextField(
                value = draft.dateText(),
                onValueChange = { text ->
                    com.adnan.personallifetracker.feature.reminders.domain.ReminderInputParser
                        .parseDate(text)
                        ?.let { parsed -> onDraftChange(draft.copy(date = parsed)) }
                },
                label = { Text("Reminder date (YYYY-MM-DD)") },
                supportingText = { Text("Choose the day this reminder starts") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "Time: " + draft.time.format(
                            DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()),
                        ),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                ReminderRepeat.entries.forEach { repeat ->
                    FilterChip(
                        selected = draft.repeat == repeat,
                        onClick = { onDraftChange(draft.copy(repeat = repeat)) },
                        label = { Text(if (repeat == ReminderRepeat.ONCE) "Once" else "Every day") },
                    )
                }
            }

            if (!notificationsAllowed) {
                ReminderPermissionBanner(
                    title = "Notifications are blocked",
                    body = "Your reminder is saved, but Android will not show it until you allow notifications for this app.",
                    actionLabel = "Allow notifications",
                    onAction = {
                        if (ReminderPermissionState.runtimePermissionRequired()) {
                            permissionLauncher.launch(ReminderPermissionState.NOTIFICATION_PERMISSION)
                        } else {
                            openAppNotificationSettings(context)
                        }
                    },
                )
            } else if (!exactAlarmsAllowed) {
                ReminderPermissionBanner(
                    title = "Alarms may be delayed",
                    body = "Android is limiting exact alarms, so this reminder may arrive a few minutes late. Allowing \"Alarms & reminders\" fixes that.",
                    actionLabel = "Open settings",
                    onAction = { openExactAlarmSettings(context) },
                )
            }
        }

        notificationError?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error)
        }
    }

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(
                    onClick = {
                        onDraftChange(
                            draft.copy(time = LocalTime.of(timeState.hour, timeState.minute)),
                        )
                        showTimePicker = false
                    },
                ) { Text("Set time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ReminderPermissionBanner(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(body, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/**
 * Read-only reminder card for Task and Habit details: shows exactly what will happen, offers
 * enable/disable and cancel, and explains a paused state instead of hiding it.
 */
@Composable
fun ReminderStatusCard(
    status: ReminderStatus,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = status.summaryLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (status.hasReminder) {
                    Switch(
                        checked = status.enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.semantics { contentDescription = "Reminder enabled" },
                    )
                }
            }

            if (status.hasReminder) {
                status.scheduledLabel?.let {
                    Text("Schedule: $it", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = if (status.repeat == ReminderRepeat.DAILY) "Repeats daily" else "Fires once",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!status.notificationsAllowed) {
                    Text(
                        text = "Notifications are blocked in system settings, so nothing will be shown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!status.exactAlarmsAllowed) {
                    Text(
                        text = "Exact alarms are restricted; delivery may be a few minutes late.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                OutlinedButton(onClick = onEdit) {
                    Text(if (status.hasReminder) "Edit reminder" else "Add reminder")
                }
                if (status.hasReminder) {
                    TextButton(onClick = onCancel) {
                        Text("Cancel reminder", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/** True when the OS will honour an exact alarm for this app. */
fun canUseExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return manager.canScheduleExactAlarms()
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = android.net.Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

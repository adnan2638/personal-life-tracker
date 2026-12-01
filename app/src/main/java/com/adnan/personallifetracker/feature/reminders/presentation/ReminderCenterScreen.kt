package com.adnan.personallifetracker.feature.reminders.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderStatus
import com.adnan.personallifetracker.core.notifications.ReminderPermissionState

/**
 * Settings → Reminders.
 *
 * A single, honest control surface: every reminder in the app, whether it will actually fire,
 * and the two OS permissions that decide that. From here a user can disable or cancel any
 * reminder without hunting through individual tasks and habits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderCenterRoute(
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenHabit: (String) -> Unit,
    viewModel: ReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.centerState.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.runSync() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reminders") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            if (state.isLoading) {
                item {
                    // Simplest possible loading state: a spinner row instead of an early return,
                    // which keeps the Scaffold body a single stable composable branch.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.lg),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }
            }

            item {
                Text(
                    text = "Reminders are stored on this device and delivered by Android alarms. They never mark a task or habit as done for you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.md))
            }

            // ── Permission state ─────────────────────────────────────────────
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (state.permissions.notificationsGranted) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Text("Delivery permissions", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Notifications: ${state.permissions.notificationStatusLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Exact alarms: ${state.permissions.exactAlarmStatusLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!state.permissions.notificationsGranted &&
                            ReminderPermissionState.runtimePermissionRequired()
                        ) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        ReminderPermissionState.NOTIFICATION_PERMISSION,
                                    )
                                },
                            ) { Text("Allow notifications") }
                        }
                        OutlinedButton(onClick = viewModel::runSync) {
                            Text("Re-check reminders now")
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.md))
            }

            state.message?.let { message ->
                item {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.error?.let { error ->
                item {
                    Text(text = error, color = MaterialTheme.colorScheme.error)
                }
            }

            // ── Task reminders ───────────────────────────────────────────────
            item {
                Text("Task reminders", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(AppSpacing.xs))
            }
            if (state.taskReminders.isEmpty()) {
                item { EmptyHint("No task reminders yet. Add one from any task's edit screen.") }
            } else {
                items(state.taskReminders, key = { "task-${it.targetId}" }) { status ->
                    ReminderRow(
                        status = status,
                        onOpen = { onOpenTask(status.targetId) },
                        onToggle = { enabled ->
                            viewModel.toggleEnabled(status.targetType, status.targetId, enabled)
                        },
                        onCancel = { viewModel.cancelReminder(status.targetType, status.targetId) },
                    )
                }
            }

            item {
                Spacer(Modifier.height(AppSpacing.md))
                Text("Habit reminders", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(AppSpacing.xs))
            }
            if (state.habitReminders.isEmpty()) {
                item { EmptyHint("No habit reminders yet. Add one from any habit's edit screen.") }
            } else {
                items(state.habitReminders, key = { "habit-${it.targetId}" }) { status ->
                    ReminderRow(
                        status = status,
                        onOpen = { onOpenHabit(status.targetId) },
                        onToggle = { enabled ->
                            viewModel.toggleEnabled(status.targetType, status.targetId, enabled)
                        },
                        onCancel = { viewModel.cancelReminder(status.targetType, status.targetId) },
                    )
                }
            }

            item {
                Spacer(Modifier.height(AppSpacing.lg))
                Text(
                    text = "Reliability notes: reminders are restored automatically after a reboot, after the app updates, and after a time-zone change. A periodic background check re-arms anything Android may have dropped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReminderRow(
    status: ReminderStatus,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.scheduledLabel ?: "No schedule",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = buildString {
                        append(if (status.repeat == ReminderRepeat.DAILY) "Daily" else "One-time")
                        append(" · ")
                        append(if (status.enabled) "Enabled" else "Disabled")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!status.notificationsAllowed) {
                    Text(
                        text = "Will not be shown: notifications blocked",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            androidx.compose.material3.Switch(
                checked = status.enabled,
                onCheckedChange = onToggle,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            TextButton(onClick = onOpen) { Text("Open") }
            TextButton(onClick = onCancel) {
                Text("Cancel reminder", color = MaterialTheme.colorScheme.error)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = AppSpacing.sm),
    )
}

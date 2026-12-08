package com.adnan.personallifetracker.feature.pomodoro.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroEngine
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroStatus
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PomodoroRoute(
    onBack: () -> Unit,
    viewModel: PomodoroViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.checkElapsed()
    }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.timer.status, state.timer.endAtMillis) {
        if (state.timer.status == PomodoroStatus.RUNNING) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                if (state.timer.isExpired(nowMillis)) {
                    viewModel.checkElapsed()
                    break
                }
                delay(500L)
            }
        } else {
            nowMillis = System.currentTimeMillis()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pomodoro") },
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val remainingMillis = state.timer.effectiveRemainingMillis(nowMillis)
        val totalSeconds = (remainingMillis + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val formattedTime = "%02d:%02d".format(minutes, seconds)

        var taskPickerExpanded by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(AppSpacing.lg),
        ) {
            // ── Primary Focus Hero ────────────────────────────────────────────
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        Text(
                            text = state.timer.sessionType.label.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = formattedTime,
                            style = TextStyle(
                                fontSize = 56.sp,
                                fontFeatureSettings = "tnum",
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                        Text(
                            text = "Cycle: ${state.timer.completedFocusInCycle} / ${PomodoroEngine.FOCUS_SESSIONS_BEFORE_LONG_BREAK} focus sessions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            when (state.timer.status) {
                                PomodoroStatus.IDLE -> {
                                    Button(onClick = viewModel::start) {
                                        Text("Start")
                                    }
                                }
                                PomodoroStatus.RUNNING -> {
                                    Button(onClick = viewModel::pause) {
                                        Text("Pause")
                                    }
                                    OutlinedButton(onClick = viewModel::reset) {
                                        Text("Reset")
                                    }
                                }
                                PomodoroStatus.PAUSED -> {
                                    Button(onClick = viewModel::resume) {
                                        Text("Resume")
                                    }
                                    OutlinedButton(onClick = viewModel::reset) {
                                        Text("Reset")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.xl))
            }

            // ── Linked Task ───────────────────────────────────────────────────
            item {
                Text(
                    text = "LINKED TASK",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { taskPickerExpanded = true }
                            .padding(vertical = AppSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.linkedTaskTitle ?: "No task linked",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Optional — tap to associate a task with this focus session",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { taskPickerExpanded = true }) {
                            Text(if (state.linkedTaskTitle == null) "Select" else "Change")
                        }
                    }

                    DropdownMenu(
                        expanded = taskPickerExpanded,
                        onDismissRequest = { taskPickerExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("None") },
                            onClick = {
                                viewModel.linkTask(null)
                                taskPickerExpanded = false
                            },
                        )
                        state.availableTasks.forEach { task ->
                            DropdownMenuItem(
                                text = { Text(task.title) },
                                onClick = {
                                    viewModel.linkTask(task.id)
                                    taskPickerExpanded = false
                                },
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(AppSpacing.xl))
            }

            // ── Today's Focus Summary ─────────────────────────────────────────
            item {
                Text(
                    text = "TODAY'S FOCUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Completed focus sessions", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${state.summary.completedFocusSessions}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Total focus duration", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${state.summary.totalFocusMinutes} min",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

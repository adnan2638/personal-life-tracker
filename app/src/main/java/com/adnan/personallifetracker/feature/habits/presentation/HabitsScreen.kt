package com.adnan.personallifetracker.feature.habits.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.feature.reminders.presentation.ReminderDraft
import com.adnan.personallifetracker.feature.reminders.presentation.ReminderSection
import com.adnan.personallifetracker.feature.reminders.presentation.ReminderStatusCard
import com.adnan.personallifetracker.feature.reminders.presentation.ReminderViewModel
import com.adnan.personallifetracker.feature.habits.domain.CreateHabitCommand
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitAnalytics
import com.adnan.personallifetracker.feature.habits.domain.HabitDayStatus
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.habits.domain.HabitWeekDay
import com.adnan.personallifetracker.feature.habits.domain.UpdateHabitCommand
import com.adnan.personallifetracker.feature.habits.domain.WeeklyHabitSummary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsRoute(
    onAdd: () -> Unit,
    onHabit: (String) -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val todayDate = LocalDate.now()

    // GAP-003: surface repository/validation failures (e.g. Complete/Undo toggles) as a
    // snackbar instead of dropping them silently, mirroring the GoalsRoute pattern.
    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }
    val summary = remember(state.habits, todayDate) {
        HabitAnalytics.weeklyConsistency(state.habits, todayDate)
    }
    val weekRangeLabel = remember(todayDate) {
        val monday = todayDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        "${monday.format(fmt)} – ${sunday.format(fmt)}"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habits") },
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
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add habit")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            state.habits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(AppSpacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = "No active habits yet",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tap + to create your first daily or weekly routine.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(
                        start = AppSpacing.lg,
                        end = AppSpacing.lg,
                        top = AppSpacing.sm,
                        bottom = 88.dp,
                    ),
                ) {
                    item {
                        HabitOverviewHero(summary = summary)
                        Spacer(Modifier.height(AppSpacing.xl))
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Active Habits",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = weekRangeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(AppSpacing.xs))
                    }

                    itemsIndexed(
                        items = state.habits,
                        key = { _, habit -> habit.id },
                    ) { index, habit ->
                        val isCompleteToday = habit.isCompletedOn(todayDate)
                        val weekDays = remember(habit, todayDate) {
                            HabitAnalytics.currentWeekDays(habit, todayDate)
                        }
                        HabitOverviewRow(
                            habit = habit,
                            todayDate = todayDate,
                            isCompletedToday = isCompleteToday,
                            weekDays = weekDays,
                            onClick = { onHabit(habit.id) },
                            onToggle = {
                                if (isCompleteToday) viewModel.undo(habit.id)
                                else viewModel.complete(habit.id)
                            },
                        )
                        if (index < state.habits.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitOverviewHero(summary: WeeklyHabitSummary) {
    val consistencyPct = (summary.consistencyFraction * 100f).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { summary.consistencyFraction },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeWidth = 6.dp,
                    )
                    Text(
                        text = "$consistencyPct%",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Weekly Consistency",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${summary.completedThisWeek} / ${summary.targetThisWeek} targets this week",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${summary.activeCount}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (summary.activeCount == 1) "Active" else "Active",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitOverviewRow(
    habit: Habit,
    todayDate: LocalDate,
    isCompletedToday: Boolean,
    weekDays: List<HabitWeekDay>,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics {
                    contentDescription = if (isCompletedToday) "Undo ${habit.name}" else "Complete ${habit.name}"
                }
                .clickable(role = Role.Checkbox, onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .then(
                        if (isCompletedToday) {
                            Modifier.background(semanticColors.success)
                        } else {
                            Modifier.border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isCompletedToday) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${habit.calculateStreak(todayDate)}d streak",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val expected = habit.formattedExpectedTime()
                Text(
                    text = buildString {
                        if (expected != null) append("$expected · ")
                        append("${habit.weeklyCompletions(todayDate)} / ${habit.targetPerWeek}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                WeekDotsRow(weekDays = weekDays)
            }
        }
    }
}

@Composable
private fun WeekDotsRow(weekDays: List<HabitWeekDay>) {
    val semanticColors = LocalSemanticColors.current

    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        weekDays.forEach { day ->
            val dotModifier = when (day.status) {
                HabitDayStatus.COMPLETED -> Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(semanticColors.success)
                HabitDayStatus.TODAY_PENDING -> Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                HabitDayStatus.MISSED -> Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f), CircleShape)
                HabitDayStatus.FUTURE, HabitDayStatus.BEFORE_CREATED -> Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            }
            Box(modifier = dotModifier)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailsRoute(
    habitId: String,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
    reminderViewModel: ReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val habit = state.habits.firstOrNull { it.id == habitId }
    val todayDate = LocalDate.now()
    val semanticColors = LocalSemanticColors.current
    val reminderUi by reminderViewModel.status.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showArchiveDialog by remember { mutableStateOf(false) }

    // GAP-003: surface repository/validation failures (Complete, Undo, Archive) as a snackbar
    // instead of dropping them silently, mirroring the GoalsRoute pattern.
    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }
    LaunchedEffect(habitId, habit?.updatedAt, habit?.archivedAt) {
        if (habit != null) {
            reminderViewModel.loadDraft(
                targetType = ReminderTargetType.HABIT,
                targetId = habitId,
                targetArchived = habit.archivedAt != null,
                targetCompleted = false,
            ) { }
        }
    }
    val reminderStatus =
        reminderUi.statuses[com.adnan.personallifetracker.core.domain.reminder.Reminder.idFor(
            ReminderTargetType.HABIT,
            habitId,
        )]

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habit details") },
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
        if (habit == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(AppSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text("Habit not found")
            }
        } else {
            val isCompleteToday = habit.isCompletedOn(todayDate)
            val weekDays = remember(habit, todayDate) {
                HabitAnalytics.currentWeekDays(habit, todayDate)
            }
            val recentHistory = remember(habit, todayDate) {
                HabitAnalytics.recentDayHistory(habit, todayDate, days = 14)
            }
            val recentDateSet = remember(recentHistory) {
                recentHistory.map { it.date.toString() }.toSet()
            }
            val olderCompletions = remember(habit.completions, recentDateSet) {
                habit.completions.filterNot { it in recentDateSet }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(AppSpacing.lg),
            ) {
                item {
                    Text(habit.name, style = MaterialTheme.typography.headlineMedium)
                    habit.notes?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.height(AppSpacing.xs))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(AppSpacing.lg))
                }

                // ── Progress & Streak Summary ─────────────────────────────────
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column(
                            modifier = Modifier.padding(AppSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "${habit.calculateStreak(todayDate)}",
                                        style = MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Current streak (${habit.streakDescription()})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                WeekDotsRow(weekDays = weekDays)
                            }
                            Text(
                                text = habit.weeklyProgressDescription(todayDate),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isCompleteToday) "Completed today" else "Pending today",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCompleteToday) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isCompleteToday) {
                                    OutlinedButton(onClick = { viewModel.undo(habit.id) }) {
                                        Text("Undo")
                                    }
                                } else {
                                    Button(onClick = { viewModel.complete(habit.id) }) {
                                        Text("Complete")
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(AppSpacing.lg))
                }

                // ── Routine Configuration ─────────────────────────────────────
                item {
                    Text("Routine Configuration", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(AppSpacing.sm))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column(
                            modifier = Modifier.padding(AppSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        ) {
                            Text("Frequency: ${habit.frequency.name}", style = MaterialTheme.typography.bodyMedium)
                            Text("Weekly Target: ${habit.targetPerWeek} time(s) per week", style = MaterialTheme.typography.bodyMedium)
                            Text("Expected Time: ${habit.formattedExpectedTime() ?: "Not scheduled"}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Reminder: " + (reminderStatus?.summaryLabel
                                    ?: if (habit.reminderEnabled) "Enabled" else "Disabled"),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(Modifier.height(AppSpacing.md))
                    ReminderStatusCard(
                        status = reminderStatus ?: com.adnan.personallifetracker.core.domain.reminder.ReminderStatus(
                            targetType = ReminderTargetType.HABIT,
                            targetId = habitId,
                            targetEligible = habit.archivedAt == null,
                        ),
                        onEdit = { onEdit(habit.id) },
                        onToggleEnabled = { enabled ->
                            reminderViewModel.toggleEnabled(ReminderTargetType.HABIT, habit.id, enabled)
                        },
                        onCancel = {
                            reminderViewModel.cancelReminder(ReminderTargetType.HABIT, habit.id)
                        },
                    )
                    reminderUi.error?.let { error ->
                        Spacer(Modifier.height(AppSpacing.xs))
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(AppSpacing.xl))
                }

                // ── Recent Day History (Completed vs Missed vs Pending) ───────
                item {
                    Text(
                        text = "Recent History (${habit.completions.size} total)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }

                if (recentHistory.isEmpty() && olderCompletions.isEmpty()) {
                    item {
                        Text(
                            text = "No completions recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = AppSpacing.sm),
                        )
                    }
                } else {
                    itemsIndexed(recentHistory) { index, entry ->
                        val label = entry.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                        val (statusLabel, statusColor) = when (entry.status) {
                            HabitDayStatus.COMPLETED -> "Completed" to semanticColors.success
                            HabitDayStatus.TODAY_PENDING -> "Pending today" to MaterialTheme.colorScheme.primary
                            HabitDayStatus.MISSED -> "Missed" to MaterialTheme.colorScheme.error
                            HabitDayStatus.FUTURE -> "Upcoming" to MaterialTheme.colorScheme.onSurfaceVariant
                            HabitDayStatus.BEFORE_CREATED -> "—" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = AppSpacing.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                            Text(text = statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor)
                        }
                        if (index < recentHistory.lastIndex || olderCompletions.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    items(olderCompletions) { dateStr ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = AppSpacing.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = dateStr, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Completed",
                                style = MaterialTheme.typography.labelMedium,
                                color = semanticColors.success,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                item {
                    Spacer(Modifier.height(AppSpacing.xl))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        OutlinedButton(
                            onClick = { onEdit(habit.id) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Edit")
                        }
                        TextButton(
                            onClick = { showArchiveDialog = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Archive", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    // GAP-004: archiving hides the habit and pops the screen, so it now requires an explicit
    // confirmation step instead of firing on the first tap.
    if (showArchiveDialog && habit != null) {
        AlertDialog(
            onDismissRequest = { showArchiveDialog = false },
            title = { Text("Archive habit?") },
            text = {
                Text("“${habit.name}” will be hidden from your active habits. Its completions, streak and history are kept.")
            },
            confirmButton = {
                Button(onClick = {
                    showArchiveDialog = false
                    viewModel.archive(habit.id, onBack)
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitFormRoute(
    habitId: String?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
    reminderViewModel: ReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val existing = state.habits.firstOrNull { it.id == habitId }
    var showArchiveDialog by remember { mutableStateOf(false) }

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var frequency by remember(existing) { mutableStateOf(existing?.frequency ?: HabitFrequency.WEEKLY) }
    var targetPerWeek by remember(existing) { mutableIntStateOf(existing?.targetPerWeek ?: 7) }
    var expectedTime by remember(existing) { mutableStateOf(existing?.expectedTime.orEmpty()) }

    // The reminder editor is the single source of truth for scheduling. The legacy habit
    // `reminderEnabled` flag is kept in sync from it so backup formats and existing tests remain
    // valid, and so the habit is never given two competing schedules.
    var reminderDraft by remember { mutableStateOf(ReminderDraft()) }
    val reminderUi by reminderViewModel.status.collectAsState()
    LaunchedEffect(habitId, existing?.updatedAt) {
        if (habitId != null && existing != null) {
            reminderViewModel.loadDraft(
                targetType = ReminderTargetType.HABIT,
                targetId = habitId,
                targetArchived = existing.archivedAt != null,
                targetCompleted = false,
            ) { loaded ->
                reminderDraft = loaded
                // Prime the legacy fields from the stored reminder so an existing reminder shows
                // its real time in the "expected time" field.
                if (loaded.isPersisted) {
                    expectedTime = loaded.timeText()
                }
            }
        }
    }
    // Mirror editor changes into the legacy habit fields (kept in sync, never a second schedule).
    val reminderEnabled = reminderDraft.enabled

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (habitId == null) "Add Habit" else "Edit Habit") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    placeholder = { Text("e.g. Workout, ML Learning, Qur'an") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error?.contains("name", ignoreCase = true) == true,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Frequency", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HabitFrequency.entries.forEach { f ->
                            FilterChip(
                                selected = frequency == f,
                                onClick = {
                                    frequency = f
                                    if (f == HabitFrequency.DAILY) targetPerWeek = 7
                                },
                                label = { Text(f.name) },
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Weekly Target: $targetPerWeek time(s) / week", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..7).forEach { num ->
                            FilterChip(
                                selected = targetPerWeek == num,
                                onClick = { targetPerWeek = num },
                                label = { Text("$num") },
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = expectedTime,
                    onValueChange = { expectedTime = it },
                    label = { Text("Expected time (optional)") },
                    placeholder = { Text("18:00") },
                    supportingText = { Text("24-hour time, e.g. 18:00 for 6:00 PM, 07:00 for 7:00 AM") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error?.contains("time", ignoreCase = true) == true,
                )
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(4.dp))
                ReminderSection(
                    draft = reminderDraft,
                    onDraftChange = { draft ->
                        reminderDraft = draft
                        // Keep the legacy HH:mm field aligned with the chosen reminder time.
                        if (draft.enabled) {
                            expectedTime = draft.timeText()
                        }
                    },
                    targetType = ReminderTargetType.HABIT,
                )
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }

            state.error?.let { error ->
                item {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }

            item {
                Button(
                    onClick = {
                        val trimmedTime = if (reminderDraft.enabled) reminderDraft.timeText() else expectedTime.trim().ifBlank { null }
                        val persistReminder: (String) -> Unit = { savedHabitId ->
                            reminderViewModel.persistDraft(
                                targetType = ReminderTargetType.HABIT,
                                targetId = savedHabitId,
                                draft = reminderDraft,
                                onDone = onDone,
                            )
                        }
                        if (habitId == null) {
                            viewModel.create(
                                CreateHabitCommand(
                                    name = name,
                                    notes = notes.ifBlank { null },
                                    frequency = frequency,
                                    targetPerWeek = targetPerWeek,
                                    expectedTime = trimmedTime,
                                    reminderEnabled = reminderEnabled,
                                ),
                                onCreated = { savedHabitId -> persistReminder(savedHabitId) },
                            )
                        } else {
                            viewModel.update(
                                UpdateHabitCommand(
                                    id = habitId,
                                    name = name,
                                    notes = notes.ifBlank { null },
                                    frequency = frequency,
                                    targetPerWeek = targetPerWeek,
                                    expectedTime = trimmedTime,
                                    reminderEnabled = reminderEnabled,
                                ),
                                onDone = { persistReminder(habitId) },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (habitId == null) "Save habit" else "Update habit")
                }
            }
            reminderUi.error?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error) }
            }

            if (habitId != null) {
                item {
                    OutlinedButton(
                        onClick = { showArchiveDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Archive habit", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // GAP-004: confirm before hiding an existing habit from the edit form, mirroring the
    // confirmation used in HabitDetailsRoute and the goals feature.
    if (showArchiveDialog && habitId != null) {
        AlertDialog(
            onDismissRequest = { showArchiveDialog = false },
            title = { Text("Archive habit?") },
            text = {
                Text("“${existing?.name ?: "This habit"}” will be hidden from your active habits. Its completions, streak and history are kept.")
            },
            confirmButton = {
                Button(onClick = {
                    showArchiveDialog = false
                    viewModel.archive(habitId, onDone)
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveDialog = false }) { Text("Cancel") }
            },
        )
    }
}



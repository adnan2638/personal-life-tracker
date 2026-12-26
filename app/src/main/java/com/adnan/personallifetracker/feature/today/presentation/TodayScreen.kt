package com.adnan.personallifetracker.feature.today.presentation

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.core.domain.schedule.DailyScheduleSummary
import com.adnan.personallifetracker.core.domain.schedule.DerivedItemState
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.profile.domain.GreetingFormatter
import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayRoute(
    onTask: (String) -> Unit,
    onHabit: (String) -> Unit,
    onSeeAll: (String) -> Unit = {},
    onOpenPomodoro: () -> Unit = {},
    onOpenQuran: () -> Unit = {},
    onOpenSalah: () -> Unit = {},
    onOpenStudy: () -> Unit = {},
    /** Non-null only in the personal build (Deep Focus destination registered). */
    onOpenDeepFocus: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("Today") },
                    navigationIcon = {
                        TextButton(onClick = onBack) { Text("Back") }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                            )
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        TodayScreen(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onTaskClick = onTask,
            onHabitClick = onHabit,
            onSeeAll = onSeeAll,
            onOpenPomodoro = onOpenPomodoro,
            onOpenQuran = onOpenQuran,
            onOpenSalah = onOpenSalah,
            onOpenStudy = onOpenStudy,
            onOpenDeepFocus = onOpenDeepFocus,
            onOpenSettings = if (onBack == null) onOpenSettings else null,
            onStartTask = viewModel::startTask,
            onCompleteTask = viewModel::completeTask,
            onCompleteHabit = viewModel::completeHabit,
            onUndoHabit = viewModel::undoHabit,
        )
    }
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    modifier: Modifier = Modifier,
    onTaskClick: (String) -> Unit = {},
    onHabitClick: (String) -> Unit = {},
    onSeeAll: (String) -> Unit = {},
    onOpenPomodoro: () -> Unit = {},
    onOpenQuran: () -> Unit = {},
    onOpenSalah: () -> Unit = {},
    onOpenStudy: () -> Unit = {},
    onOpenDeepFocus: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onStartTask: (String) -> Unit = {},
    onCompleteTask: (String) -> Unit = {},
    onCompleteHabit: (String) -> Unit = {},
    onUndoHabit: (String) -> Unit = {},
) {
    if (state.isLoading) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val todayDate = remember(state.date) {
        runCatching { LocalDate.parse(state.date) }.getOrDefault(LocalDate.now())
    }
    var currentHour by remember { androidx.compose.runtime.mutableIntStateOf(LocalTime.now().hour) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentHour = LocalTime.now().hour
    }
    LaunchedEffect(Unit) {
        while (true) {
            currentHour = LocalTime.now().hour
            delay(60_000L)
        }
    }
    val greeting = remember(currentHour, state.userName) {
        GreetingFormatter.formatGreeting(currentHour, state.userName)
    }
    val formattedDate = remember(todayDate) {
        todayDate.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", Locale.getDefault()))
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
    ) {
        // ── Header + Daily Progress Ring ──────────────────────────────────────
        item {
            TodayHeader(
                greeting = greeting,
                formattedDate = formattedDate,
                summary = state.summary,
                onOpenSettings = onOpenSettings,
            )
            Spacer(Modifier.height(AppSpacing.lg))
        }

        // ── Hero: Next Scheduled Active Incomplete Task ───────────────────────
        item {
            NextTaskHero(
                heroTask = state.heroTask,
                heroState = state.heroDerivedState,
                hasAnyTasksToday = state.todayTasks.isNotEmpty(),
                onClick = { state.heroTask?.let { onTaskClick(it.id) } },
                onStart = { state.heroTask?.let { onStartTask(it.id) } },
                onComplete = { state.heroTask?.let { onCompleteTask(it.id) } },
            )
            Spacer(Modifier.height(AppSpacing.xl))
        }

        // ── Today's Timeline (Chronological Flat List) ────────────────────────
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Today's Timeline",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = { onSeeAll(state.date) }) {
                    Text("See all")
                }
            }
            Spacer(Modifier.height(AppSpacing.xs))
        }

        if (state.todayTasks.isEmpty()) {
            item {
                Text(
                    text = "No tasks scheduled for today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = AppSpacing.md),
                )
            }
        } else {
            itemsIndexed(
                items = state.todayTasks,
                key = { _, task -> "task_${task.id}" },
            ) { index, task ->
                TimelineTaskRow(
                    task = task,
                    derivedState = state.taskDerivedStates[task.id] ?: DerivedItemState.UPCOMING,
                    onClick = { onTaskClick(task.id) },
                    onStart = { onStartTask(task.id) },
                    onComplete = { onCompleteTask(task.id) },
                )
                if (index < state.todayTasks.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // ── Active Habits (Compact List with Real Weekly Progress) ────────────
        item {
            Spacer(Modifier.height(AppSpacing.xl))
            Text(
                text = "Habits",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(AppSpacing.sm))
        }

        if (state.activeHabits.isEmpty()) {
            item {
                Text(
                    text = "No active habits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = AppSpacing.md),
                )
            }
        } else {
            itemsIndexed(
                items = state.activeHabits,
                key = { _, habit -> "habit_${habit.id}" },
            ) { index, habit ->
                val isCompletedToday = habit.isCompletedOn(todayDate)
                CompactHabitRow(
                    habit = habit,
                    todayDate = todayDate,
                    isCompletedToday = isCompletedToday,
                    onClick = { onHabitClick(habit.id) },
                    onComplete = { onCompleteHabit(habit.id) },
                    onUndo = { onUndoHabit(habit.id) },
                )
                if (index < state.activeHabits.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // ── Daily Focus & Tilawat Summary ─────────────────────────────────────
        item {
            Spacer(Modifier.height(AppSpacing.xl))
            Text(
                text = "Today Summary",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(AppSpacing.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPomodoro)
                    .padding(vertical = AppSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Pomodoro Focus", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${state.pomodoroSummary.completedFocusSessions} sessions · ${state.pomodoroSummary.totalFocusMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (state.quranEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenQuran)
                        .padding(vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Quran Tilawat", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${state.quranCompletedCount} / ${state.quranTotalCount} Surahs today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            // Salah + Study summaries use today's own stored records only (never inferred).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSalah)
                    .padding(vertical = AppSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Daily Salah", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${state.salahCompletedCount} / ${state.salahTotalCount} today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenStudy)
                    .padding(vertical = AppSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Study", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${state.studyMinutesToday} min today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Deep Focus Home entry (Bug D, personal build only): one compact status row.
            // Detailed configuration stays on the existing Deep Focus screen — no duplicate
            // settings surface is created here.
            if (onOpenDeepFocus != null) {
                val sessionEndAt = state.deepFocusSessionEndAt
                val deepFocusStatus = when {
                    sessionEndAt != null && !state.deepFocusAccessibilityEnabled ->
                        "Running · service off — not blocking"
                    sessionEndAt != null ->
                        "Active · ends ${formatClockTime(sessionEndAt)}"
                    state.deepFocusEnabled && state.deepFocusBlockedCount > 0 ->
                        "On · ${state.deepFocusBlockedCount} app(s) to block"
                    state.deepFocusEnabled -> "On · no apps selected"
                    else -> "Off"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDeepFocus)
                        .padding(vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Deep Focus", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = deepFocusStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Short local clock label for a session end time (e.g. "4:32 PM"); "" if unformattable. */
private fun formatClockTime(epochMillis: Long): String = runCatching {
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
}.getOrDefault("")

@Composable
private fun TodayHeader(
    greeting: String,
    formattedDate: String,
    summary: DailyScheduleSummary,
    onOpenSettings: (() -> Unit)? = null,
) {
    val percent = (summary.completionFraction * 100f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        if (onOpenSettings != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (onOpenSettings == null) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { summary.completionFraction },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeWidth = 6.dp,
                    )
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "${summary.completedItems} / ${summary.totalItems} done",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NextTaskHero(
    heroTask: Task?,
    heroState: DerivedItemState?,
    hasAnyTasksToday: Boolean,
    onClick: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current
    val isOverdue = heroState == DerivedItemState.OVERDUE

    val containerColor = if (isOverdue) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (heroTask != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
    ) {
        if (heroTask == null) {
            Column(
                modifier = Modifier.padding(AppSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = if (hasAnyTasksToday) "All caught up" else "No tasks scheduled",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = if (hasAnyTasksToday) {
                        "Every scheduled task for today is resolved."
                    } else {
                        "Add a task in Plan when you are ready."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val badgeText = when (heroState) {
                DerivedItemState.OVERDUE -> "OVERDUE"
                DerivedItemState.DUE_SOON -> "DUE SOON"
                DerivedItemState.IN_PROGRESS -> "IN PROGRESS"
                else -> "NEXT UP"
            }
            val badgeColor = when (heroState) {
                DerivedItemState.OVERDUE -> MaterialTheme.colorScheme.error
                DerivedItemState.DUE_SOON -> semanticColors.warning
                else -> MaterialTheme.colorScheme.primary
            }

            Column(
                modifier = Modifier.padding(AppSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = heroTask.priority.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = heroTask.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val timeSummary = buildTaskTimeLabel(heroTask)
                if (timeSummary != null) {
                    Text(
                        text = timeSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    if (heroTask.status == TaskStatus.PLANNED) {
                        OutlinedButton(onClick = onStart) {
                            Text("Start")
                        }
                    }
                    Button(onClick = onComplete) {
                        Text("Complete")
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTaskRow(
    task: Task,
    derivedState: DerivedItemState,
    onClick: () -> Unit,
    onStart: () -> Unit,
    onComplete: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current
    val isCompleted = task.status == TaskStatus.COMPLETED

    val statusText = when {
        isCompleted && task.completionTiming == CompletionTiming.LATE -> "Completed late"
        isCompleted -> "Completed"
        derivedState == DerivedItemState.OVERDUE -> "Overdue"
        derivedState == DerivedItemState.DUE_SOON -> "Due soon"
        derivedState == DerivedItemState.IN_PROGRESS -> "In progress"
        derivedState == DerivedItemState.PARTIAL -> "Partial"
        derivedState == DerivedItemState.MISSED -> "Missed"
        else -> null
    }
    val statusColor = when {
        isCompleted && task.completionTiming == CompletionTiming.LATE -> semanticColors.warning
        isCompleted -> semanticColors.success
        derivedState == DerivedItemState.OVERDUE -> MaterialTheme.colorScheme.error
        derivedState == DerivedItemState.DUE_SOON -> semanticColors.warning
        derivedState == DerivedItemState.IN_PROGRESS -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        CompletionCircleControl(
            checked = isCompleted,
            enabled = !isCompleted,
            contentDescription = if (isCompleted) "${task.title} completed" else "Complete ${task.title}",
            activeColor = semanticColors.success,
            onClick = onComplete,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (isCompleted) TextDecoration.LineThrough else null,
                color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val timeLabel = buildTaskTimeLabel(task)
            val metaParts = listOfNotNull(timeLabel, statusText)
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = statusColor,
                )
            }
        }

        if (task.status == TaskStatus.PLANNED) {
            TextButton(onClick = onStart) {
                Text("Start")
            }
        }
    }
}

@Composable
private fun CompactHabitRow(
    habit: Habit,
    todayDate: LocalDate,
    isCompletedToday: Boolean,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onUndo: () -> Unit,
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
        CompletionCircleControl(
            checked = isCompletedToday,
            enabled = true,
            contentDescription = if (isCompletedToday) "Undo ${habit.name}" else "Complete ${habit.name}",
            activeColor = MaterialTheme.colorScheme.primary,
            onClick = if (isCompletedToday) onUndo else onComplete,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    color = if (isCompletedToday) semanticColors.success else MaterialTheme.colorScheme.primary,
                )
            }

            val expectedLabel = habit.formattedExpectedTime()?.let { "Expected $it · " }.orEmpty()
            Text(
                text = expectedLabel + habit.weeklyProgressDescription(todayDate),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CompletionCircleControl(
    checked: Boolean,
    enabled: Boolean,
    contentDescription: String,
    activeColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Checkbox, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(activeColor)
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
            if (checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun buildTaskTimeLabel(task: Task): String? {
    val start = task.startAt?.let(::formatTime)
    val deadline = task.deadlineAt?.let(::formatTime)
    return when {
        start != null && deadline != null -> "$start – $deadline"
        start != null -> start
        deadline != null -> "Due $deadline"
        else -> null
    }
}

private fun formatTime(value: Long): String =
    Instant.ofEpochMilli(value)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a"))

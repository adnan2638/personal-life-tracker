package com.adnan.personallifetracker.feature.plan.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.core.domain.schedule.DerivedItemState
import com.adnan.personallifetracker.feature.plan.domain.PlanCalendar
import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val quickTimeSlots = listOf("09:00", "11:00", "14:00", "17:00", "20:00")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanRoute(
    selectedDateArg: String? = null,
    onAddTask: (date: String, startTime: String?) -> Unit,
    onTaskClick: (String) -> Unit,
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(selectedDateArg) {
        viewModel.applyExternalDate(selectedDateArg)
    }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plan") },
                actions = {
                    if (state.selectedDate != state.today || state.displayedMonth != YearMonth.from(state.today)) {
                        TextButton(onClick = viewModel::jumpToToday) {
                            Text("Today")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddTask(state.selectedDate.toString(), null) },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add task")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PlanScreen(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onSelectDate = viewModel::selectDate,
            onPreviousMonth = viewModel::previousMonth,
            onNextMonth = viewModel::nextMonth,
            onTimeSlotClick = { slot ->
                onAddTask(state.selectedDate.toString(), slot)
            },
            onTaskClick = onTaskClick,
            onStartTask = viewModel::startTask,
            onCompleteTask = viewModel::completeTask,
        )
    }
}

@Composable
fun PlanScreen(
    state: PlanUiState,
    modifier: Modifier = Modifier,
    onSelectDate: (LocalDate) -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onTimeSlotClick: (String) -> Unit = {},
    onTaskClick: (String) -> Unit = {},
    onStartTask: (String) -> Unit = {},
    onCompleteTask: (String) -> Unit = {},
) {
    if (state.isLoading) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val weekdayHeaders = remember { PlanCalendar.weekdayHeaders() }
    val monthCells = remember(state.displayedMonth) {
        PlanCalendar.monthGridCells(state.displayedMonth)
    }
    val monthTitle = remember(state.displayedMonth) {
        state.displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }
    val selectedDateTitle = remember(state.selectedDate) {
        state.selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }
    val totalDayTasks = state.scheduledTasks.size + state.anyTimeTasks.size

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = AppSpacing.lg,
            end = AppSpacing.lg,
            top = AppSpacing.sm,
            bottom = 88.dp,
        ),
    ) {
        // ── Month Header & Navigation ─────────────────────────────────────────
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onNextMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.sm))
        }

        // ── Weekday Headers (Monday-first, locale-aware) ──────────────────────
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.xs))
        }

        // ── Calendar Grid ─────────────────────────────────────────────────────
        val weeks = monthCells.chunked(7)
        itemsIndexed(weeks) { _, week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            ) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                    } else {
                        val isSelected = date == state.selectedDate
                        val isToday = date == state.today
                        val density = state.densityByDate[date.toString()] ?: 0
                        CalendarDayCell(
                            date = date,
                            isSelected = isSelected,
                            isToday = isToday,
                            taskCount = density,
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(AppSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(AppSpacing.md))
        }

        // ── Selected Day Header ───────────────────────────────────────────────
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedDateTitle,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = if (totalDayTasks == 1) "1 task" else "$totalDayTasks tasks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(AppSpacing.sm))
        }

        // ── Quick Time Slots (Tap to prefill Add Task) ────────────────────────
        item {
            Text(
                text = "Schedule a time slot",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AppSpacing.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                quickTimeSlots.forEach { slot ->
                    AssistChip(
                        onClick = { onTimeSlotClick(slot) },
                        label = { Text(formatSlotLabel(slot)) },
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.md))
        }

        // ── Daily Task Timeline (Scheduled vs Any time) ───────────────────────
        if (totalDayTasks == 0) {
            item {
                Text(
                    text = "No tasks scheduled for $selectedDateTitle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = AppSpacing.md),
                )
            }
        } else {
            if (state.scheduledTasks.isNotEmpty()) {
                item {
                    Text(
                        text = "Scheduled",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }
                itemsIndexed(
                    items = state.scheduledTasks,
                    key = { _, task -> "sched_${task.id}" },
                ) { index, task ->
                    PlanTaskRow(
                        task = task,
                        categoryName = task.categoryId?.let { state.categoriesById[it] },
                        derivedState = state.derivedStates[task.id] ?: DerivedItemState.UPCOMING,
                        timeLabel = buildScheduledTimeLabel(task),
                        onClick = { onTaskClick(task.id) },
                        onStart = { onStartTask(task.id) },
                        onComplete = { onCompleteTask(task.id) },
                    )
                    if (index < state.scheduledTasks.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            if (state.anyTimeTasks.isNotEmpty()) {
                item {
                    if (state.scheduledTasks.isNotEmpty()) {
                        Spacer(Modifier.height(AppSpacing.lg))
                    }
                    Text(
                        text = "Any time",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }
                itemsIndexed(
                    items = state.anyTimeTasks,
                    key = { _, task -> "any_${task.id}" },
                ) { index, task ->
                    PlanTaskRow(
                        task = task,
                        categoryName = task.categoryId?.let { state.categoriesById[it] },
                        derivedState = state.derivedStates[task.id] ?: DerivedItemState.UPCOMING,
                        timeLabel = "Any time",
                        onClick = { onTaskClick(task.id) },
                        onStart = { onStartTask(task.id) },
                        onComplete = { onCompleteTask(task.id) },
                    )
                    if (index < state.anyTimeTasks.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    taskCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics { contentDescription = date.toString() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(
                    when {
                        isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                        isToday -> Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        )
                        else -> Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }

        Spacer(Modifier.height(2.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(6.dp),
        ) {
            val dotCount = taskCount.coerceAtMost(4)
            repeat(dotCount) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun PlanTaskRow(
    task: Task,
    categoryName: String?,
    derivedState: DerivedItemState,
    timeLabel: String,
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
    val metaColor = when {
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
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics {
                    contentDescription = if (isCompleted) "${task.title} completed" else "Complete ${task.title}"
                }
                .then(
                    if (!isCompleted) Modifier.clickable(role = Role.Checkbox, onClick = onComplete)
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .then(
                        if (isCompleted) {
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
                if (isCompleted) {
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
            val meta = listOfNotNull(timeLabel, categoryName, statusText).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodyMedium,
                color = metaColor,
            )
        }

        if (task.status == TaskStatus.PLANNED) {
            TextButton(onClick = onStart) {
                Text("Start")
            }
        }
    }
}

private fun formatSlotLabel(slot24h: String): String =
    runCatching {
        LocalTime.parse(slot24h).format(DateTimeFormatter.ofPattern("h:mm a"))
    }.getOrDefault(slot24h)

private fun buildScheduledTimeLabel(task: Task): String {
    val start = task.startAt?.let(::formatTime)
    val deadline = task.deadlineAt?.let(::formatTime)
    return when {
        start != null && deadline != null -> "$start – $deadline"
        start != null -> start
        deadline != null -> "Due $deadline"
        else -> "Any time"
    }
}

private fun formatTime(value: Long): String =
    Instant.ofEpochMilli(value)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a"))

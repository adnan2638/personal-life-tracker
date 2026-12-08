package com.adnan.personallifetracker.feature.insights.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.insights.domain.InsightsAnalytics
import com.adnan.personallifetracker.feature.insights.domain.InsightsReport
import com.adnan.personallifetracker.feature.insights.domain.WeekDayInsight
import com.adnan.personallifetracker.feature.wellbeing.domain.UsagePermissionStatus
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingAnalytics
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsRoute(
    viewModel: InsightsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshWellbeing()
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Insights") }) },
    ) { padding ->
        InsightsScreen(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onPreviousDay = { viewModel.shiftDate(-1) },
            onNextDay = { viewModel.shiftDate(1) },
            onJumpToToday = viewModel::jumpToToday,
        )
    }
}

@Composable
fun InsightsScreen(
    state: InsightsUiState,
    modifier: Modifier = Modifier,
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onJumpToToday: () -> Unit = {},
) {
    val report = state.report
    if (state.isLoading || report == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val dateLabel = remember(report.date) {
        report.date.format(DateTimeFormatter.ofPattern("EEEE · d MMMM", Locale.getDefault()))
    }
    val weekLabel = remember(report.week.start, report.week.end) {
        val start = report.week.start.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        val end = report.week.end.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        "$start – $end"
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        item {
            DateSelector(
                dateLabel = dateLabel,
                showToday = report.date != state.today,
                onPreviousDay = onPreviousDay,
                onNextDay = onNextDay,
                onJumpToToday = onJumpToToday,
            )
        }

        if (!report.hasAnyActivity) {
            item {
                EmptyInsights()
            }
            return@LazyColumn
        }

        item {
            SectionLabel("This day")
            TaskInsightBlock(report)
            Spacer(Modifier.height(AppSpacing.md))
            HabitInsightBlock(report = report, selectedIsToday = report.date == state.today)
        }

        item {
            Spacer(Modifier.height(AppSpacing.sm))
            SectionLabel("Week of $weekLabel")
            WeeklyInsightBlock(report)
        }

        item {
            Spacer(Modifier.height(AppSpacing.sm))
            SectionLabel("Streaks")
            if (report.streaks.isEmpty()) {
                SupportingText("No active streaks on this date.")
            } else {
                report.streaks.forEach { streak ->
                    MetricLine(title = streak.name, value = streak.description)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // ── Pomodoro Focus Statistics ─────────────────────────────────────
            item {
                Spacer(Modifier.height(AppSpacing.xl))
                SectionLabel("Pomodoro focus")
                MetricLine(
                    title = "Selected day focus",
                    value = "${state.pomodoroSummary.daySessions} sessions · ${state.pomodoroSummary.dayMinutes} min",
                    valueColor = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MetricLine(
                    title = "This week focus",
                    value = "${state.pomodoroSummary.weekSessions} sessions · ${state.pomodoroSummary.weekMinutes} min",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // ── Digital Wellbeing Summary ─────────────────────────────────────
            item {
                Spacer(Modifier.height(AppSpacing.xl))
                SectionLabel("Digital wellbeing")
                val wb = state.wellbeingSnapshot
                when {
                    wb == null -> SupportingText("Loading usage statistics…")
                    wb.permissionStatus == UsagePermissionStatus.DENIED -> {
                        SupportingText("Grant Usage Access in Track → Digital Wellbeing to see tracked foreground app usage.")
                    }
                    else -> {
                        MetricLine(
                            title = "Today's tracked app usage",
                            value = WellbeingAnalytics.formatDuration(wb.todaySummary.totalTrackedForegroundMillis),
                            valueColor = MaterialTheme.colorScheme.primary,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine(
                            title = "7-day tracked app usage",
                            value = WellbeingAnalytics.formatDuration(wb.weeklyOverview.totalTrackedForegroundMillis),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

@Composable
private fun DateSelector(
    dateLabel: String,
    showToday: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToToday: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousDay) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
        }
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onNextDay) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
        }
    }
    if (showToday) {
        TextButton(onClick = onJumpToToday, modifier = Modifier.fillMaxWidth()) {
            Text("Today")
        }
    }
}

@Composable
private fun EmptyInsights() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        Text(
            text = "No insights yet",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Daily and weekly summaries appear here from tasks and habits you record. Nothing is estimated.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TaskInsightBlock(report: InsightsReport) {
    Text(text = "Tasks", style = MaterialTheme.typography.titleMedium)
    if (report.tasksScheduled == 0) {
        SupportingText("No tasks scheduled for this date.")
        return
    }
    MetricLine(title = "Completed", value = report.tasksCompleted.toString())
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    MetricLine(title = "Still open", value = report.tasksPending.toString())
    if (report.tasksPartial > 0) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetricLine(title = "Marked partial", value = report.tasksPartial.toString())
    }
    if (report.tasksMissed > 0) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetricLine(title = "Marked missed", value = report.tasksMissed.toString())
    }
    if (report.tasksOverdue > 0) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetricLine(
            title = "Overdue",
            value = report.tasksOverdue.toString(),
            valueColor = MaterialTheme.colorScheme.error,
        )
    }
    if (report.tasksPending > 0) {
        SupportingText("Overdue includes only open tasks whose stored deadline has passed.")
    }
}

@Composable
private fun HabitInsightBlock(
    report: InsightsReport,
    selectedIsToday: Boolean,
) {
    Text(text = "Habits", style = MaterialTheme.typography.titleMedium)
    if (report.dailyHabitsExpected == 0) {
        SupportingText("No daily habits on this date.")
    } else {
        val percent = InsightsAnalytics.formatPercent(report.dailyHabitCompletionRate).orEmpty()
        MetricLine(
            title = if (selectedIsToday) "Completed today" else "Completed on this date",
            value = "${report.dailyHabitsCompleted} of ${report.dailyHabitsExpected}",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetricLine(title = "Daily completion", value = percent)
    }
    if (report.habitProgress.isEmpty()) {
        if (!report.hasAnyHabits) {
            SupportingText("No habits recorded.")
        }
    } else {
        Spacer(Modifier.height(AppSpacing.sm))
        SupportingText("Weekly progress")
        report.habitProgress.forEach { habit ->
            MetricLine(title = habit.name, value = habit.weeklyProgress)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun WeeklyInsightBlock(report: InsightsReport) {
    val week = report.week
    if (week.tasksScheduled == 0) {
        SupportingText("No tasks scheduled this week.")
    } else {
        val percent = InsightsAnalytics.formatPercent(week.taskCompletionRate).orEmpty()
        MetricLine(
            title = "Tasks completed",
            value = "${week.tasksCompleted} of ${week.tasksScheduled} · $percent",
        )
    }
    if (week.habitTarget == 0) {
        SupportingText("No habit targets this week.")
    } else {
        val percent = InsightsAnalytics.formatPercent(week.habitConsistency).orEmpty()
        MetricLine(
            title = "Habit targets",
            value = "${week.habitCompletionsTowardTarget} of ${week.habitTarget} · $percent",
        )
    }
    Spacer(Modifier.height(AppSpacing.md))
    WeekStrip(days = week.days, selectedDate = report.date)
}

@Composable
private fun WeekStrip(
    days: List<WeekDayInsight>,
    selectedDate: LocalDate,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            val selected = day.date == selectedDate
            val rate = day.combinedCompletionRate
            val label = day.date.format(DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault()))
            val description = when (rate) {
                null -> "${day.date}, nothing scheduled"
                else -> "${day.date}, ${InsightsAnalytics.formatPercent(rate)} complete"
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (rate != null && rate > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(rate.coerceIn(0f, 1f))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        LocalSemanticColors.current.success
                                    },
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.xs))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = AppSpacing.sm),
    )
}

@Composable
private fun MetricLine(
    title: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(AppSpacing.md))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = AppSpacing.sm),
    )
}

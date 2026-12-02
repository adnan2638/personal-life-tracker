package com.adnan.personallifetracker.feature.insights.domain

import com.adnan.personallifetracker.core.domain.schedule.ScheduleEvaluator
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitAnalytics
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * Pure insights derived from persisted tasks and habits.
 * Overdue is taken only from [ScheduleEvaluator.isTaskOverdue]: a stored deadline
 * that is already past, on a task that is not completed or explicitly missed.
 * Tasks without a deadline stay pending and are never treated as overdue.
 */
object InsightsAnalytics {

    fun build(
        tasks: List<Task>,
        habits: List<Habit>,
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): InsightsReport {
        val activeTasks = tasks.filter { it.deletedAt == null }
        val activeHabits = habits.filter { it.archivedAt == null }
        val dayTasks = activeTasks.filter { it.date == date.toString() }
        val dailyHabits = activeHabits.filter { existedOn(it, date, zoneId) && it.countsAsDaily() }

        val tasksCompleted = dayTasks.count { it.status == TaskStatus.COMPLETED }
        val tasksMissed = dayTasks.count { it.status == TaskStatus.MISSED }
        val tasksPartial = dayTasks.count { it.status == TaskStatus.PARTIAL }
        val tasksPending = dayTasks.count { it.status != TaskStatus.COMPLETED && it.status != TaskStatus.MISSED }
        val tasksOverdue = dayTasks.count { ScheduleEvaluator.isTaskOverdue(it, nowMillis) }
        val dailyHabitsCompleted = dailyHabits.count { it.isCompletedOn(date) }

        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val weekHabits = activeHabits.filter { existedOn(it, weekEnd, zoneId) }
        val weeklyHabitSummary = HabitAnalytics.weeklyConsistency(weekHabits, date)
        val weekDays = (0L..6L).map { offset ->
            val day = weekStart.plusDays(offset)
            val tasksOnDay = activeTasks.filter { it.date == day.toString() }
            val dailyOnDay = activeHabits.filter { existedOn(it, day, zoneId) && it.countsAsDaily() }
            WeekDayInsight(
                date = day,
                tasksScheduled = tasksOnDay.size,
                tasksCompleted = tasksOnDay.count { it.status == TaskStatus.COMPLETED },
                dailyHabitsExpected = dailyOnDay.size,
                dailyHabitsCompleted = dailyOnDay.count { it.isCompletedOn(day) },
            )
        }
        val weekTasksScheduled = weekDays.sumOf { it.tasksScheduled }
        val weekTasksCompleted = weekDays.sumOf { it.tasksCompleted }

        val habitsOnDate = activeHabits.filter { existedOn(it, date, zoneId) }

        return InsightsReport(
            date = date,
            hasAnyTasks = activeTasks.isNotEmpty(),
            hasAnyHabits = activeHabits.isNotEmpty(),
            tasksScheduled = dayTasks.size,
            tasksCompleted = tasksCompleted,
            tasksPending = tasksPending,
            tasksPartial = tasksPartial,
            tasksMissed = tasksMissed,
            tasksOverdue = tasksOverdue,
            dailyHabitsExpected = dailyHabits.size,
            dailyHabitsCompleted = dailyHabitsCompleted,
            dailyHabitCompletionRate = rate(dailyHabitsCompleted, dailyHabits.size),
            week = WeekInsight(
                start = weekStart,
                end = weekEnd,
                days = weekDays,
                tasksScheduled = weekTasksScheduled,
                tasksCompleted = weekTasksCompleted,
                taskCompletionRate = rate(weekTasksCompleted, weekTasksScheduled),
                habitCompletionsTowardTarget = weeklyHabitSummary.completedThisWeek,
                habitTarget = weeklyHabitSummary.targetThisWeek,
                habitConsistency = if (weekHabits.isEmpty()) null else weeklyHabitSummary.consistencyFraction,
            ),
            habitProgress = habitsOnDate
                .sortedBy { it.name }
                .map { habit ->
                    HabitProgressInsight(
                        id = habit.id,
                        name = habit.name,
                        weeklyProgress = habit.weeklyProgressDescription(date),
                    )
                },
            streaks = habitsOnDate
                .map { habit ->
                    StreakInsight(
                        id = habit.id,
                        name = habit.name,
                        count = habit.calculateStreak(date),
                        description = habit.streakDescription(date),
                    )
                }
                .filter { it.count > 0 }
                .sortedWith(compareByDescending<StreakInsight> { it.count }.thenBy { it.name }),
        )
    }

    fun formatPercent(rate: Float?): String? =
        rate?.let { "${(it * 100f).roundToInt()}%" }

    private fun rate(completed: Int, expected: Int): Float? =
        if (expected == 0) null else completed.toFloat() / expected.toFloat()

    private fun existedOn(habit: Habit, date: LocalDate, zoneId: ZoneId): Boolean {
        if (habit.createdAt <= 0L) return true
        val created = Instant.ofEpochMilli(habit.createdAt).atZone(zoneId).toLocalDate()
        return !date.isBefore(created)
    }

    private fun Habit.countsAsDaily(): Boolean =
        frequency == HabitFrequency.DAILY || targetPerWeek >= 7
}

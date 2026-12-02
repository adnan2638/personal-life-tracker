package com.adnan.personallifetracker.feature.insights.domain

import java.time.LocalDate

/**
 * Derived insights for one selected date. Every count comes from stored tasks and habits.
 * Rates are null when nothing was expected, so an empty day is not reported as 0%.
 */
data class InsightsReport(
    val date: LocalDate,
    val hasAnyTasks: Boolean,
    val hasAnyHabits: Boolean,
    val tasksScheduled: Int,
    val tasksCompleted: Int,
    val tasksPending: Int,
    val tasksPartial: Int,
    val tasksMissed: Int,
    val tasksOverdue: Int,
    val dailyHabitsExpected: Int,
    val dailyHabitsCompleted: Int,
    val dailyHabitCompletionRate: Float?,
    val week: WeekInsight,
    val habitProgress: List<HabitProgressInsight>,
    val streaks: List<StreakInsight>,
) {
    val hasAnyActivity: Boolean get() = hasAnyTasks || hasAnyHabits
}

data class WeekInsight(
    val start: LocalDate,
    val end: LocalDate,
    val days: List<WeekDayInsight>,
    val tasksScheduled: Int,
    val tasksCompleted: Int,
    val taskCompletionRate: Float?,
    val habitCompletionsTowardTarget: Int,
    val habitTarget: Int,
    val habitConsistency: Float?,
)

data class WeekDayInsight(
    val date: LocalDate,
    val tasksScheduled: Int,
    val tasksCompleted: Int,
    val dailyHabitsExpected: Int,
    val dailyHabitsCompleted: Int,
) {
    val combinedCompletionRate: Float?
        get() {
            val expected = tasksScheduled + dailyHabitsExpected
            if (expected == 0) return null
            return (tasksCompleted + dailyHabitsCompleted).toFloat() / expected.toFloat()
        }
}

data class HabitProgressInsight(
    val id: String,
    val name: String,
    val weeklyProgress: String,
)

data class StreakInsight(
    val id: String,
    val name: String,
    val count: Int,
    val description: String,
)

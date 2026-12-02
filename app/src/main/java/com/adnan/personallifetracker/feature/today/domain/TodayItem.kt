package com.adnan.personallifetracker.feature.today.domain

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.tasks.domain.model.Task

/**
 * Sealed union of the two item types that appear on the Today screen.
 *
 * No new domain models are introduced. Task and Habit remain the source of
 * truth; this type exists only to allow a unified LazyColumn in TodayScreen.
 */
sealed interface TodayItem {

    /** A task whose [Task.date] matches today's date. */
    data class TaskItem(val task: Task) : TodayItem

    /** An active habit that should be executed today. */
    data class HabitItem(val habit: Habit) : TodayItem
}

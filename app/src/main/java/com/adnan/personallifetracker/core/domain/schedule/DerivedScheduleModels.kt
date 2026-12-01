package com.adnan.personallifetracker.core.domain.schedule

import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming

/**
 * Derived execution state for any scheduled item at a specific point in time.
 * Always computed on read from persisted Room state; never stored in Room.
 */
enum class DerivedItemState {
    UPCOMING,
    IN_PROGRESS,
    DUE_SOON,
    OVERDUE,
    COMPLETED,
    PARTIAL,
    MISSED,
}

/**
 * Distinguishes the underlying domain origin of a [DerivedScheduleItem]
 * while keeping [Task] and [Habit] as separate domain models.
 */
enum class ScheduleItemKind {
    TASK,
    HABIT,
}

/**
 * Lightweight derived projection of a Task or Habit for a target date.
 */
data class DerivedScheduleItem(
    val id: String,
    val kind: ScheduleItemKind,
    val title: String,
    val date: String,
    val scheduledAtMillis: Long?,
    val deadlineAtMillis: Long?,
    val derivedState: DerivedItemState,
    val isCompleted: Boolean,
    val isOverdue: Boolean,
    val isDueSoon: Boolean,
    val completionTiming: CompletionTiming? = null,
    val streakCount: Int? = null,
)

/**
 * Measurable daily completion and status summary derived from active Tasks and Habits.
 */
data class DailyScheduleSummary(
    val date: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val partialTasks: Int,
    val overdueTasks: Int,
    val dueSoonTasks: Int,
    val totalHabits: Int,
    val completedHabits: Int,
    val totalItems: Int,
    val completedItems: Int,
    val completionFraction: Float,
)

/**
 * Combined snapshot of derived items (sorted deterministically) and summary for a date.
 */
data class DailyScheduleSnapshot(
    val date: String,
    val items: List<DerivedScheduleItem>,
    val summary: DailyScheduleSummary,
)

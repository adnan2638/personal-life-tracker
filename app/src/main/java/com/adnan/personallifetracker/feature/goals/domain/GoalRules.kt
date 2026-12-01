package com.adnan.personallifetracker.feature.goals.domain

import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import java.time.LocalDate

/**
 * Pure validation and derived-state rules shared by every goal use case.
 *
 * Keeping these here means the completion/reopen invariants are defined once and cannot
 * drift between create, edit, progress and complete operations.
 */
object GoalRules {

    const val MIN_PROGRESS: Int = 0
    const val MAX_PROGRESS: Int = 100

    /** Validates the descriptive fields of a goal. */
    fun validateDetails(title: String, targetDate: String?, progress: Int) {
        require(title.isNotBlank()) { "Goal title cannot be blank." }
        require(progress in MIN_PROGRESS..MAX_PROGRESS) {
            "Goal progress must be between $MIN_PROGRESS and $MAX_PROGRESS."
        }
        if (targetDate != null) {
            require(runCatching { LocalDate.parse(targetDate) }.isSuccess) {
                "Invalid target date format (use YYYY-MM-DD)."
            }
        }
    }

    /**
     * Applies a progress change to [goal].
     *
     *  - progress is clamped into 0..100.
     *  - Reaching 100 does NOT complete the goal on its own; the caller must ask the user.
     *  - A COMPLETED goal whose progress drops below 100 is reopened: ACTIVE + completedAt cleared.
     *  - An ARCHIVED goal is never mutated; the caller must reject that case first.
     */
    fun applyProgress(goal: Goal, newProgress: Int, nowMillis: Long): Goal {
        val clamped = newProgress.coerceIn(MIN_PROGRESS, MAX_PROGRESS)
        val reopened = goal.status == GoalStatus.COMPLETED && clamped < MAX_PROGRESS
        return goal.copy(
            progress = clamped,
            status = if (reopened) GoalStatus.ACTIVE else goal.status,
            completedAt = if (reopened) null else goal.completedAt,
            updatedAt = nowMillis,
        )
    }

    /**
     * Marks [goal] as completed. Completion is explicit and always records [completedAt];
     * progress is forced to 100 so the stored record can never contradict itself.
     */
    fun markCompleted(goal: Goal, nowMillis: Long): Goal = goal.copy(
        progress = MAX_PROGRESS,
        status = GoalStatus.COMPLETED,
        completedAt = nowMillis,
        updatedAt = nowMillis,
    )

    /** Sorts a list for display: incomplete first, then nearest target date, then newest. */
    fun sortForDisplay(goals: List<Goal>): List<Goal> = goals.sortedWith(
        compareBy<Goal> { it.status == GoalStatus.COMPLETED }
            .thenBy { it.targetDate == null }
            .thenBy { it.targetDate ?: "" }
            .thenByDescending { it.createdAt },
    )

    /**
     * True when the goal has an optional target date that is already in the past and the goal
     * is still active. Archived or completed goals are never flagged as overdue.
     */
    fun isOverdue(goal: Goal, today: LocalDate): Boolean {
        if (goal.status != GoalStatus.ACTIVE) return false
        val target = goal.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        return target.isBefore(today)
    }

    /** User-facing target-date label, e.g. "Target Mar 14, 2027". Null when unset. */
    fun targetDateLabel(goal: Goal): String? {
        val date = goal.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return "Target ${date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())} ${date.dayOfMonth}, ${date.year}"
    }
}

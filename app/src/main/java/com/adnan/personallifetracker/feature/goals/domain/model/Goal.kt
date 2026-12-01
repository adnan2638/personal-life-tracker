package com.adnan.personallifetracker.feature.goals.domain.model

/**
 * A long-term goal with manually reported progress.
 *
 * Goals are intentionally independent of Tasks and Habits: no milestones and no
 * task/habit linking. Progress is user-authored (0–100) and is never inferred.
 *
 * Invariants (enforced by the use cases, see `GoalRules`):
 *  - [progress] is always within 0..100.
 *  - Reaching 100 is not itself a completion; completion requires an explicit action.
 *  - [status] == [GoalStatus.COMPLETED] implies [progress] == 100 and a non-null [completedAt].
 *  - Dropping [progress] below 100 while completed restores [GoalStatus.ACTIVE] and clears
 *    [completedAt].
 *  - [targetDate] is an optional ISO-8601 local date (`YYYY-MM-DD`), matching the Task date
 *    representation used elsewhere in the app.
 */
data class Goal(
    val id: String,
    val title: String,
    val notes: String? = null,
    val progress: Int = 0,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val targetDate: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long? = null,
    val archivedAt: Long? = null,
) {
    /** Progress as a 0f..1f fraction, for progress indicators. */
    val progressFraction: Float get() = progress / 100f

    /** True once the goal leaves [GoalStatus.ACTIVE]; archive should offer no further mutation. */
    val isArchived: Boolean get() = status == GoalStatus.ARCHIVED

    val isCompleted: Boolean get() = status == GoalStatus.COMPLETED
}

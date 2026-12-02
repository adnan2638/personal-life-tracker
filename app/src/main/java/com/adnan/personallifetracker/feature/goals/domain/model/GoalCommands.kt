package com.adnan.personallifetracker.feature.goals.domain.model

/**
 * Input for creating a goal.
 *
 * [progress] may be non-zero so a goal that is already partially done can be recorded
 * as such; it never auto-completes the goal.
 */
data class CreateGoalCommand(
    val title: String,
    val notes: String? = null,
    val targetDate: String? = null,
    val progress: Int = 0,
)

/**
 * Input for editing a goal's descriptive fields.
 *
 * Progress is intentionally excluded: it is mutated only through the progress use case so
 * that the completion/reopen invariants live in exactly one place.
 */
data class UpdateGoalCommand(
    val id: String,
    val title: String,
    val notes: String? = null,
    val targetDate: String? = null,
)

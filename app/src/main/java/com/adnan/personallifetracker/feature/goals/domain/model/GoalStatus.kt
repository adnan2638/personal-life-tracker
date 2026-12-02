package com.adnan.personallifetracker.feature.goals.domain.model

/**
 * Lifecycle state of a [Goal].
 *
 * [ARCHIVED] is a soft-delete state: the record and all of its data are preserved.
 * Completing then archiving a goal is therefore lossless.
 */
enum class GoalStatus {
    ACTIVE,
    COMPLETED,
    ARCHIVED,
}

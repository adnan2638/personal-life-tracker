package com.adnan.personallifetracker.feature.goals.domain

import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import kotlin.math.roundToInt

/**
 * Aggregate counts for the goals overview. Every number is derived from stored goals only;
 * no synthetic scoring or weighting is introduced.
 */
data class GoalsSummary(
    val activeCount: Int,
    val completedCount: Int,
    val averageProgress: Int,
)

/** Pure, deterministic aggregation helpers for the Goals screen. */
object GoalAnalytics {

    fun summarize(goals: List<Goal>): GoalsSummary {
        val active = goals.filter { it.status == GoalStatus.ACTIVE }
        val completed = goals.filter { it.status == GoalStatus.COMPLETED }
        val average = if (active.isEmpty()) {
            0
        } else {
            active.map { it.progress }.average().roundToInt().coerceIn(0, 100)
        }
        return GoalsSummary(
            activeCount = active.size,
            completedCount = completed.size,
            averageProgress = average,
        )
    }

    /**
     * Splits goals into the two visible sections.
     *
     * Archived goals are excluded here as a second line of defence: the repository never
     * emits them, but the split is also asserted by unit tests so the rule is covered even
     * if a future data source returns a wider selection.
     */
    fun splitForDisplay(goals: List<Goal>): GoalSections {
        val visible = goals.filter { it.status != GoalStatus.ARCHIVED }
        val active = GoalRules.sortForDisplay(visible.filter { it.status == GoalStatus.ACTIVE })
        val completed = GoalRules.sortForDisplay(visible.filter { it.status == GoalStatus.COMPLETED })
        return GoalSections(active = active, completed = completed)
    }
}

data class GoalSections(
    val active: List<Goal>,
    val completed: List<Goal>,
)

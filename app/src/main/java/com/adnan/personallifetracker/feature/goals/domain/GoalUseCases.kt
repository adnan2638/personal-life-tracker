package com.adnan.personallifetracker.feature.goals.domain

import com.adnan.personallifetracker.feature.goals.domain.model.CreateGoalCommand
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import com.adnan.personallifetracker.feature.goals.domain.model.UpdateGoalCommand
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/** Creates a goal. Progress above 0 is recorded as-is and never auto-completes the goal. */
class CreateGoal(
    private val repository: GoalRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(command: CreateGoalCommand): Goal {
        val targetDate = command.targetDate?.trim()?.ifBlank { null }
        GoalRules.validateDetails(command.title, targetDate, command.progress)
        val timestamp = now()
        val goal = Goal(
            id = UUID.randomUUID().toString(),
            title = command.title.trim(),
            notes = command.notes?.trim()?.ifBlank { null },
            progress = command.progress.coerceIn(GoalRules.MIN_PROGRESS, GoalRules.MAX_PROGRESS),
            status = GoalStatus.ACTIVE,
            targetDate = targetDate,
            createdAt = timestamp,
            updatedAt = timestamp,
            completedAt = null,
            archivedAt = null,
        )
        repository.save(goal)
        return goal
    }
}

/** Edits the descriptive fields of a goal. Progress is deliberately not editable here. */
class UpdateGoal(
    private val repository: GoalRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(command: UpdateGoalCommand): Goal {
        val existing = repository.find(command.id)
        requireNotNull(existing) { "Goal not found: ${command.id}" }
        require(existing.status != GoalStatus.ARCHIVED) { "Archived goals cannot be edited." }
        val targetDate = command.targetDate?.trim()?.ifBlank { null }
        GoalRules.validateDetails(command.title, targetDate, existing.progress)

        val updated = existing.copy(
            title = command.title.trim(),
            notes = command.notes?.trim()?.ifBlank { null },
            targetDate = targetDate,
            updatedAt = now(),
        )
        repository.save(updated)
        return updated
    }
}

/** Reads a single goal, including archived ones (for history/details views). */
class GetGoalUseCase(
    private val repository: GoalRepository,
) {
    suspend operator fun invoke(id: String): Goal? = repository.find(id)
}

/**
 * Updates manually reported progress.
 *
 * Completing still requires the explicit [CompleteGoal] use case: reaching 100 only sets the
 * number. Dropping below 100 on a completed goal reopens it, clearing `completedAt`.
 */
class UpdateGoalProgress(
    private val repository: GoalRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(id: String, progress: Int): Goal {
        val existing = repository.find(id)
        requireNotNull(existing) { "Goal not found: $id" }
        require(existing.status != GoalStatus.ARCHIVED) { "Archived goals cannot be updated." }
        val updated = GoalRules.applyProgress(existing, progress, now())
        repository.save(updated)
        return updated
    }
}

/** Explicitly completes a goal, recording `completedAt` and forcing progress to 100. */
class CompleteGoal(
    private val repository: GoalRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(id: String): Goal {
        val existing = repository.find(id)
        requireNotNull(existing) { "Goal not found: $id" }
        require(existing.status != GoalStatus.ARCHIVED) { "Archived goals cannot be completed." }
        val completed = GoalRules.markCompleted(existing, now())
        repository.save(completed)
        return completed
    }
}

/** Soft-archives a goal. All data, including progress and completion timestamps, is preserved. */
class ArchiveGoal(
    private val repository: GoalRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(id: String): Goal {
        val existing = repository.find(id)
        requireNotNull(existing) { "Goal not found: $id" }
        require(existing.status != GoalStatus.ARCHIVED) { "Goal is already archived." }
        val timestamp = now()
        repository.archive(id, timestamp)
        return existing.copy(status = GoalStatus.ARCHIVED, archivedAt = timestamp, updatedAt = timestamp)
    }
}

/** Observes non-archived goals. */
class ObserveGoals(
    private val repository: GoalRepository,
) {
    operator fun invoke(): Flow<List<Goal>> = repository.observe()
}

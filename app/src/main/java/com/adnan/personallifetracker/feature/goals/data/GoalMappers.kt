package com.adnan.personallifetracker.feature.goals.data

import com.adnan.personallifetracker.feature.goals.data.local.GoalEntity
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus

internal fun Goal.toEntity() = GoalEntity(
    id = id,
    title = title.trim(),
    notes = notes?.trim()?.ifBlank { null },
    progress = progress.coerceIn(0, 100),
    status = status.name,
    targetDate = targetDate?.trim()?.ifBlank { null },
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt,
    archivedAt = archivedAt,
)

internal fun GoalEntity.toDomain() = Goal(
    id = id,
    title = title,
    notes = notes,
    progress = progress.coerceIn(0, 100),
    // Unknown values fall back to ACTIVE rather than throwing, matching HabitEntity.frequency handling.
    status = runCatching { GoalStatus.valueOf(status) }.getOrDefault(GoalStatus.ACTIVE),
    targetDate = targetDate,
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt,
    archivedAt = archivedAt,
)

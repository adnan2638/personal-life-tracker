package com.adnan.personallifetracker.feature.habits.data

import com.adnan.personallifetracker.feature.habits.data.local.HabitEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitWithCompletions
import com.adnan.personallifetracker.feature.habits.domain.Habit

internal fun Habit.toEntity() = HabitEntity(
    id = id,
    name = name.trim(),
    notes = notes?.trim()?.ifBlank { null },
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt
)

internal fun HabitEntity.toDomain(completions: List<String> = emptyList()) = Habit(
    id = id,
    name = name,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    completions = completions
)

internal fun HabitWithCompletions.toDomain(): Habit {
    val completionDates = completions.map { it.date }.distinct().sortedDescending()
    return habit.toDomain(completions = completionDates)
}

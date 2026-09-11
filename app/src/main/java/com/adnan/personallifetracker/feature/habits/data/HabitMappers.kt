package com.adnan.personallifetracker.feature.habits.data

import com.adnan.personallifetracker.feature.habits.data.local.HabitEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitWithCompletions
import com.adnan.personallifetracker.feature.habits.domain.Habit

import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency

internal fun Habit.toEntity() = HabitEntity(
    id = id,
    name = name.trim(),
    notes = notes?.trim()?.ifBlank { null },
    frequency = frequency.name,
    targetPerWeek = targetPerWeek,
    expectedTime = expectedTime?.trim()?.ifBlank { null },
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
)

internal fun HabitEntity.toDomain(completions: List<String> = emptyList()) = Habit(
    id = id,
    name = name,
    notes = notes,
    frequency = runCatching { HabitFrequency.valueOf(frequency) }.getOrDefault(HabitFrequency.WEEKLY),
    targetPerWeek = targetPerWeek,
    expectedTime = expectedTime,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    completions = completions,
)

internal fun HabitWithCompletions.toDomain(): Habit {
    val completionDates = completions.map { it.date }.distinct().sortedDescending()
    return habit.toDomain(completions = completionDates)
}

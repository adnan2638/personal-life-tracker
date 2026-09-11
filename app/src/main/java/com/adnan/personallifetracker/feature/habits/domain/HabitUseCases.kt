package com.adnan.personallifetracker.feature.habits.domain

import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class CreateHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(command: CreateHabitCommand): Habit {
        require(command.name.isNotBlank()) { "Habit name cannot be blank." }
        require(command.targetPerWeek in 1..7) { "Weekly target must be between 1 and 7." }
        val formattedTime = command.expectedTime?.trim()?.ifBlank { null }
        if (formattedTime != null) {
            require(runCatching { LocalTime.parse(formattedTime) }.isSuccess) {
                "Invalid expected time format (use HH:mm)."
            }
        }

        val currentTime = now()
        val habit = Habit(
            id = UUID.randomUUID().toString(),
            name = command.name.trim(),
            notes = command.notes?.trim()?.ifBlank { null },
            frequency = command.frequency,
            targetPerWeek = command.targetPerWeek,
            expectedTime = formattedTime,
            reminderEnabled = command.reminderEnabled,
            createdAt = currentTime,
            updatedAt = currentTime,
            archivedAt = null,
            completions = emptyList(),
        )
        repository.save(habit)
        return habit
    }

    suspend operator fun invoke(
        name: String,
        notes: String? = null,
        frequency: HabitFrequency = HabitFrequency.WEEKLY,
        targetPerWeek: Int = 7,
        expectedTime: String? = null,
        reminderEnabled: Boolean = false,
    ): Habit = invoke(
        CreateHabitCommand(
            name = name,
            notes = notes,
            frequency = frequency,
            targetPerWeek = targetPerWeek,
            expectedTime = expectedTime,
            reminderEnabled = reminderEnabled,
        )
    )
}

class UpdateHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(command: UpdateHabitCommand): Habit {
        require(command.name.isNotBlank()) { "Habit name cannot be blank." }
        require(command.targetPerWeek in 1..7) { "Weekly target must be between 1 and 7." }
        val formattedTime = command.expectedTime?.trim()?.ifBlank { null }
        if (formattedTime != null) {
            require(runCatching { LocalTime.parse(formattedTime) }.isSuccess) {
                "Invalid expected time format (use HH:mm)."
            }
        }

        val existing = repository.find(command.id)
        requireNotNull(existing) { "Habit not found: ${command.id}" }
        require(existing.archivedAt == null) { "Cannot update an archived habit." }

        val updated = existing.copy(
            name = command.name.trim(),
            notes = command.notes?.trim()?.ifBlank { null },
            frequency = command.frequency,
            targetPerWeek = command.targetPerWeek,
            expectedTime = formattedTime,
            reminderEnabled = command.reminderEnabled,
            updatedAt = now(),
        )
        repository.save(updated)
        return updated
    }

    suspend operator fun invoke(
        id: String,
        name: String,
        notes: String? = null,
        frequency: HabitFrequency = HabitFrequency.WEEKLY,
        targetPerWeek: Int = 7,
        expectedTime: String? = null,
        reminderEnabled: Boolean = false,
    ): Habit = invoke(
        UpdateHabitCommand(
            id = id,
            name = name,
            notes = notes,
            frequency = frequency,
            targetPerWeek = targetPerWeek,
            expectedTime = expectedTime,
            reminderEnabled = reminderEnabled,
        )
    )

    suspend operator fun invoke(habit: Habit, name: String, notes: String? = null): Habit {
        return invoke(
            UpdateHabitCommand(
                id = habit.id,
                name = name,
                notes = notes,
                frequency = habit.frequency,
                targetPerWeek = habit.targetPerWeek,
                expectedTime = habit.expectedTime,
                reminderEnabled = habit.reminderEnabled,
            )
        )
    }
}

class GetHabitUseCase(
    private val repository: HabitRepository,
) {
    suspend operator fun invoke(id: String): Habit? = repository.find(id)
}

class ArchiveHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(id: String) {
        val existing = repository.find(id)
        requireNotNull(existing) { "Habit not found: $id" }
        repository.archive(id, now())
    }
}

class ObserveActiveHabits(
    private val repository: HabitRepository,
) {
    operator fun invoke(): Flow<List<Habit>> = repository.observe()
}

class CompleteHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        id: String,
        date: String = java.time.LocalDate.now().toString(),
    ): Boolean {
        val existing = repository.find(id)
        requireNotNull(existing) { "Habit not found: $id" }
        require(existing.archivedAt == null) { "Cannot complete an archived habit." }
        return repository.complete(id, date, now())
    }
}

class UndoHabitCompletion(
    private val repository: HabitRepository,
) {
    suspend operator fun invoke(
        id: String,
        date: String = java.time.LocalDate.now().toString(),
    ) {
        val existing = repository.find(id)
        requireNotNull(existing) { "Habit not found: $id" }
        repository.undo(id, date)
    }
}



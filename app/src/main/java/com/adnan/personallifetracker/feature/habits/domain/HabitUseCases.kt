package com.adnan.personallifetracker.feature.habits.domain
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class CreateHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(name: String, notes: String? = null): Habit {
        require(name.isNotBlank()) { "Habit name cannot be blank." }
        val currentTime = now()
        val habit = Habit(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            notes = notes?.trim()?.ifBlank { null },
            createdAt = currentTime,
            updatedAt = currentTime,
            archivedAt = null,
            completions = emptyList(),
        )
        repository.save(habit)
        return habit
    }
}

class UpdateHabit(
    private val repository: HabitRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(id: String, name: String, notes: String? = null): Habit {
        require(name.isNotBlank()) { "Habit name cannot be blank." }
        val existing = repository.find(id)
        requireNotNull(existing) { "Habit not found: $id" }
        require(existing.archivedAt == null) { "Cannot update an archived habit." }
        val updated = existing.copy(
            name = name.trim(),
            notes = notes?.trim()?.ifBlank { null },
            updatedAt = now(),
        )
        repository.save(updated)
        return updated
    }

    suspend operator fun invoke(habit: Habit, name: String, notes: String? = null): Habit {
        return invoke(habit.id, name, notes)
    }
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


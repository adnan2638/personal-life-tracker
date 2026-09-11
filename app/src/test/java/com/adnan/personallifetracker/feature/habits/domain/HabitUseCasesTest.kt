package com.adnan.personallifetracker.feature.habits.domain

import com.adnan.personallifetracker.feature.habits.data.local.HabitCompletionEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitWithCompletions
import com.adnan.personallifetracker.feature.habits.data.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class HabitUseCasesTest {
    private val repository = InMemoryHabitRepository()

    @Test
    fun creates_valid_habit() = runTest {
        val habit = CreateHabit(repository, now = { 1000L })("Read Qur'an", "1 juz daily")
        assertEquals("Read Qur'an", habit.name)
        assertEquals("1 juz daily", habit.notes)
        assertEquals(1000L, habit.createdAt)
        assertEquals(1000L, habit.updatedAt)
        assertNull(habit.archivedAt)
        assertTrue(habit.completions.isEmpty())
        assertEquals(0, habit.currentStreak)
    }

    @Test
    fun rejects_blank_name() = runTest {
        assertIllegalArgument {
            CreateHabit(repository)("   ")
        }
    }

    @Test
    fun completing_habit_records_date() = runTest {
        val habit = CreateHabit(repository, now = { 1000L })("Workout")
        val success = CompleteHabit(repository, now = { 2000L })(habit.id, "2026-09-11")
        assertTrue(success)

        val updated = repository.find(habit.id)
        assertNotNull(updated)
        assertTrue(updated!!.isCompletedOn(LocalDate.parse("2026-09-11")))
        assertEquals(listOf("2026-09-11"), updated.completions)
    }

    @Test
    fun undo_completion_removes_record() = runTest {
        val habit = CreateHabit(repository)("Workout")
        CompleteHabit(repository)(habit.id, "2026-09-11")
        UndoHabitCompletion(repository)(habit.id, "2026-09-11")

        val updated = repository.find(habit.id)
        assertNotNull(updated)
        assertFalse(updated!!.isCompletedOn(LocalDate.parse("2026-09-11")))
        assertTrue(updated.completions.isEmpty())
    }

    @Test
    fun duplicate_completion_prevention() = runTest {
        val habit = CreateHabit(repository)("Workout")
        val first = CompleteHabit(repository)(habit.id, "2026-09-11")
        assertTrue(first)

        val second = CompleteHabit(repository)(habit.id, "2026-09-11")
        assertFalse(second)

        val updated = repository.find(habit.id)
        assertEquals(1, updated?.completions?.size)
    }

    @Test
    fun archive_behavior_preserves_record_and_rejects_mutations() = runTest {
        val habit = CreateHabit(repository, now = { 1000L })("Workout")
        ArchiveHabit(repository, now = { 3000L })(habit.id)

        val archived = repository.find(habit.id)
        assertNotNull(archived)
        assertEquals(3000L, archived!!.archivedAt)

        assertIllegalArgument {
            CompleteHabit(repository)(habit.id, "2026-09-11")
        }
        assertIllegalArgument {
            UpdateHabit(repository)(habit.id, "New Name")
        }
    }

    @Test
    fun update_habit_updates_fields_and_validates() = runTest {
        val habit = CreateHabit(repository, now = { 1000L })("Workout", "Old notes")
        val updated = UpdateHabit(repository, now = { 4000L })(habit.id, "Gym Workout", "New notes")

        assertEquals("Gym Workout", updated.name)
        assertEquals("New notes", updated.notes)
        assertEquals(1000L, updated.createdAt)
        assertEquals(4000L, updated.updatedAt)

        assertIllegalArgument {
            UpdateHabit(repository)(habit.id, "   ")
        }
    }

    @Test
    fun streak_calculation_from_completion_dates() {
        val refDate = LocalDate.parse("2026-09-11")

        // 1. Completed today, yesterday, and day before -> streak of 3
        val habit3 = Habit(
            id = "1", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf("2026-09-11", "2026-09-10", "2026-09-09")
        )
        assertEquals(3, habit3.calculateStreak(refDate))

        // 2. Today not yet completed, but yesterday and day before completed -> streak of 2
        val habit2 = Habit(
            id = "2", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf("2026-09-10", "2026-09-09")
        )
        assertEquals(2, habit2.calculateStreak(refDate))

        // 3. Neither today nor yesterday completed -> streak is 0
        val habit0 = Habit(
            id = "3", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf("2026-09-09")
        )
        assertEquals(0, habit0.calculateStreak(refDate))

        // 4. Empty completions -> streak is 0
        val habitEmpty = Habit(id = "4", name = "Test", createdAt = 0, updatedAt = 0, completions = emptyList())
        assertEquals(0, habitEmpty.calculateStreak(refDate))

        // 5. Gap in consecutive days -> streak counts only current continuous sequence
        val habitGap = Habit(
            id = "5", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf("2026-09-11", "2026-09-10", "2026-09-08")
        )
        assertEquals(2, habitGap.calculateStreak(refDate))
    }

    @Test
    fun today_completion_state() {
        val today = LocalDate.now().toString()
        val completedHabit = Habit(
            id = "1", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf(today)
        )
        assertTrue(completedHabit.isCompletedToday)

        val uncompletedHabit = Habit(
            id = "2", name = "Test", createdAt = 0, updatedAt = 0,
            completions = listOf("2020-01-01")
        )
        assertFalse(uncompletedHabit.isCompletedToday)
    }

    @Test
    fun persisted_completion_history_mapping() {
        val entity = HabitEntity(
            id = "h1",
            name = "Morning Walk",
            notes = "30 mins",
            createdAt = 100L,
            updatedAt = 200L,
            archivedAt = null
        )
        val completionEntities = listOf(
            HabitCompletionEntity(habitId = "h1", date = "2026-09-09", completedAt = 1000L),
            HabitCompletionEntity(habitId = "h1", date = "2026-09-11", completedAt = 3000L),
            HabitCompletionEntity(habitId = "h1", date = "2026-09-10", completedAt = 2000L),
        )
        val withCompletions = HabitWithCompletions(
            habit = entity,
            completions = completionEntities
        )

        val domain = withCompletions.toDomain()
        assertEquals("h1", domain.id)
        assertEquals("Morning Walk", domain.name)
        assertEquals("30 mins", domain.notes)
        // Check sorted descending
        assertEquals(listOf("2026-09-11", "2026-09-10", "2026-09-09"), domain.completions)
    }
}

private suspend fun assertIllegalArgument(block: suspend () -> Unit) {
    try {
        block()
        fail("Expected IllegalArgumentException")
    } catch (_: IllegalArgumentException) {
        // Expected
    }
}

private class InMemoryHabitRepository : HabitRepository {
    private val habits = linkedMapOf<String, Habit>()
    private val completionDates = linkedMapOf<String, MutableSet<String>>()
    private val state = MutableStateFlow<List<Habit>>(emptyList())

    override fun observe(): Flow<List<Habit>> = state

    override suspend fun find(id: String): Habit? {
        val h = habits[id] ?: return null
        return h.copy(completions = (completionDates[id] ?: emptySet()).toList().sortedDescending())
    }

    override suspend fun create(habit: Habit) = save(habit)

    override suspend fun update(habit: Habit) = save(habit)

    override suspend fun save(habit: Habit) {
        require(habit.name.isNotBlank()) { "Habit name is required." }
        habits[habit.id] = habit
        publish()
    }

    override suspend fun archive(id: String, archivedAt: Long) {
        habits[id]?.let {
            habits[id] = it.copy(archivedAt = archivedAt, updatedAt = archivedAt)
        }
        publish()
    }

    override suspend fun complete(id: String, date: String, completedAt: Long): Boolean {
        val h = habits[id] ?: throw IllegalArgumentException("Habit is missing or archived.")
        require(h.archivedAt == null) { "Cannot complete an archived habit." }
        val dates = completionDates.getOrPut(id) { mutableSetOf() }
        val added = dates.add(date)
        publish()
        return added
    }

    override suspend fun undo(id: String, date: String) {
        val h = habits[id] ?: throw IllegalArgumentException("Habit is missing or archived.")
        require(h.archivedAt == null) { "Cannot undo an archived habit." }
        completionDates[id]?.remove(date)
        publish()
    }

    private fun publish() {
        state.value = habits.values
            .filter { it.archivedAt == null }
            .map { h ->
                h.copy(completions = (completionDates[h.id] ?: emptySet()).toList().sortedDescending())
            }
    }
}

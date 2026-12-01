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
        val habit = CreateHabit(repository, now = { 1000L })(
            CreateHabitCommand(
                name = "Workout",
                notes = "4 days a week",
                frequency = HabitFrequency.WEEKLY,
                targetPerWeek = 4,
                expectedTime = "18:00",
                reminderEnabled = true,
            )
        )
        assertEquals("Workout", habit.name)
        assertEquals("4 days a week", habit.notes)
        assertEquals(HabitFrequency.WEEKLY, habit.frequency)
        assertEquals(4, habit.targetPerWeek)
        assertEquals("18:00", habit.expectedTime)
        assertEquals("6:00 PM", habit.formattedExpectedTime())
        assertTrue(habit.reminderEnabled)
        assertEquals(1000L, habit.createdAt)
        assertEquals(1000L, habit.updatedAt)
        assertNull(habit.archivedAt)
        assertTrue(habit.completions.isEmpty())
        assertEquals(0, habit.currentStreak)
    }

    @Test
    fun rejects_blank_name() = runTest {
        assertIllegalArgument {
            CreateHabit(repository)(CreateHabitCommand(name = "   "))
        }
    }

    @Test
    fun validates_weekly_target() = runTest {
        assertIllegalArgument {
            CreateHabit(repository)(CreateHabitCommand(name = "Test", targetPerWeek = 0))
        }
        assertIllegalArgument {
            CreateHabit(repository)(CreateHabitCommand(name = "Test", targetPerWeek = 8))
        }
    }

    @Test
    fun handles_expected_time() = runTest {
        val valid = CreateHabit(repository)(
            CreateHabitCommand(name = "ML Learning", expectedTime = "20:00")
        )
        assertEquals("20:00", valid.expectedTime)
        assertEquals("8:00 PM", valid.formattedExpectedTime())

        assertIllegalArgument {
            CreateHabit(repository)(
                CreateHabitCommand(name = "ML Learning", expectedTime = "invalid:time")
            )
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
        CompleteHabit(repository)(habit.id, "2026-09-11")
        ArchiveHabit(repository, now = { 3000L })(habit.id)

        val archived = repository.find(habit.id)
        assertNotNull(archived)
        assertEquals(3000L, archived!!.archivedAt)
        assertEquals(listOf("2026-09-11"), archived.completions) // history preserved!

        assertIllegalArgument {
            CompleteHabit(repository)(habit.id, "2026-09-12")
        }
        assertIllegalArgument {
            UpdateHabit(repository)(UpdateHabitCommand(id = habit.id, name = "New Name"))
        }
    }

    @Test
    fun edit_preserves_historical_completions() = runTest {
        val habit = CreateHabit(repository, now = { 1000L })("Workout", "Old notes")
        CompleteHabit(repository)(habit.id, "2026-09-10")
        CompleteHabit(repository)(habit.id, "2026-09-11")

        val updated = UpdateHabit(repository, now = { 4000L })(
            UpdateHabitCommand(
                id = habit.id,
                name = "Gym Workout",
                notes = "New notes",
                frequency = HabitFrequency.WEEKLY,
                targetPerWeek = 5,
                expectedTime = "19:00",
                reminderEnabled = true,
            )
        )

        assertEquals("Gym Workout", updated.name)
        assertEquals("New notes", updated.notes)
        assertEquals(5, updated.targetPerWeek)
        assertEquals("19:00", updated.expectedTime)
        assertTrue(updated.reminderEnabled)
        assertEquals(1000L, updated.createdAt)
        assertEquals(4000L, updated.updatedAt)

        val persisted = repository.find(habit.id)
        assertNotNull(persisted)
        assertEquals(listOf("2026-09-11", "2026-09-10"), persisted!!.completions)
    }

    @Test
    fun weekly_progress_and_target_achieved() {
        // 2026-09-11 is a Friday. Monday is 2026-09-07, Sunday is 2026-09-13.
        val refDate = LocalDate.parse("2026-09-11")

        val habit = Habit(
            id = "1",
            name = "Workout",
            frequency = HabitFrequency.WEEKLY,
            targetPerWeek = 4,
            createdAt = 0,
            updatedAt = 0,
            completions = listOf("2026-09-10", "2026-09-09", "2026-09-08") // 3 completions this week
        )

        assertEquals(3, habit.weeklyCompletions(refDate))
        assertFalse(habit.isTargetAchieved(refDate))
        assertEquals(1, habit.remainingThisWeek(refDate))
        assertEquals("3 / 4 this week · 1 remaining", habit.weeklyProgressDescription(refDate))

        // When 4th completion is added
        val achievedHabit = habit.copy(
            completions = listOf("2026-09-11", "2026-09-10", "2026-09-09", "2026-09-08")
        )
        assertEquals(4, achievedHabit.weeklyCompletions(refDate))
        assertTrue(achievedHabit.isTargetAchieved(refDate))
        assertEquals(0, achievedHabit.remainingThisWeek(refDate))
        assertEquals("4 / 4 this week · Target achieved", achievedHabit.weeklyProgressDescription(refDate))
    }

    @Test
    fun streak_calculation_daily_and_weekly() {
        val refDate = LocalDate.parse("2026-09-11") // Friday

        // Daily habit (target 7): consecutive days
        val dailyHabit = Habit(
            id = "1",
            name = "Qur'an Recitation",
            frequency = HabitFrequency.DAILY,
            targetPerWeek = 7,
            createdAt = 0,
            updatedAt = 0,
            completions = listOf("2026-09-11", "2026-09-10", "2026-09-09")
        )
        assertEquals(3, dailyHabit.calculateStreak(refDate))
        assertEquals("3 days", dailyHabit.streakDescription(refDate))

        // Weekly habit (target 4): consecutive weeks achieving target
        // Previous week: 2026-08-31 to 2026-09-06 (achieved with 4 workouts)
        // Current week: 2026-09-07 to 2026-09-13 (in progress: 3 workouts so far)
        val weeklyInProgress = Habit(
            id = "2",
            name = "Workout",
            frequency = HabitFrequency.WEEKLY,
            targetPerWeek = 4,
            createdAt = 0,
            updatedAt = 0,
            completions = listOf(
                // Current week (3)
                "2026-09-09", "2026-09-08", "2026-09-07",
                // Previous week (4)
                "2026-09-04", "2026-09-03", "2026-09-02", "2026-09-01"
            )
        )
        // Prior week was achieved, current week is in progress -> 1 week streak intact!
        assertEquals(1, weeklyInProgress.calculateStreak(refDate))
        assertEquals("1 week", weeklyInProgress.streakDescription(refDate))

        // User finishes 4th workout for current week on Friday 2026-09-11:
        val weeklyAchieved = weeklyInProgress.copy(
            completions = listOf("2026-09-11") + weeklyInProgress.completions
        )
        // Now current week (4) + previous week (4) -> streak jumps to 2!
        assertEquals(2, weeklyAchieved.calculateStreak(refDate))
        assertEquals("2 weeks", weeklyAchieved.streakDescription(refDate))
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
            frequency = "DAILY",
            targetPerWeek = 7,
            expectedTime = "07:00",
            reminderEnabled = true,
            createdAt = 100L,
            updatedAt = 200L,
            archivedAt = null,
        )
        val completionEntities = listOf(
            HabitCompletionEntity(habitId = "h1", date = "2026-09-09", completedAt = 1000L),
            HabitCompletionEntity(habitId = "h1", date = "2026-09-11", completedAt = 3000L),
            HabitCompletionEntity(habitId = "h1", date = "2026-09-10", completedAt = 2000L),
        )
        val withCompletions = HabitWithCompletions(
            habit = entity,
            completions = completionEntities,
        )

        val domain = withCompletions.toDomain()
        assertEquals("h1", domain.id)
        assertEquals("Morning Walk", domain.name)
        assertEquals("30 mins", domain.notes)
        assertEquals(HabitFrequency.DAILY, domain.frequency)
        assertEquals(7, domain.targetPerWeek)
        assertEquals("07:00", domain.expectedTime)
        assertEquals("7:00 AM", domain.formattedExpectedTime())
        assertTrue(domain.reminderEnabled)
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

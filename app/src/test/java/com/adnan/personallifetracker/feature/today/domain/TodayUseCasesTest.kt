package com.adnan.personallifetracker.feature.today.domain

import com.adnan.personallifetracker.feature.habits.domain.CompleteHabit
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.habits.domain.ObserveActiveHabits
import com.adnan.personallifetracker.feature.habits.domain.UndoHabitCompletion
import com.adnan.personallifetracker.feature.tasks.domain.model.CreateTaskCommand
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import com.adnan.personallifetracker.feature.tasks.domain.usecase.CompleteTaskUseCase
import com.adnan.personallifetracker.feature.tasks.domain.usecase.CreateTaskUseCase
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Phase 1 of the Today feature:
 *  - [ObserveTodayTasksUseCase]: filtering to today's tasks.
 *  - Combined today's tasks + active habits.
 *  - Task completion interaction.
 *  - Habit completion and undo interaction.
 *  - Empty state.
 */
class TodayUseCasesTest {

    private val taskRepo = InMemoryTaskRepository()
    private val habitRepo = InMemoryHabitRepository()

    // A fixed "today" so tests are deterministic regardless of when they run.
    private val today: LocalDate = LocalDate.parse("2026-09-11")
    private val todayStr: String = today.toString() // "2026-09-11"
    private val yesterday: String = today.minusDays(1).toString() // "2026-09-10"

    // ── ObserveTodayTasksUseCase ─────────────────────────────────────────────

    @Test
    fun filters_only_tasks_dated_today() = runTest {
        val useCase = ObserveTodayTasksUseCase(taskRepo, today = { today })

        // Task for today
        val todayTask = CreateTaskUseCase(taskRepo)(
            CreateTaskCommand(title = "Today Task", date = todayStr)
        )
        // Task for another day
        CreateTaskUseCase(taskRepo)(
            CreateTaskCommand(title = "Yesterday Task", date = yesterday)
        )

        val result = useCase().first()

        assertEquals(1, result.size)
        assertEquals(todayTask.id, result.first().id)
        assertEquals("Today Task", result.first().title)
    }

    @Test
    fun returns_empty_list_when_no_tasks_today() = runTest {
        val useCase = ObserveTodayTasksUseCase(taskRepo, today = { today })

        // Only add a task for a different day
        CreateTaskUseCase(taskRepo)(
            CreateTaskCommand(title = "Some other day", date = yesterday)
        )

        val result = useCase().first()
        assertTrue("Expected empty list for today", result.isEmpty())
    }

    @Test
    fun includes_multiple_tasks_when_all_dated_today() = runTest {
        val useCase = ObserveTodayTasksUseCase(taskRepo, today = { today })

        CreateTaskUseCase(taskRepo)(CreateTaskCommand(title = "Task A", date = todayStr))
        CreateTaskUseCase(taskRepo)(CreateTaskCommand(title = "Task B", date = todayStr))
        CreateTaskUseCase(taskRepo)(CreateTaskCommand(title = "Task C", date = todayStr))

        val result = useCase().first()
        assertEquals(3, result.size)
    }

    @Test
    fun excludes_archived_tasks() = runTest {
        val useCase = ObserveTodayTasksUseCase(taskRepo, today = { today })

        val task = CreateTaskUseCase(taskRepo)(
            CreateTaskCommand(title = "To archive", date = todayStr)
        )
        taskRepo.archive(task.id, System.currentTimeMillis())

        val result = useCase().first()
        assertTrue("Archived task should not appear", result.isEmpty())
    }

    // ── Active habits inclusion ──────────────────────────────────────────────

    @Test
    fun observe_active_habits_includes_all_active_habits() = runTest {
        val observeHabits = ObserveActiveHabits(habitRepo)

        habitRepo.save(buildHabit("h1", "Workout"))
        habitRepo.save(buildHabit("h2", "ML Learning"))

        val result = observeHabits().first()
        assertEquals(2, result.size)
        assertTrue(result.any { it.name == "Workout" })
        assertTrue(result.any { it.name == "ML Learning" })
    }

    @Test
    fun observe_active_habits_excludes_archived_habits() = runTest {
        val observeHabits = ObserveActiveHabits(habitRepo)

        habitRepo.save(buildHabit("h1", "Active Habit"))
        habitRepo.save(buildHabit("h2", "Archived Habit").copy(archivedAt = 999L))

        val result = observeHabits().first()
        assertEquals(1, result.size)
        assertEquals("Active Habit", result.first().name)
    }

    // ── Task completion interaction ──────────────────────────────────────────

    @Test
    fun completing_a_today_task_reflects_in_the_filtered_stream() = runTest {
        val observeToday = ObserveTodayTasksUseCase(taskRepo, today = { today })

        val task = CreateTaskUseCase(taskRepo)(
            CreateTaskCommand(title = "Study", date = todayStr)
        )

        // Confirm initially PLANNED
        val before = observeToday().first()
        assertEquals(TaskStatus.PLANNED, before.first().status)

        // Complete via use case (same path as TodayViewModel.completeTask)
        CompleteTaskUseCase(taskRepo)(task.id)

        val after = observeToday().first()
        assertEquals(TaskStatus.COMPLETED, after.first().status)
        assertNotNull(after.first().completedAt)
    }

    // ── Habit completion and undo interaction ────────────────────────────────

    @Test
    fun completing_a_habit_marks_it_done_for_today() = runTest {
        habitRepo.save(buildHabit("h1", "Qur'an Recitation"))

        val completed = CompleteHabit(habitRepo)(id = "h1", date = todayStr)
        assertTrue("Expected completion to succeed", completed)

        val habit = habitRepo.find("h1")
        assertNotNull(habit)
        assertTrue(habit!!.isCompletedOn(today))
    }

    @Test
    fun undoing_a_habit_removes_today_completion() = runTest {
        habitRepo.save(buildHabit("h1", "Workout"))

        CompleteHabit(habitRepo)(id = "h1", date = todayStr)
        UndoHabitCompletion(habitRepo)(id = "h1", date = todayStr)

        val habit = habitRepo.find("h1")
        assertNotNull(habit)
        assertFalse(habit!!.isCompletedOn(today))
    }

    @Test
    fun habit_completion_does_not_affect_other_habits() = runTest {
        habitRepo.save(buildHabit("h1", "Habit One"))
        habitRepo.save(buildHabit("h2", "Habit Two"))

        CompleteHabit(habitRepo)(id = "h1", date = todayStr)

        val habitOne = habitRepo.find("h1")
        val habitTwo = habitRepo.find("h2")
        assertTrue(habitOne!!.isCompletedOn(today))
        assertFalse(habitTwo!!.isCompletedOn(today))
    }

    // ── Empty state ──────────────────────────────────────────────────────────

    @Test
    fun empty_state_when_no_tasks_and_no_habits() = runTest {
        val todayTasks = ObserveTodayTasksUseCase(taskRepo, today = { today })().first()
        val activeHabits = ObserveActiveHabits(habitRepo)().first()

        assertTrue("No tasks expected", todayTasks.isEmpty())
        assertTrue("No habits expected", activeHabits.isEmpty())
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun buildHabit(
        id: String,
        name: String,
        completions: List<String> = emptyList(),
    ) = Habit(
        id = id,
        name = name,
        frequency = HabitFrequency.WEEKLY,
        targetPerWeek = 7,
        createdAt = 0L,
        updatedAt = 0L,
        completions = completions,
    )
}

// ── In-memory fakes (local to this test file) ────────────────────────────────

private class InMemoryTaskRepository : TaskRepository {
    private val tasks = linkedMapOf<String, Task>()
    private val state = MutableStateFlow<List<Task>>(emptyList())

    override fun observeActiveTasks(): Flow<List<Task>> = state
    override suspend fun findTask(id: String): Task? = tasks[id]
    override suspend fun create(task: Task) { tasks[task.id] = task; publish() }
    override suspend fun update(task: Task) { tasks[task.id] = task; publish() }
    override suspend fun archive(id: String, archivedAt: Long) {
        tasks[id]?.let { tasks[id] = it.copy(deletedAt = archivedAt, updatedAt = archivedAt) }
        publish()
    }
    override suspend fun isActiveCategory(id: String): Boolean = true
    private fun publish() { state.value = tasks.values.filter { it.deletedAt == null } }
}

private class InMemoryHabitRepository : HabitRepository {
    private val habits = linkedMapOf<String, Habit>()
    private val completionDates = linkedMapOf<String, MutableSet<String>>()
    private val state = MutableStateFlow<List<Habit>>(emptyList())

    override fun observe(): Flow<List<Habit>> = state

    override suspend fun find(id: String): Habit? {
        val h = habits[id] ?: return null
        return h.copy(
            completions = (completionDates[id] ?: emptySet()).toList().sortedDescending()
        )
    }

    override suspend fun save(habit: Habit) { habits[habit.id] = habit; publish() }
    override suspend fun create(habit: Habit) = save(habit)
    override suspend fun update(habit: Habit) = save(habit)

    override suspend fun archive(id: String, archivedAt: Long) {
        habits[id]?.let { habits[id] = it.copy(archivedAt = archivedAt, updatedAt = archivedAt) }
        publish()
    }

    override suspend fun complete(id: String, date: String, completedAt: Long): Boolean {
        val h = habits[id] ?: throw IllegalArgumentException("Habit not found: $id")
        require(h.archivedAt == null) { "Cannot complete an archived habit." }
        val dates = completionDates.getOrPut(id) { mutableSetOf() }
        val added = dates.add(date)
        publish()
        return added
    }

    override suspend fun undo(id: String, date: String) {
        val h = habits[id] ?: throw IllegalArgumentException("Habit not found: $id")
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

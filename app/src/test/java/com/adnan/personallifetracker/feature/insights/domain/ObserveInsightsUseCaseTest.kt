package com.adnan.personallifetracker.feature.insights.domain

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ObserveInsightsUseCaseTest {

    @Test
    fun refreshes_when_stored_data_or_selected_date_changes() = runTest {
        val tasks = FakeTaskRepository()
        val habits = FakeHabitRepository()
        val selectedDate = MutableStateFlow(LocalDate.parse("2026-09-11"))
        val useCase = ObserveInsightsUseCase(
            taskRepository = tasks,
            habitRepository = habits,
            nowMillis = { 0L },
            zoneId = ZoneOffset.UTC,
        )

        val empty = useCase(selectedDate).first()
        assertFalse(empty.hasAnyActivity)

        tasks.emit(
            listOf(
                Task(
                    id = "t1",
                    title = "Write",
                    notes = null,
                    categoryId = null,
                    date = "2026-09-11",
                    startAt = null,
                    deadlineAt = null,
                    priority = TaskPriority.MEDIUM,
                    estimatedDurationMinutes = null,
                    status = TaskStatus.COMPLETED,
                    completionTiming = null,
                    completedAt = null,
                    createdAt = 0L,
                    updatedAt = 0L,
                    deletedAt = null,
                ),
            ),
        )
        habits.emit(
            listOf(
                Habit(
                    id = "h1",
                    name = "Read",
                    frequency = HabitFrequency.DAILY,
                    targetPerWeek = 7,
                    createdAt = 0L,
                    updatedAt = 0L,
                    completions = listOf("2026-09-11"),
                ),
            ),
        )

        val friday = useCase(selectedDate).first()
        assertEquals(1, friday.tasksCompleted)
        assertEquals(1, friday.dailyHabitsCompleted)

        selectedDate.value = LocalDate.parse("2026-09-10")
        val thursday = useCase(selectedDate).first()
        assertEquals(0, thursday.tasksScheduled)
        assertEquals(0, thursday.dailyHabitsCompleted)
        assertEquals(1, thursday.dailyHabitsExpected)
    }
}

private class FakeTaskRepository : TaskRepository {
    private val flow = MutableStateFlow<List<Task>>(emptyList())
    fun emit(items: List<Task>) {
        flow.value = items
    }
    override fun observeActiveTasks(): Flow<List<Task>> = flow
    override suspend fun findTask(id: String): Task? = flow.value.firstOrNull { it.id == id }
    override suspend fun create(task: Task) = Unit
    override suspend fun update(task: Task) = Unit
    override suspend fun archive(id: String, archivedAt: Long) = Unit
    override suspend fun isActiveCategory(id: String): Boolean = true
}

private class FakeHabitRepository : HabitRepository {
    private val flow = MutableStateFlow<List<Habit>>(emptyList())
    fun emit(items: List<Habit>) {
        flow.value = items
    }
    override fun observe(): Flow<List<Habit>> = flow
    override suspend fun find(id: String): Habit? = flow.value.firstOrNull { it.id == id }
    override suspend fun save(habit: Habit) = Unit
    override suspend fun create(habit: Habit) = Unit
    override suspend fun update(habit: Habit) = Unit
    override suspend fun archive(id: String, archivedAt: Long) = Unit
    override suspend fun complete(id: String, date: String, completedAt: Long): Boolean = true
    override suspend fun undo(id: String, date: String) = Unit
}

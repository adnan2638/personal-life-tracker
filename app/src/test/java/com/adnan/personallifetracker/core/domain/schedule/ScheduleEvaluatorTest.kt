package com.adnan.personallifetracker.core.domain.schedule

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleEvaluatorTest {

    private val zone = ZoneOffset.UTC
    private val date: LocalDate = LocalDate.parse("2026-09-11")
    private val dateStr: String = date.toString()
    private val nowMillis: Long = millisAt("2026-09-11", 10, 0)

    @Test
    fun derives_task_states_deterministically() {
        val upcoming = buildTask(
            id = "t1",
            title = "Upcoming",
            deadlineAt = millisAt(dateStr, 15, 0),
        )
        val dueSoon = buildTask(
            id = "t2",
            title = "Due Soon",
            deadlineAt = millisAt(dateStr, 10, 45),
        )
        val overdue = buildTask(
            id = "t3",
            title = "Overdue",
            deadlineAt = millisAt(dateStr, 9, 0),
            status = TaskStatus.IN_PROGRESS,
        )
        val completedPastDeadline = buildTask(
            id = "t4",
            title = "Completed",
            deadlineAt = millisAt(dateStr, 8, 0),
            status = TaskStatus.COMPLETED,
            completionTiming = CompletionTiming.LATE,
            completedAt = millisAt(dateStr, 8, 30),
        )
        val partial = buildTask(
            id = "t5",
            title = "Partial",
            status = TaskStatus.PARTIAL,
        )
        val missed = buildTask(
            id = "t6",
            title = "Missed",
            deadlineAt = millisAt(dateStr, 7, 0),
            status = TaskStatus.MISSED,
        )

        val evalUpcoming = ScheduleEvaluator.evaluateTask(upcoming, nowMillis)
        assertEquals(DerivedItemState.UPCOMING, evalUpcoming.derivedState)
        assertFalse(evalUpcoming.isOverdue)
        assertFalse(evalUpcoming.isDueSoon)

        val evalDueSoon = ScheduleEvaluator.evaluateTask(dueSoon, nowMillis)
        assertEquals(DerivedItemState.DUE_SOON, evalDueSoon.derivedState)
        assertTrue(evalDueSoon.isDueSoon)
        assertFalse(evalDueSoon.isOverdue)

        val evalOverdue = ScheduleEvaluator.evaluateTask(overdue, nowMillis)
        assertEquals(DerivedItemState.OVERDUE, evalOverdue.derivedState)
        assertTrue(evalOverdue.isOverdue)

        val evalCompleted = ScheduleEvaluator.evaluateTask(completedPastDeadline, nowMillis)
        assertEquals(DerivedItemState.COMPLETED, evalCompleted.derivedState)
        assertTrue(evalCompleted.isCompleted)
        assertFalse(evalCompleted.isOverdue)
        assertEquals(CompletionTiming.LATE, evalCompleted.completionTiming)

        assertEquals(DerivedItemState.PARTIAL, ScheduleEvaluator.evaluateTask(partial, nowMillis).derivedState)
        val evalMissed = ScheduleEvaluator.evaluateTask(missed, nowMillis)
        assertEquals(DerivedItemState.MISSED, evalMissed.derivedState)
        assertFalse(evalMissed.isOverdue)
    }

    @Test
    fun derives_habit_states_and_streaks_deterministically() {
        val completedHabit = buildHabit(
            id = "h1",
            name = "Morning Study",
            expectedTime = "08:00",
            completions = listOf("2026-09-11", "2026-09-10"),
        )
        val dueSoonHabit = buildHabit(
            id = "h2",
            name = "Deep Work",
            expectedTime = "10:30",
        )
        val unscheduledHabit = buildHabit(
            id = "h3",
            name = "Workout",
            frequency = HabitFrequency.WEEKLY,
            targetPerWeek = 4,
            expectedTime = null,
        )

        val evalCompleted = ScheduleEvaluator.evaluateHabit(completedHabit, date, nowMillis, zone)
        assertEquals(DerivedItemState.COMPLETED, evalCompleted.derivedState)
        assertTrue(evalCompleted.isCompleted)
        assertEquals(2, evalCompleted.streakCount)

        val evalDueSoon = ScheduleEvaluator.evaluateHabit(dueSoonHabit, date, nowMillis, zone)
        assertEquals(DerivedItemState.DUE_SOON, evalDueSoon.derivedState)
        assertTrue(evalDueSoon.isDueSoon)
        assertFalse(evalDueSoon.isOverdue)

        val evalUnscheduled = ScheduleEvaluator.evaluateHabit(unscheduledHabit, date, nowMillis, zone)
        assertEquals(DerivedItemState.UPCOMING, evalUnscheduled.derivedState)
        assertEquals(null, evalUnscheduled.scheduledAtMillis)
    }

    @Test
    fun buildDailySchedule_filters_sorts_and_summarizes_accurately() {
        val tasks = listOf(
            buildTask(id = "t1", title = "Afternoon Task", startAt = millisAt(dateStr, 14, 0)),
            buildTask(id = "t2", title = "Morning Completed", startAt = millisAt(dateStr, 9, 0), status = TaskStatus.COMPLETED, completionTiming = CompletionTiming.ON_TIME, completedAt = millisAt(dateStr, 9, 15)),
            buildTask(id = "t3", title = "Other Day Task", date = "2026-09-12"),
            buildTask(id = "t4", title = "Archived Task", deletedAt = 123L),
        )
        val habits = listOf(
            buildHabit(id = "h1", name = "Noon Habit", expectedTime = "12:00", completions = listOf(dateStr)),
            buildHabit(id = "h2", name = "Evening Habit", expectedTime = null),
            buildHabit(id = "h3", name = "Archived Habit", archivedAt = 456L),
        )

        val snapshot = ScheduleEvaluator.buildDailySchedule(tasks, habits, date, nowMillis, zone)

        assertEquals(listOf("t2", "h1", "t1", "h2"), snapshot.items.map { it.id })
        assertEquals(2, snapshot.summary.totalTasks)
        assertEquals(1, snapshot.summary.completedTasks)
        assertEquals(2, snapshot.summary.totalHabits)
        assertEquals(1, snapshot.summary.completedHabits)
        assertEquals(4, snapshot.summary.totalItems)
        assertEquals(2, snapshot.summary.completedItems)
        assertEquals(0.5f, snapshot.summary.completionFraction, 0.0001f)
    }

    @Test
    fun buildDailySchedule_handles_empty_inputs() {
        val snapshot = ScheduleEvaluator.buildDailySchedule(emptyList(), emptyList(), date, nowMillis, zone)

        assertTrue(snapshot.items.isEmpty())
        assertEquals(0, snapshot.summary.totalItems)
        assertEquals(0f, snapshot.summary.completionFraction, 0.0001f)
    }

    @Test
    fun observeDailySchedule_combines_repositories_reactively() = runTest {
        val taskRepo = FakeTaskRepository()
        val habitRepo = FakeHabitRepository()
        val observe = ObserveDailyScheduleUseCase(
            taskRepository = taskRepo,
            habitRepository = habitRepo,
            today = { date },
            nowMillis = { nowMillis },
            zoneId = zone,
        )

        taskRepo.emit(listOf(buildTask(id = "t1", title = "Write tests", status = TaskStatus.COMPLETED, completionTiming = CompletionTiming.ON_TIME, completedAt = nowMillis)))
        habitRepo.emit(listOf(buildHabit(id = "h1", name = "Read")))

        val snapshot = observe().first()
        assertEquals(2, snapshot.summary.totalItems)
        assertEquals(1, snapshot.summary.completedItems)
        assertEquals(0.5f, snapshot.summary.completionFraction, 0.0001f)
    }

    private fun millisAt(dateIso: String, hour: Int, minute: Int): Long =
        LocalDateTime.of(LocalDate.parse(dateIso), java.time.LocalTime.of(hour, minute))
            .toInstant(zone)
            .toEpochMilli()

    private fun buildTask(
        id: String,
        title: String,
        date: String = dateStr,
        startAt: Long? = null,
        deadlineAt: Long? = null,
        status: TaskStatus = TaskStatus.PLANNED,
        completionTiming: CompletionTiming? = null,
        completedAt: Long? = null,
        deletedAt: Long? = null,
    ) = Task(
        id = id,
        title = title,
        notes = null,
        categoryId = null,
        date = date,
        startAt = startAt,
        deadlineAt = deadlineAt,
        priority = TaskPriority.MEDIUM,
        estimatedDurationMinutes = null,
        status = status,
        completionTiming = completionTiming,
        completedAt = completedAt,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = deletedAt,
    )

    private fun buildHabit(
        id: String,
        name: String,
        frequency: HabitFrequency = HabitFrequency.DAILY,
        targetPerWeek: Int = 7,
        expectedTime: String? = null,
        archivedAt: Long? = null,
        completions: List<String> = emptyList(),
    ) = Habit(
        id = id,
        name = name,
        frequency = frequency,
        targetPerWeek = targetPerWeek,
        expectedTime = expectedTime,
        createdAt = 0L,
        updatedAt = 0L,
        archivedAt = archivedAt,
        completions = completions,
    )
}

private class FakeTaskRepository : TaskRepository {
    private val flow = MutableStateFlow<List<Task>>(emptyList())
    fun emit(items: List<Task>) { flow.value = items }
    override fun observeActiveTasks(): Flow<List<Task>> = flow
    override suspend fun findTask(id: String): Task? = flow.value.firstOrNull { it.id == id }
    override suspend fun create(task: Task) {}
    override suspend fun update(task: Task) {}
    override suspend fun archive(id: String, archivedAt: Long) {}
    override suspend fun isActiveCategory(id: String): Boolean = true
}

private class FakeHabitRepository : HabitRepository {
    private val flow = MutableStateFlow<List<Habit>>(emptyList())
    fun emit(items: List<Habit>) { flow.value = items }
    override fun observe(): Flow<List<Habit>> = flow
    override suspend fun find(id: String): Habit? = flow.value.firstOrNull { it.id == id }
    override suspend fun save(habit: Habit) {}
    override suspend fun create(habit: Habit) {}
    override suspend fun update(habit: Habit) {}
    override suspend fun archive(id: String, archivedAt: Long) {}
    override suspend fun complete(id: String, date: String, completedAt: Long): Boolean = true
    override suspend fun undo(id: String, date: String) {}
}

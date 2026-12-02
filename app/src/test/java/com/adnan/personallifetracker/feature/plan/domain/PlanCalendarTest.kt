package com.adnan.personallifetracker.feature.plan.domain

import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCalendarTest {

    @Test
    fun weekDaysOrder_defaults_to_monday_first() {
        val order = PlanCalendar.weekDaysOrder()
        assertEquals(
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY,
            ),
            order,
        )
        assertEquals(7, PlanCalendar.weekdayHeaders(locale = Locale.US).size)
    }

    @Test
    fun monthGridCells_aligns_leading_and_trailing_cells_for_monday_first() {
        // November 2026 starts on Sunday -> 6 leading nulls when Monday is first day
        val nov2026 = PlanCalendar.monthGridCells(YearMonth.of(2026, 11))
        assertEquals(0, nov2026.size % 7)
        assertTrue(nov2026.take(6).all { it == null })
        assertEquals(LocalDate.of(2026, 11, 1), nov2026[6])
        assertEquals(LocalDate.of(2026, 11, 30), nov2026.filterNotNull().last())
        assertEquals(30, nov2026.filterNotNull().size)

        // June 2026 starts on Monday -> 0 leading nulls
        val jun2026 = PlanCalendar.monthGridCells(YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 6, 1), jun2026.first())
        assertEquals(30, jun2026.filterNotNull().size)
        assertNull(jun2026.last())
    }

    @Test
    fun taskDensityByDate_counts_only_active_tasks() {
        val tasks = listOf(
            buildTask("1", "A", "2026-11-30"),
            buildTask("2", "B", "2026-11-30"),
            buildTask("3", "C", "2026-11-29"),
            buildTask("4", "Archived", "2026-11-30", deletedAt = 999L),
        )

        val density = PlanCalendar.taskDensityByDate(tasks)
        assertEquals(2, density["2026-11-30"])
        assertEquals(1, density["2026-11-29"])
        assertNull(density["2026-11-28"])
    }

    @Test
    fun tasksForDate_partitions_scheduled_chronologically_and_unscheduled_any_time() {
        val pastDate = LocalDate.of(2026, 9, 10)
        val tasks = listOf(
            buildTask("1", "Afternoon", "2026-09-10", startAt = millis("2026-09-10", 14, 0)),
            buildTask("2", "Morning", "2026-09-10", startAt = millis("2026-09-10", 9, 0)),
            buildTask("3", "Deadline Only", "2026-09-10", deadlineAt = millis("2026-09-10", 11, 30)),
            buildTask("4", "Low Any Time", "2026-09-10", priority = TaskPriority.LOW),
            buildTask("5", "High Any Time", "2026-09-10", priority = TaskPriority.HIGH),
            buildTask("6", "Other Day", "2026-09-11", startAt = millis("2026-09-11", 8, 0)),
        )

        val partition = PlanCalendar.tasksForDate(tasks, pastDate)
        assertEquals(listOf("2", "3", "1"), partition.scheduled.map { it.id })
        assertEquals(listOf("5", "4"), partition.anyTime.map { it.id })
        assertEquals(5, partition.totalCount)
    }

    private fun millis(dateIso: String, hour: Int, minute: Int): Long =
        LocalDateTime.of(LocalDate.parse(dateIso), java.time.LocalTime.of(hour, minute))
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

    private fun buildTask(
        id: String,
        title: String,
        date: String,
        startAt: Long? = null,
        deadlineAt: Long? = null,
        priority: TaskPriority = TaskPriority.MEDIUM,
        deletedAt: Long? = null,
    ) = Task(
        id = id,
        title = title,
        notes = null,
        categoryId = null,
        date = date,
        startAt = startAt,
        deadlineAt = deadlineAt,
        priority = priority,
        estimatedDurationMinutes = null,
        status = TaskStatus.PLANNED,
        completionTiming = null,
        completedAt = null,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = deletedAt,
    )
}

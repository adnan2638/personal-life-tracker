package com.adnan.personallifetracker.feature.plan.domain

import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure, deterministic calendar and daily-task grouping utilities for the Plan screen.
 */
object PlanCalendar {

    /**
     * Returns the 7 days of the week in display order starting from [firstDayOfWeek]
     * (Monday by default).
     */
    fun weekDaysOrder(firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): List<DayOfWeek> =
        (0 until 7).map { offset ->
            DayOfWeek.of(((firstDayOfWeek.value - 1 + offset) % 7) + 1)
        }

    /**
     * Returns localized narrow weekday headers (e.g. "M", "T", "W", ...) matching [weekDaysOrder].
     */
    fun weekdayHeaders(
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
        locale: Locale = Locale.getDefault(),
    ): List<String> = weekDaysOrder(firstDayOfWeek).map {
        it.getDisplayName(TextStyle.NARROW, locale)
    }

    /**
     * Builds the month grid as a flat list of nullable [LocalDate] cells padded with nulls
     * at the start and end so every row has exactly 7 cells.
     */
    fun monthGridCells(
        yearMonth: YearMonth,
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): List<LocalDate?> {
        val firstOfMonth = yearMonth.atDay(1)
        val leadingEmpty = (firstOfMonth.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val daysInMonth = yearMonth.lengthOfMonth()

        val cells = ArrayList<LocalDate?>(leadingEmpty + daysInMonth + 7)
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(yearMonth.atDay(day))
        }
        val trailingEmpty = (7 - (cells.size % 7)) % 7
        repeat(trailingEmpty) { cells.add(null) }
        return cells
    }

    /**
     * Computes real active-task counts per ISO date ("YYYY-MM-DD") from persisted [tasks].
     */
    fun taskDensityByDate(tasks: List<Task>): Map<String, Int> =
        tasks.asSequence()
            .filter { it.deletedAt == null }
            .groupingBy { it.date }
            .eachCount()

    /**
     * Splits active tasks for [date] into chronologically ordered scheduled tasks
     * (those with a non-null start or deadline time) and unscheduled "Any time" tasks.
     */
    fun tasksForDate(tasks: List<Task>, date: LocalDate): DayTasksPartition {
        val dateStr = date.toString()
        val forDay = tasks.filter { it.deletedAt == null && it.date == dateStr }

        val scheduled = forDay
            .filter { it.startAt != null || it.deadlineAt != null }
            .sortedWith(
                compareBy<Task> { it.startAt ?: it.deadlineAt }
                    .then(compareByDescending { it.priority })
                    .thenBy { it.title },
            )

        val anyTime = forDay
            .filter { it.startAt == null && it.deadlineAt == null }
            .sortedWith(
                compareByDescending<Task> { it.priority }
                    .thenBy { it.title },
            )

        return DayTasksPartition(
            scheduled = scheduled,
            anyTime = anyTime,
        )
    }
}

data class DayTasksPartition(
    val scheduled: List<Task>,
    val anyTime: List<Task>,
) {
    val totalCount: Int get() = scheduled.size + anyTime.size
}

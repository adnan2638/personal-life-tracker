package com.adnan.personallifetracker.feature.insights.domain

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsAnalyticsTest {

    private val zone = ZoneOffset.UTC
    private val friday = LocalDate.parse("2026-09-11")
    private val nowMillis = millisAt("2026-09-11", 12, 0)

    @Test
    fun no_data_has_no_rates_and_no_streaks() {
        val report = InsightsAnalytics.build(
            tasks = emptyList(),
            habits = emptyList(),
            date = friday,
            nowMillis = nowMillis,
            zoneId = zone,
        )

        assertFalse(report.hasAnyActivity)
        assertEquals(0, report.tasksScheduled)
        assertEquals(0, report.tasksCompleted)
        assertEquals(0, report.tasksPending)
        assertEquals(0, report.tasksOverdue)
        assertEquals(0, report.dailyHabitsExpected)
        assertNull(report.dailyHabitCompletionRate)
        assertNull(report.week.taskCompletionRate)
        assertNull(report.week.habitConsistency)
        assertTrue(report.habitProgress.isEmpty())
        assertTrue(report.streaks.isEmpty())
        assertEquals(LocalDate.parse("2026-09-07"), report.week.start)
        assertEquals(LocalDate.parse("2026-09-13"), report.week.end)
        assertEquals(7, report.week.days.size)
        assertTrue(report.week.days.all { it.combinedCompletionRate == null })
    }

    @Test
    fun partial_completion_is_open_and_not_completed() {
        val report = InsightsAnalytics.build(
            tasks = listOf(
                task("done", status = TaskStatus.COMPLETED),
                task("partial", status = TaskStatus.PARTIAL),
                task("planned"),
            ),
            habits = listOf(
                dailyHabit("h1", completions = listOf(friday.toString())),
                dailyHabit("h2"),
            ),
            date = friday,
            nowMillis = nowMillis,
            zoneId = zone,
        )

        assertEquals(3, report.tasksScheduled)
        assertEquals(1, report.tasksCompleted)
        assertEquals(2, report.tasksPending)
        assertEquals(1, report.tasksPartial)
        assertEquals(0, report.tasksOverdue)
        assertEquals(2, report.dailyHabitsExpected)
        assertEquals(1, report.dailyHabitsCompleted)
        assertEquals(0.5f, report.dailyHabitCompletionRate!!, 0.0001f)
        assertEquals("50%", InsightsAnalytics.formatPercent(report.dailyHabitCompletionRate))
    }

    @Test
    fun full_completion_reports_complete_rates_and_no_overdue() {
        val report = InsightsAnalytics.build(
            tasks = listOf(
                task("a", status = TaskStatus.COMPLETED, deadlineAt = millisAt("2026-09-11", 8, 0)),
                task("b", status = TaskStatus.COMPLETED),
            ),
            habits = listOf(
                dailyHabit("h1", completions = listOf("2026-09-11", "2026-09-10", "2026-09-09")),
            ),
            date = friday,
            nowMillis = nowMillis,
            zoneId = zone,
        )

        assertEquals(2, report.tasksCompleted)
        assertEquals(0, report.tasksPending)
        assertEquals(0, report.tasksOverdue)
        assertEquals(1f, report.dailyHabitCompletionRate!!, 0.0001f)
        assertEquals(3, report.streaks.single().count)
        assertEquals("3 days", report.streaks.single().description)
    }

    @Test
    fun different_dates_use_only_that_dates_records() {
        val tasks = listOf(
            task("friday", date = "2026-09-11", status = TaskStatus.COMPLETED),
            task("saturday", date = "2026-09-12"),
        )
        val habits = listOf(
            dailyHabit("h1", completions = listOf("2026-09-11")),
        )

        val fridayReport = InsightsAnalytics.build(tasks, habits, friday, nowMillis, zone)
        val saturdayReport = InsightsAnalytics.build(
            tasks,
            habits,
            friday.plusDays(1),
            nowMillis,
            zone,
        )

        assertEquals(1, fridayReport.tasksCompleted)
        assertEquals(1, fridayReport.dailyHabitsCompleted)
        assertEquals(0, saturdayReport.tasksCompleted)
        assertEquals(1, saturdayReport.tasksPending)
        assertEquals(0, saturdayReport.dailyHabitsCompleted)
        assertEquals(0f, saturdayReport.dailyHabitCompletionRate!!, 0.0001f)
    }

    @Test
    fun weekly_aggregation_stays_inside_the_iso_week() {
        val tasks = listOf(
            task("previous-sunday", date = "2026-09-06", status = TaskStatus.COMPLETED),
            task("monday", date = "2026-09-07", status = TaskStatus.COMPLETED),
            task("friday", date = "2026-09-11"),
            task("next-monday", date = "2026-09-14", status = TaskStatus.COMPLETED),
        )
        val habits = listOf(
            Habit(
                id = "weekly",
                name = "Workout",
                frequency = HabitFrequency.WEEKLY,
                targetPerWeek = 4,
                createdAt = 0L,
                updatedAt = 0L,
                completions = listOf("2026-09-07", "2026-09-08", "2026-09-06"),
            ),
        )

        val report = InsightsAnalytics.build(tasks, habits, friday, nowMillis, zone)

        assertEquals(2, report.week.tasksScheduled)
        assertEquals(1, report.week.tasksCompleted)
        assertEquals(0.5f, report.week.taskCompletionRate!!, 0.0001f)
        assertEquals(2, report.week.habitCompletionsTowardTarget)
        assertEquals(4, report.week.habitTarget)
        assertEquals(0.5f, report.week.habitConsistency!!, 0.0001f)
        assertEquals("2 / 4 this week · 2 remaining", report.habitProgress.single().weeklyProgress)
        val monday = report.week.days.first()
        assertEquals(1, monday.tasksScheduled)
        assertEquals(1, monday.tasksCompleted)
        assertEquals(0, monday.dailyHabitsExpected)
        assertEquals(1f, monday.combinedCompletionRate!!, 0.0001f)
        assertNull(report.week.days[1].combinedCompletionRate)
        assertEquals(0, report.dailyHabitsExpected)
    }

    @Test
    fun historical_date_ignores_habits_created_later_and_uses_that_date_for_streaks() {
        val createdSaturday = LocalDate.parse("2026-09-12").atStartOfDay(zone).toInstant().toEpochMilli()
        val habits = listOf(
            dailyHabit(
                id = "existing",
                completions = listOf("2026-09-09", "2026-09-10", "2026-09-11"),
            ),
            Habit(
                id = "later",
                name = "Later",
                frequency = HabitFrequency.DAILY,
                targetPerWeek = 7,
                createdAt = createdSaturday,
                updatedAt = createdSaturday,
                completions = listOf("2026-09-12"),
            ),
        )

        val historical = InsightsAnalytics.build(emptyList(), habits, friday, nowMillis, zone)
        assertEquals(1, historical.dailyHabitsExpected)
        assertEquals(1, historical.dailyHabitsCompleted)
        assertEquals("3 days", historical.streaks.single().description)
        assertEquals("existing", historical.streaks.single().id)

        val farFuture = InsightsAnalytics.build(
            tasks = emptyList(),
            habits = habits,
            date = LocalDate.parse("2026-12-01"),
            nowMillis = millisAt("2026-12-01", 12, 0),
            zoneId = zone,
        )
        assertTrue(farFuture.streaks.isEmpty())
        assertEquals(0, farFuture.dailyHabitsCompleted)
        assertEquals(2, farFuture.dailyHabitsExpected)
    }

    @Test
    fun pending_overdue_and_missed_follow_stored_status_and_deadline() {
        val report = InsightsAnalytics.build(
            tasks = listOf(
                task("open", status = TaskStatus.PLANNED),
                task("started", status = TaskStatus.IN_PROGRESS, deadlineAt = millisAt("2026-09-11", 18, 0)),
                task("late", status = TaskStatus.IN_PROGRESS, deadlineAt = millisAt("2026-09-11", 9, 0)),
                task("missed", status = TaskStatus.MISSED, deadlineAt = millisAt("2026-09-11", 8, 0)),
                task("done-late", status = TaskStatus.COMPLETED, deadlineAt = millisAt("2026-09-11", 8, 0)),
                task("archived", deletedAt = nowMillis),
            ),
            habits = listOf(
                dailyHabit("archived", archivedAt = nowMillis, completions = listOf(friday.toString())),
            ),
            date = friday,
            nowMillis = nowMillis,
            zoneId = zone,
        )

        assertEquals(5, report.tasksScheduled)
        assertEquals(1, report.tasksCompleted)
        assertEquals(3, report.tasksPending)
        assertEquals(1, report.tasksMissed)
        assertEquals(1, report.tasksOverdue)
        assertEquals(0, report.dailyHabitsExpected)
        assertFalse(report.hasAnyHabits)
    }

    private fun millisAt(dateIso: String, hour: Int, minute: Int): Long =
        LocalDateTime.of(LocalDate.parse(dateIso), LocalTime.of(hour, minute))
            .toInstant(zone)
            .toEpochMilli()

    private fun task(
        id: String,
        date: String = friday.toString(),
        status: TaskStatus = TaskStatus.PLANNED,
        deadlineAt: Long? = null,
        deletedAt: Long? = null,
    ) = Task(
        id = id,
        title = id,
        notes = null,
        categoryId = null,
        date = date,
        startAt = null,
        deadlineAt = deadlineAt,
        priority = TaskPriority.MEDIUM,
        estimatedDurationMinutes = null,
        status = status,
        completionTiming = null,
        completedAt = null,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = deletedAt,
    )

    private fun dailyHabit(
        id: String,
        completions: List<String> = emptyList(),
        archivedAt: Long? = null,
    ) = Habit(
        id = id,
        name = id,
        frequency = HabitFrequency.DAILY,
        targetPerWeek = 7,
        createdAt = 0L,
        updatedAt = 0L,
        archivedAt = archivedAt,
        completions = completions,
    )
}

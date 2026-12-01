package com.adnan.personallifetracker.feature.habits.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitAnalyticsTest {

    private val zone = ZoneOffset.UTC
    private val wednesday = LocalDate.parse("2026-09-09") // ISO week: Mon 2026-09-07 .. Sun 2026-09-13

    @Test
    fun weeklyConsistency_computes_real_counts_and_caps_at_target() {
        val h1 = Habit(
            id = "h1",
            name = "Workout",
            frequency = HabitFrequency.WEEKLY,
            targetPerWeek = 3,
            createdAt = 0L,
            updatedAt = 0L,
            completions = listOf("2026-09-07", "2026-09-08", "2026-09-09"), // 3/3
        )
        val h2 = Habit(
            id = "h2",
            name = "Reading",
            frequency = HabitFrequency.DAILY,
            targetPerWeek = 7,
            createdAt = 0L,
            updatedAt = 0L,
            completions = listOf("2026-09-07"), // 1/7
        )

        val summary = HabitAnalytics.weeklyConsistency(listOf(h1, h2), wednesday)
        assertEquals(2, summary.activeCount)
        assertEquals(1, summary.completedTodayCount)
        assertEquals(4, summary.completedThisWeek)
        assertEquals(10, summary.targetThisWeek)
        assertEquals(0.4f, summary.consistencyFraction, 0.0001f)

        val empty = HabitAnalytics.weeklyConsistency(emptyList(), wednesday)
        assertEquals(0, empty.activeCount)
        assertEquals(0f, empty.consistencyFraction, 0.0001f)
    }

    @Test
    fun currentWeekDays_distinguishes_completed_missed_pending_and_future() {
        val createdOnMonday = LocalDate.parse("2026-09-07")
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val habit = Habit(
            id = "h1",
            name = "Study",
            frequency = HabitFrequency.DAILY,
            targetPerWeek = 7,
            createdAt = createdOnMonday,
            updatedAt = createdOnMonday,
            completions = listOf("2026-09-07"), // Monday completed; Tuesday missed; Wednesday pending; Thu-Sun future
        )

        val days = HabitAnalytics.currentWeekDays(habit, wednesday, zone)
        assertEquals(7, days.size)
        assertEquals(HabitDayStatus.COMPLETED, days[0].status)      // Mon
        assertEquals(HabitDayStatus.MISSED, days[1].status)         // Tue
        assertEquals(HabitDayStatus.TODAY_PENDING, days[2].status)  // Wed
        assertEquals(HabitDayStatus.FUTURE, days[3].status)         // Thu
        assertEquals(HabitDayStatus.FUTURE, days[6].status)         // Sun
    }

    @Test
    fun recentDayHistory_respects_creation_date_and_marks_missed_days() {
        val createdOnTuesday = LocalDate.parse("2026-09-08")
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val habit = Habit(
            id = "h1",
            name = "Practice",
            createdAt = createdOnTuesday,
            updatedAt = createdOnTuesday,
            completions = listOf("2026-09-09"),
        )

        val history = HabitAnalytics.recentDayHistory(habit, wednesday, days = 14, zoneId = zone)
        assertEquals(2, history.size)
        assertEquals(HabitDayStatus.COMPLETED, history[0].status) // Wed 2026-09-09
        assertEquals(HabitDayStatus.MISSED, history[1].status)    // Tue 2026-09-08
        assertTrue(history.none { it.date.isBefore(LocalDate.parse("2026-09-08")) })
    }
}

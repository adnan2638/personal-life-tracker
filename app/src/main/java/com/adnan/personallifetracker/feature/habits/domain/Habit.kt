package com.adnan.personallifetracker.feature.habits.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class Habit(
    val id: String,
    val name: String,
    val notes: String? = null,
    val frequency: HabitFrequency = HabitFrequency.WEEKLY,
    val targetPerWeek: Int = 7,
    val expectedTime: String? = null,
    val reminderEnabled: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
    val completions: List<String> = emptyList(),
) {
    val currentStreak: Int get() = calculateStreak(LocalDate.now())

    val isCompletedToday: Boolean get() = isCompletedOn(LocalDate.now())

    fun isCompletedOn(date: LocalDate): Boolean =
        completions.contains(date.toString())

    fun weeklyCompletions(referenceDate: LocalDate = LocalDate.now()): Int {
        val startOfWeek = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val endOfWeek = referenceDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        return completions.count { dateStr ->
            runCatching {
                val d = LocalDate.parse(dateStr)
                !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek)
            }.getOrDefault(false)
        }
    }

    fun isTargetAchieved(referenceDate: LocalDate = LocalDate.now()): Boolean =
        weeklyCompletions(referenceDate) >= targetPerWeek

    fun remainingThisWeek(referenceDate: LocalDate = LocalDate.now()): Int =
        (targetPerWeek - weeklyCompletions(referenceDate)).coerceAtLeast(0)

    fun formattedExpectedTime(): String? {
        if (expectedTime.isNullOrBlank()) return null
        return runCatching {
            val time = LocalTime.parse(expectedTime)
            time.format(DateTimeFormatter.ofPattern("h:mm a"))
        }.getOrNull() ?: expectedTime
    }

    fun streakDescription(referenceDate: LocalDate = LocalDate.now()): String {
        val count = calculateStreak(referenceDate)
        val unit = if (frequency == HabitFrequency.DAILY || targetPerWeek >= 7) {
            if (count == 1) "day" else "days"
        } else {
            if (count == 1) "week" else "weeks"
        }
        return "$count $unit"
    }

    fun weeklyProgressDescription(referenceDate: LocalDate = LocalDate.now()): String {
        val completed = weeklyCompletions(referenceDate)
        return if (completed >= targetPerWeek) {
            "$completed / $targetPerWeek this week · Target achieved"
        } else {
            val remaining = targetPerWeek - completed
            val remainingText = if (remaining == 1) "1 remaining" else "$remaining remaining"
            "$completed / $targetPerWeek this week · $remainingText"
        }
    }

    fun calculateStreak(referenceDate: LocalDate = LocalDate.now()): Int {
        if (completions.isEmpty()) return 0

        if (frequency == HabitFrequency.DAILY || targetPerWeek >= 7) {
            val completionSet = completions.toSet()
            var d = if (completionSet.contains(referenceDate.toString())) {
                referenceDate
            } else {
                referenceDate.minusDays(1)
            }

            var streak = 0
            while (completionSet.contains(d.toString())) {
                streak++
                d = d.minusDays(1)
            }
            return streak
        } else {
            val dates = completions.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (dates.isEmpty()) return 0

            val currentWeekMonday = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val currentWeekCompletions = dates.count { d ->
                val end = currentWeekMonday.plusDays(6)
                !d.isBefore(currentWeekMonday) && !d.isAfter(end)
            }

            var streak = 0
            if (currentWeekCompletions >= targetPerWeek) {
                streak++
            }

            var checkMonday = currentWeekMonday.minusWeeks(1)
            while (true) {
                val end = checkMonday.plusDays(6)
                val countInWeek = dates.count { d -> !d.isBefore(checkMonday) && !d.isAfter(end) }
                if (countInWeek >= targetPerWeek) {
                    streak++
                    checkMonday = checkMonday.minusWeeks(1)
                } else {
                    break
                }
            }
            return streak
        }
    }
}



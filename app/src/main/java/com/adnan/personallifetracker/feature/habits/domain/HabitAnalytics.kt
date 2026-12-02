package com.adnan.personallifetracker.feature.habits.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class HabitDayStatus {
    COMPLETED,
    TODAY_PENDING,
    MISSED,
    FUTURE,
    BEFORE_CREATED,
}

data class HabitWeekDay(
    val date: LocalDate,
    val status: HabitDayStatus,
)

data class WeeklyHabitSummary(
    val activeCount: Int,
    val completedTodayCount: Int,
    val completedThisWeek: Int,
    val targetThisWeek: Int,
    val consistencyFraction: Float,
)

/**
 * Pure, deterministic helpers for Habit weekly consistency and day-level status.
 * Reuses [Habit.isCompletedOn] and [Habit.weeklyCompletions] without duplicating logic.
 */
object HabitAnalytics {

    fun weeklyConsistency(
        habits: List<Habit>,
        referenceDate: LocalDate = LocalDate.now(),
    ): WeeklyHabitSummary {
        if (habits.isEmpty()) {
            return WeeklyHabitSummary(
                activeCount = 0,
                completedTodayCount = 0,
                completedThisWeek = 0,
                targetThisWeek = 0,
                consistencyFraction = 0f,
            )
        }
        val completedToday = habits.count { it.isCompletedOn(referenceDate) }
        val completedCapped = habits.sumOf {
            it.weeklyCompletions(referenceDate).coerceAtMost(it.targetPerWeek)
        }
        val targetTotal = habits.sumOf { it.targetPerWeek }
        val fraction = if (targetTotal == 0) 0f else completedCapped.toFloat() / targetTotal.toFloat()

        return WeeklyHabitSummary(
            activeCount = habits.size,
            completedTodayCount = completedToday,
            completedThisWeek = completedCapped,
            targetThisWeek = targetTotal,
            consistencyFraction = fraction.coerceIn(0f, 1f),
        )
    }

    fun currentWeekDays(
        habit: Habit,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<HabitWeekDay> {
        val monday = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val createdDate = createdLocalDate(habit, zoneId)
        return (0L..6L).map { offset ->
            val day = monday.plusDays(offset)
            val status = dayStatus(habit, day, referenceDate, createdDate)
            HabitWeekDay(date = day, status = status)
        }
    }

    fun recentDayHistory(
        habit: Habit,
        referenceDate: LocalDate = LocalDate.now(),
        days: Int = 14,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<HabitWeekDay> {
        val createdDate = createdLocalDate(habit, zoneId)
        return (0 until days).mapNotNull { offset ->
            val day = referenceDate.minusDays(offset.toLong())
            if (createdDate != null && day.isBefore(createdDate) && !habit.isCompletedOn(day)) {
                null
            } else {
                HabitWeekDay(
                    date = day,
                    status = dayStatus(habit, day, referenceDate, createdDate),
                )
            }
        }
    }

    private fun dayStatus(
        habit: Habit,
        day: LocalDate,
        referenceDate: LocalDate,
        createdDate: LocalDate?,
    ): HabitDayStatus = when {
        habit.isCompletedOn(day) -> HabitDayStatus.COMPLETED
        day.isAfter(referenceDate) -> HabitDayStatus.FUTURE
        day == referenceDate -> HabitDayStatus.TODAY_PENDING
        createdDate != null && day.isBefore(createdDate) -> HabitDayStatus.BEFORE_CREATED
        else -> HabitDayStatus.MISSED
    }

    private fun createdLocalDate(habit: Habit, zoneId: ZoneId): LocalDate? =
        if (habit.createdAt <= 0L) {
            null
        } else {
            Instant.ofEpochMilli(habit.createdAt).atZone(zoneId).toLocalDate()
        }
}

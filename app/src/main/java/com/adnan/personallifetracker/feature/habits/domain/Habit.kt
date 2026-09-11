package com.adnan.personallifetracker.feature.habits.domain
import java.time.LocalDate

data class Habit(
    val id: String,
    val name: String,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long? = null,
    val completions: List<String> = emptyList()
) {
    val currentStreak: Int get() = calculateStreak(LocalDate.now())

    val isCompletedToday: Boolean get() = isCompletedOn(LocalDate.now())

    fun isCompletedOn(date: LocalDate): Boolean =
        completions.contains(date.toString())

    fun calculateStreak(referenceDate: LocalDate = LocalDate.now()): Int {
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
    }
}


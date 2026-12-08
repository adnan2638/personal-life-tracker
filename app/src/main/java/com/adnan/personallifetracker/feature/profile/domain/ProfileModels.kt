package com.adnan.personallifetracker.feature.profile.domain

import kotlinx.coroutines.flow.Flow

data class UserProfile(
    val name: String? = null,
) {
    val hasConfiguredName: Boolean get() = !name.isNullOrBlank()
}

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile>
    suspend fun getProfile(): UserProfile
    suspend fun saveName(name: String)
}

enum class DayPeriod {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT,
}

/**
 * Pure, deterministic local-time greeting formatter.
 */
object GreetingFormatter {

    fun periodForHour(hour: Int): DayPeriod = when (hour) {
        in 5..11 -> DayPeriod.MORNING
        in 12..16 -> DayPeriod.AFTERNOON
        in 17..20 -> DayPeriod.EVENING
        else -> DayPeriod.NIGHT
    }

    fun formatGreeting(hour: Int, name: String?): String {
        val base = when (periodForHour(hour)) {
            DayPeriod.MORNING -> "Good morning"
            DayPeriod.AFTERNOON -> "Good afternoon"
            DayPeriod.EVENING -> "Good evening"
            DayPeriod.NIGHT -> "Good night"
        }
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        return if (cleanName != null) "$base, $cleanName!" else "$base!"
    }
}

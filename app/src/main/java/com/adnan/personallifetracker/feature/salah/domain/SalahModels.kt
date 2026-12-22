package com.adnan.personallifetracker.feature.salah.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class SalahPrayer(val displayName: String) {
    FAJR("Fajr"),
    DHUHR("Dhuhr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Isha"),
}

data class SalahDayStatus(
    val date: LocalDate,
    val completedPrayers: Set<SalahPrayer>,
) {
    val completedCount: Int get() = completedPrayers.size
    val totalCount: Int get() = SalahPrayer.entries.size
}

data class SalahPeriodStats(
    val completedCount: Int,
    val totalPossibleCount: Int,
) {
    val percentage: Int
        get() = if (totalPossibleCount == 0) 0 else ((completedCount * 100f) / totalPossibleCount).toInt()
}

interface SalahRepository {
    fun observeDay(date: LocalDate): Flow<SalahDayStatus>
    fun observeRange(startDate: LocalDate, endDate: LocalDate): Flow<List<SalahDayStatus>>
    suspend fun setPrayerCompleted(date: LocalDate, prayer: SalahPrayer, completed: Boolean)
    fun observeRemindersEnabled(): Flow<Boolean>
    suspend fun setRemindersEnabled(enabled: Boolean)
}

object SalahAnalytics {
    fun computeStats(
        records: List<SalahDayStatus>,
        daysCount: Int,
    ): SalahPeriodStats {
        val completed = records.sumOf { it.completedCount }
        val total = (daysCount * SalahPrayer.entries.size).coerceAtLeast(0)
        return SalahPeriodStats(completedCount = completed, totalPossibleCount = total)
    }
}

package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DailySurahEntry(
    val date: LocalDate,
    val surah: SurahInfo,
    val isCompleted: Boolean,
    val completedAt: Long?,
)

data class DailyQuranPlan(
    val date: LocalDate,
    val entries: List<DailySurahEntry>,
) {
    val completedCount: Int get() = entries.count { it.isCompleted }
    val totalCount: Int get() = entries.size
    val isFullyCompleted: Boolean get() = entries.isNotEmpty() && completedCount == totalCount
}

data class QuranCompletionRecord(
    val date: String,
    val surahNumber: Int,
    val completedAt: Long,
)

/**
 * Pure, deterministic rolling 3-Surah sequence generator starting from Surah 31.
 *
 * Day 0: 31, 32, 33
 * Day 1: 32, 33, 34
 * ...
 * Rollover after 114: 112, 113, 114 -> 113, 114, 1 -> 114, 1, 2 -> 1, 2, 3
 */
object QuranSequenceGenerator {

    const val INITIAL_SURAH_NUMBER = 31
    const val TOTAL_SURAHS = 114
    const val DAILY_SURAH_COUNT = 3

    fun surahNumbersForDayOffset(dayOffset: Long): List<Int> {
        val safeOffset = dayOffset.coerceAtLeast(0L)
        val startZeroBased = ((INITIAL_SURAH_NUMBER - 1) + safeOffset) % TOTAL_SURAHS
        return (0 until DAILY_SURAH_COUNT).map { step ->
            (((startZeroBased + step) % TOTAL_SURAHS).toInt()) + 1
        }
    }

    fun surahNumbersForDate(startDate: LocalDate, targetDate: LocalDate): List<Int> {
        val offset = ChronoUnit.DAYS.between(startDate, targetDate).coerceAtLeast(0L)
        return surahNumbersForDayOffset(offset)
    }

    fun buildPlanForDate(
        startDate: LocalDate,
        targetDate: LocalDate,
        completions: List<QuranCompletionRecord>,
    ): DailyQuranPlan {
        val dateStr = targetDate.toString()
        val completedForDate = completions
            .filter { it.date == dateStr }
            .associateBy { it.surahNumber }

        val entries = surahNumbersForDate(startDate, targetDate).map { number ->
            val record = completedForDate[number]
            DailySurahEntry(
                date = targetDate,
                surah = SurahCatalog.byNumber(number),
                isCompleted = record != null,
                completedAt = record?.completedAt,
            )
        }

        return DailyQuranPlan(
            date = targetDate,
            entries = entries,
        )
    }
}

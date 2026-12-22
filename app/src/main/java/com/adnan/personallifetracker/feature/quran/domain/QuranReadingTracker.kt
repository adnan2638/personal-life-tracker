package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate

data class QuranReadingState(
    val startSurah: Int = 1,
    val startAyah: Int = 1,
    val dailyAyahTarget: Int = 10,
    val currentSurah: Int = 1,
    val currentAyah: Int = 1,
    val totalAyahsRead: Int = 0,
    val updatedAt: Long = 0L,
)

data class QuranReadingLog(
    val id: String,
    val date: String,
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int,
    val ayahCount: Int,
    val completedAt: Long,
)

data class QuranReadingStats(
    val todayAyahs: Int,
    val weeklyAyahs: Int,
    val monthlyAyahs: Int,
    val totalSessions: Int,
)

/**
 * Content-based Quran reading progression engine.
 * Never skips unread portions when a calendar day is missed: the next session always
 * continues from (currentSurah, currentAyah).
 */
object QuranProgressionEngine {

    fun clampAyah(surahNumber: Int, ayah: Int): Int {
        val maxAyah = SurahCatalog.byNumber(surahNumber).ayahCount
        return ayah.coerceIn(1, maxAyah)
    }

    /**
     * Computes the end Ayah for a reading session starting at [startAyah] in [surahNumber]
     * for [ayahsToRead] Ayahs, capped at the end of that Surah so each log entry belongs cleanly
     * to one Surah. Returns (endAyah, nextSurah, nextAyah).
     */
    fun advanceWithinOrNextSurah(
        surahNumber: Int,
        startAyah: Int,
        ayahsToRead: Int,
    ): Triple<Int, Int, Int> {
        val surah = SurahCatalog.byNumber(surahNumber)
        val clampedStart = startAyah.coerceIn(1, surah.ayahCount)
        val count = ayahsToRead.coerceAtLeast(1)
        val endAyah = (clampedStart + count - 1).coerceAtMost(surah.ayahCount)

        return if (endAyah < surah.ayahCount) {
            Triple(endAyah, surahNumber, endAyah + 1)
        } else {
            val nextSurah = if (surahNumber >= 114) 1 else surahNumber + 1
            Triple(endAyah, nextSurah, 1)
        }
    }

    fun computeStats(logs: List<QuranReadingLog>, referenceDate: LocalDate): QuranReadingStats {
        val todayStr = referenceDate.toString()
        val weekStart = referenceDate.minusDays(6).toString()
        val monthStart = referenceDate.minusDays(29).toString()

        return QuranReadingStats(
            todayAyahs = logs.filter { it.date == todayStr }.sumOf { it.ayahCount },
            weeklyAyahs = logs.filter { it.date >= weekStart && it.date <= todayStr }.sumOf { it.ayahCount },
            monthlyAyahs = logs.filter { it.date >= monthStart && it.date <= todayStr }.sumOf { it.ayahCount },
            totalSessions = logs.size,
        )
    }
}

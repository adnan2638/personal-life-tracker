package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranSequenceTest {

    @Test
    fun catalog_has_114_verified_surahs_in_order() {
        assertEquals(114, SurahCatalog.all.size)
        assertEquals(1, SurahCatalog.byNumber(1).number)
        assertEquals("Al-Fatihah", SurahCatalog.byNumber(1).englishName)
        assertEquals("Luqman", SurahCatalog.byNumber(31).englishName)
        assertEquals("An-Nas", SurahCatalog.byNumber(114).englishName)
    }

    @Test
    fun rolling_sequence_starts_at_31_and_rolls_over_after_114() {
        val start = LocalDate.of(2026, 12, 1)

        assertEquals(listOf(31, 32, 33), QuranSequenceGenerator.surahNumbersForDate(start, start))
        assertEquals(listOf(32, 33, 34), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(1)))
        assertEquals(listOf(33, 34, 35), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(2)))

        // Day offset 81 -> 31 + 81 = 112 -> [112, 113, 114]
        assertEquals(listOf(112, 113, 114), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(81)))
        assertEquals(listOf(113, 114, 1), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(82)))
        assertEquals(listOf(114, 1, 2), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(83)))
        assertEquals(listOf(1, 2, 3), QuranSequenceGenerator.surahNumbersForDate(start, start.plusDays(84)))
    }

    @Test
    fun completion_undo_and_historical_progress_persist_across_days() = runTest {
        val start = LocalDate.of(2026, 12, 1)
        val day2 = start.plusDays(1)
        val repo = InMemoryQuranRepository(start)

        // Complete Surah 31 on Day 1
        ToggleQuranSurahUseCase(repo) { 1000L }(start, 31, true)
        // Complete Surah 32 and undo Surah 33 on Day 2
        ToggleQuranSurahUseCase(repo) { 2000L }(day2, 32, true)
        ToggleQuranSurahUseCase(repo) { 2001L }(day2, 33, true)
        ToggleQuranSurahUseCase(repo) { 2002L }(day2, 33, false)

        val overview = ObserveQuranOverviewUseCase(repo, today = { day2 })(historyDays = 7).first()

        // Today (Day 2) has 32, 33, 34 with only 32 completed
        assertEquals(listOf(32, 33, 34), overview.todayPlan.entries.map { it.surah.number })
        assertTrue(overview.todayPlan.entries[0].isCompleted)
        assertFalse(overview.todayPlan.entries[1].isCompleted)
        assertFalse(overview.todayPlan.entries[2].isCompleted)

        // Tomorrow (Day 3) has 33, 34, 35
        assertEquals(listOf(33, 34, 35), overview.tomorrowPlan.entries.map { it.surah.number })

        // Historical Day 1 preserves Surah 31 completion
        assertEquals(1, overview.recentHistory.size)
        val histDay1 = overview.recentHistory.first()
        assertEquals(start, histDay1.date)
        assertEquals(1, histDay1.completedCount)
        assertTrue(histDay1.entries.first { it.surah.number == 31 }.isCompleted)
    }
}

private class InMemoryQuranRepository(start: LocalDate) : QuranRepository {
    private val startFlow = MutableStateFlow<LocalDate?>(start)
    private val completionsFlow = MutableStateFlow<List<QuranCompletionRecord>>(emptyList())

    override suspend fun ensureStartDate(today: LocalDate): LocalDate = startFlow.value ?: today
    override fun observeStartDate(): Flow<LocalDate?> = startFlow
    override fun observeAllCompletions(): Flow<List<QuranCompletionRecord>> = completionsFlow

    override suspend fun markSurahCompleted(date: LocalDate, surahNumber: Int, completedAt: Long) {
        val dateStr = date.toString()
        val updated = completionsFlow.value
            .filterNot { it.date == dateStr && it.surahNumber == surahNumber } +
            QuranCompletionRecord(dateStr, surahNumber, completedAt)
        completionsFlow.value = updated
    }

    override suspend fun undoSurahCompletion(date: LocalDate, surahNumber: Int) {
        val dateStr = date.toString()
        completionsFlow.value = completionsFlow.value
            .filterNot { it.date == dateStr && it.surahNumber == surahNumber }
    }
}

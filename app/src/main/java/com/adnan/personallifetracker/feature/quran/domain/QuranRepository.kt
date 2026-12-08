package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface QuranRepository {
    suspend fun ensureStartDate(today: LocalDate = LocalDate.now()): LocalDate
    fun observeStartDate(): Flow<LocalDate?>
    fun observeAllCompletions(): Flow<List<QuranCompletionRecord>>
    suspend fun markSurahCompleted(date: LocalDate, surahNumber: Int, completedAt: Long)
    suspend fun undoSurahCompletion(date: LocalDate, surahNumber: Int)
}

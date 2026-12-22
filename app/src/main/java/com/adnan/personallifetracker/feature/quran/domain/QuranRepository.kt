package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface QuranRepository {
    suspend fun ensureStartDate(today: LocalDate = LocalDate.now()): LocalDate
    fun observeStartDate(): Flow<LocalDate?>
    fun observeAllCompletions(): Flow<List<QuranCompletionRecord>>
    suspend fun markSurahCompleted(date: LocalDate, surahNumber: Int, completedAt: Long)
    suspend fun undoSurahCompletion(date: LocalDate, surahNumber: Int)

    // Ayah-level customizable reading tracker
    fun observeReadingState(): Flow<QuranReadingState> = flowOf(QuranReadingState())
    suspend fun getReadingState(): QuranReadingState = QuranReadingState()
    suspend fun saveReadingState(state: QuranReadingState) {}
    fun observeReadingLogs(): Flow<List<QuranReadingLog>> = flowOf(emptyList())
    suspend fun recordReadingLog(log: QuranReadingLog) {}
}

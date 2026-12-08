package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class QuranOverview(
    val startDate: LocalDate,
    val todayPlan: DailyQuranPlan,
    val tomorrowPlan: DailyQuranPlan,
    val recentHistory: List<DailyQuranPlan>,
)

class ObserveQuranOverviewUseCase(
    private val repository: QuranRepository,
    private val today: () -> LocalDate = LocalDate::now,
) {
    operator fun invoke(historyDays: Int = 7): Flow<QuranOverview> = combine(
        repository.observeStartDate(),
        repository.observeAllCompletions(),
    ) { storedStart, completions ->
        val currentDay = today()
        val startDate = storedStart ?: currentDay
        val todayPlan = QuranSequenceGenerator.buildPlanForDate(startDate, currentDay, completions)
        val tomorrowPlan = QuranSequenceGenerator.buildPlanForDate(
            startDate,
            currentDay.plusDays(1),
            completions,
        )

        val history = (1L..historyDays.toLong()).mapNotNull { offset ->
            val pastDate = currentDay.minusDays(offset)
            if (pastDate.isBefore(startDate)) {
                null
            } else {
                QuranSequenceGenerator.buildPlanForDate(startDate, pastDate, completions)
            }
        }

        QuranOverview(
            startDate = startDate,
            todayPlan = todayPlan,
            tomorrowPlan = tomorrowPlan,
            recentHistory = history,
        )
    }
}

class ToggleQuranSurahUseCase(
    private val repository: QuranRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(date: LocalDate, surahNumber: Int, completed: Boolean) {
        if (completed) {
            repository.markSurahCompleted(date, surahNumber, nowMillis())
        } else {
            repository.undoSurahCompletion(date, surahNumber)
        }
    }
}

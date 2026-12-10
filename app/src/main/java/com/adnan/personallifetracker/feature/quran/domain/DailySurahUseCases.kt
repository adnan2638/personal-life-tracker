package com.adnan.personallifetracker.feature.quran.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Gated view of the Daily 3 Surah feature: the rolling sequence is only emitted while the
 * toggle is ON. When the feature is disabled (or a new user has not chosen yet) [overview] is
 * `null`, so no daily plan, no sequence, and nothing a reminder could be derived from is
 * produced — while the underlying Room history stays untouched.
 */
data class DailySurahState(
    val isEnabled: Boolean,
    val isUndecided: Boolean,
    val overview: QuranOverview?,
)

/**
 * The single gate between the stored preference and the Quran sequence. Every screen
 * (Today, Track, Quran detail) observes the sequence through this use case, so switching the
 * toggle OFF stops the sequence everywhere at once without duplicating gating logic.
 */
class ObserveDailySurahUseCase(
    private val preferences: DailySurahPreferencesRepository,
    private val observeOverview: ObserveQuranOverviewUseCase,
) {
    operator fun invoke(historyDays: Int = 7): Flow<DailySurahState> =
        combine(
            preferences.observeState(),
            observeOverview(historyDays),
        ) { preferenceState, overview ->
            val enabled = DailySurahPolicy.effectiveEnabled(preferenceState)
            DailySurahState(
                isEnabled = enabled,
                isUndecided = DailySurahPolicy.shouldPrompt(preferenceState),
                overview = if (enabled) overview else null,
            )
        }
}

package com.adnan.personallifetracker.feature.quran.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the gated Daily 3 Surah observer: enabled/disabled behavior, the new-user undecided
 * state, sequence emission when ON, and — crucially — that turning the toggle OFF stops the
 * sequence while preserving the rolling anchor and every reading-history record, so
 * re-enabling resumes exactly where the sequence left off.
 */
class ObserveDailySurahUseCaseTest {

    private val day1: LocalDate = LocalDate.of(2026, 1, 5)

    private fun useCase(
        preferences: DailySurahPreferencesRepository,
        repo: QuranRepository,
        today: LocalDate,
    ) = ObserveDailySurahUseCase(
        preferences = preferences,
        observeOverview = ObserveQuranOverviewUseCase(repo, today = { today }),
    )

    @Test
    fun disabled_feature_emits_no_sequence() = runTest {
        val prefs = FakeDailySurahPreferences()
        val repo = InMemoryGatedQuranRepository(day1)
        prefs.setEnabled(false)

        val state = useCase(prefs, repo, day1)().first()

        assertFalse(state.isEnabled)
        assertNull("no daily plan while OFF", state.overview)
    }

    @Test
    fun undecided_new_user_emits_no_sequence_until_they_choose() = runTest {
        val prefs = FakeDailySurahPreferences()
        val repo = InMemoryGatedQuranRepository(day1)
        prefs.setOnboardingPending(true)

        val state = useCase(prefs, repo, day1)().first()

        assertTrue(state.isUndecided)
        assertFalse(state.isEnabled)
        assertNull(state.overview)
    }

    @Test
    fun enabled_feature_emits_the_rolling_three_surah_sequence() = runTest {
        val prefs = FakeDailySurahPreferences()
        val repo = InMemoryGatedQuranRepository(day1)
        prefs.setEnabled(true)

        val state = useCase(prefs, repo, day1)().first()

        assertTrue(state.isEnabled)
        assertFalse(state.isUndecided)
        assertEquals(listOf(31, 32, 33), state.overview?.todayPlan?.entries?.map { it.surah.number })
    }

    @Test
    fun disabling_preserves_history_and_anchor_and_reenabling_resumes_the_same_sequence() = runTest {
        val prefs = FakeDailySurahPreferences()
        val repo = InMemoryGatedQuranRepository(day1)
        prefs.setEnabled(true)

        // Day 1: complete Surah 31 while the feature is ON.
        ToggleQuranSurahUseCase(repo) { 1000L }(day1, 31, true)
        val day2 = day1.plusDays(1)

        // Toggle OFF on day 2: the sequence stops, Room is untouched.
        prefs.setEnabled(false)
        val offState = useCase(prefs, repo, day2)().first()
        assertFalse(offState.isEnabled)
        assertNull(offState.overview)
        assertEquals("completions preserved while OFF", 1, repo.observeAllCompletions().first().size)
        assertEquals("rolling anchor preserved while OFF", day1, repo.observeStartDate().first())

        // Toggle back ON within the 7-day history window: day 1's plan is still reported
        // with its completion, proving the history survived the OFF period.
        prefs.setEnabled(true)
        val withinWindowDay = day1.plusDays(3)
        val resumedState = useCase(prefs, repo, withinWindowDay)().first()

        assertTrue(resumedState.isEnabled)
        val day1Plan = resumedState.overview!!.recentHistory.first { it.date == day1 }
        assertTrue(day1Plan.entries.first { it.surah.number == 31 }.isCompleted)

        // Much later: same anchor, same rolling logic. Day offset 84 wraps:
        // 31 + 84 = 115 -> [1, 2, 3], proving the anchor never reset.
        val laterDay = day1.plusDays(84)
        val onState = useCase(prefs, repo, laterDay)().first()

        assertTrue(onState.isEnabled)
        assertEquals(listOf(1, 2, 3), onState.overview?.todayPlan?.entries?.map { it.surah.number })
        assertEquals(day1, repo.observeStartDate().first())

        // recentHistory is only the trailing 7-day window, so day 1 (84 days back) is no
        // longer listed — but the completion itself is still preserved in storage.
        assertTrue(onState.overview!!.recentHistory.none { it.date == day1 })
        assertEquals("day 1 completion survives re-enable", 1, repo.observeAllCompletions().first().size)
    }

    @Test
    fun reminders_have_no_source_while_disabled_the_plan_is_never_produced() = runTest {
        // v0.5.0 ships no Quran-specific reminder; the gated overview is the only thing any
        // future reminder could derive from. While OFF it must stay empty.
        val prefs = FakeDailySurahPreferences()
        val repo = InMemoryGatedQuranRepository(day1)
        prefs.setEnabled(true)
        val on = useCase(prefs, repo, day1)().first()
        assertEquals(3, on.overview?.todayPlan?.totalCount)

        prefs.setEnabled(false)
        val off = useCase(prefs, repo, day1)().first()
        assertNull(off.overview)
        assertEquals(0, off.overview?.todayPlan?.totalCount ?: 0)
    }
}

private class FakeDailySurahPreferences : DailySurahPreferencesRepository {
    private val state = MutableStateFlow(DailySurahPreferenceState())

    override fun observeState(): Flow<DailySurahPreferenceState> = state
    override suspend fun getState(): DailySurahPreferenceState = state.value

    override suspend fun setEnabled(enabled: Boolean) {
        state.value = state.value.copy(enabled = enabled, onboardingPending = false)
    }

    override suspend fun setOnboardingPending(pending: Boolean) {
        state.value = state.value.copy(onboardingPending = pending)
    }
}

private class InMemoryGatedQuranRepository(start: LocalDate) : QuranRepository {
    private val startFlow = MutableStateFlow<LocalDate?>(start)
    private val completionsFlow = MutableStateFlow<List<QuranCompletionRecord>>(emptyList())

    override suspend fun ensureStartDate(today: LocalDate): LocalDate = startFlow.value ?: today
    override fun observeStartDate(): Flow<LocalDate?> = startFlow
    override fun observeAllCompletions(): Flow<List<QuranCompletionRecord>> = completionsFlow

    override suspend fun markSurahCompleted(date: LocalDate, surahNumber: Int, completedAt: Long) {
        val dateStr = date.toString()
        completionsFlow.value = completionsFlow.value
            .filterNot { it.date == dateStr && it.surahNumber == surahNumber } +
            QuranCompletionRecord(dateStr, surahNumber, completedAt)
    }

    override suspend fun undoSurahCompletion(date: LocalDate, surahNumber: Int) {
        val dateStr = date.toString()
        completionsFlow.value = completionsFlow.value
            .filterNot { it.date == dateStr && it.surahNumber == surahNumber }
    }
}

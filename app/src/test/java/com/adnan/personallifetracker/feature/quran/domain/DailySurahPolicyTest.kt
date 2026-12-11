package com.adnan.personallifetracker.feature.quran.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the Daily 3 Surah preference policy: existing users' default-enabled behavior,
 * the new-user Enable/Skip prompt, stored-choice precedence, and restart persistence of the
 * decision logic.
 */
class DailySurahPolicyTest {

    @Test
    fun existing_user_without_a_stored_choice_is_enabled_silently() {
        // Profile onboarding happened in an earlier release: no stored key, no pending marker.
        val state = DailySurahPreferenceState(enabled = null, onboardingPending = false)

        assertEquals(true, DailySurahPolicy.resolve(state))
        assertTrue(DailySurahPolicy.effectiveEnabled(state))
        assertFalse("existing users are never prompted", DailySurahPolicy.shouldPrompt(state))
    }

    @Test
    fun new_user_with_pending_onboarding_must_choose_enable_or_skip() {
        val state = DailySurahPreferenceState(enabled = null, onboardingPending = true)

        assertNull(DailySurahPolicy.resolve(state))
        assertFalse("sequence stays inactive until the choice is made", DailySurahPolicy.effectiveEnabled(state))
        assertTrue(DailySurahPolicy.shouldPrompt(state))
    }

    @Test
    fun enable_choice_persists_and_wins_over_leftover_pending_marker() {
        val state = DailySurahPreferenceState(enabled = true, onboardingPending = true)

        assertEquals(true, DailySurahPolicy.resolve(state))
        assertTrue(DailySurahPolicy.effectiveEnabled(state))
        assertFalse(DailySurahPolicy.shouldPrompt(state))
    }

    @Test
    fun skip_choice_disables_the_feature_and_is_not_reprompted() {
        val state = DailySurahPreferenceState(enabled = false, onboardingPending = false)

        assertEquals(false, DailySurahPolicy.resolve(state))
        assertFalse(DailySurahPolicy.effectiveEnabled(state))
        assertFalse(DailySurahPolicy.shouldPrompt(state))
    }

    @Test
    fun stored_disabled_choice_survives_a_simulated_restart() {
        // A restart re-reads the same stored value into a fresh policy state object.
        val before = DailySurahPreferenceState(enabled = false, onboardingPending = false)
        val afterRestart = DailySurahPreferenceState(
            enabled = before.enabled,
            onboardingPending = before.onboardingPending,
        )

        assertFalse(DailySurahPolicy.effectiveEnabled(afterRestart))
        assertFalse(DailySurahPolicy.shouldPrompt(afterRestart))
    }

    @Test
    fun undecided_new_user_is_treated_as_inactive_for_the_sequence() {
        val state = DailySurahPreferenceState(enabled = null, onboardingPending = true)

        // The gated observer must not emit a daily plan for an undecided user.
        assertFalse(DailySurahPolicy.effectiveEnabled(state))
    }
}

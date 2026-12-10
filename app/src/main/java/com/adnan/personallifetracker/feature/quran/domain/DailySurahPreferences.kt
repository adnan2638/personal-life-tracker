package com.adnan.personallifetracker.feature.quran.domain

import kotlinx.coroutines.flow.Flow

/**
 * Snapshot of the Daily 3 Surah (Quran Tilawat) user preference.
 *
 * [enabled] is `null` until a choice exists:
 *  - Existing users (profile onboarding completed in an earlier release) never get prompted;
 *    the policy below resolves their absent key to the previously agreed default: enabled.
 *  - Brand-new users get an explicit Enable / Skip choice during onboarding. [onboardingPending]
 *    marks a new user who still owes that choice; the marker is written before the profile name
 *    so a process death mid-onboarding can never silently skip the prompt on the next launch.
 *
 * The preference lives in the existing `app_preferences` DataStore: it survives restarts and
 * upgrades without a Room migration, and toggling it never touches the `quran_config` or
 * `quran_daily_completion` tables, so reading history and the rolling sequence anchor are
 * preserved while the feature is off.
 */
data class DailySurahPreferenceState(
    val enabled: Boolean? = null,
    val onboardingPending: Boolean = false,
)

interface DailySurahPreferencesRepository {
    fun observeState(): Flow<DailySurahPreferenceState>
    suspend fun getState(): DailySurahPreferenceState

    /** Persists the ON/OFF choice and clears any pending onboarding marker. */
    suspend fun setEnabled(enabled: Boolean)

    /** Marks that a brand-new user still owes the Enable / Skip choice. */
    suspend fun setOnboardingPending(pending: Boolean)
}

/**
 * Pure decision rules for the Daily 3 Surah toggle — the single source of truth used by the
 * onboarding prompt, the Settings switch, and every screen that gates the sequence.
 */
object DailySurahPolicy {

    /**
     * `null` means "prompt this new user for Enable / Skip"; otherwise the effective value.
     * A stored choice always wins over a leftover onboarding marker.
     */
    fun resolve(state: DailySurahPreferenceState): Boolean? = when {
        state.enabled != null -> state.enabled
        state.onboardingPending -> null
        // No choice and no pending marker: an existing user retaining the default-enabled
        // behavior agreed for this feature.
        else -> true
    }

    /** Whether the daily sequence and its screens are active right now. */
    fun effectiveEnabled(state: DailySurahPreferenceState): Boolean = resolve(state) == true

    /** Whether the Enable / Skip onboarding dialog must be shown. */
    fun shouldPrompt(state: DailySurahPreferenceState): Boolean = resolve(state) == null
}

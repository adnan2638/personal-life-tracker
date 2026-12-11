package com.adnan.personallifetracker.feature.quran.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPolicy
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailySurahSettingsUiState(
    val isEnabled: Boolean = true,
    val isUndecided: Boolean = false,
    val isLoaded: Boolean = false,
    val error: String? = null,
)

/**
 * Drives the Settings ON/OFF switch and the new-user Enable / Skip onboarding choice for the
 * Daily 3 Surah feature. Both entry points persist through the same repository, so the
 * preference is consistent everywhere and survives restarts.
 */
@HiltViewModel
class DailySurahSettingsViewModel @Inject constructor(
    private val preferences: DailySurahPreferencesRepository,
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<DailySurahSettingsUiState> = combine(
        preferences.observeState(),
        _error,
    ) { preferenceState, error ->
        DailySurahSettingsUiState(
            isEnabled = DailySurahPolicy.effectiveEnabled(preferenceState),
            isUndecided = DailySurahPolicy.shouldPrompt(preferenceState),
            isLoaded = true,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DailySurahSettingsUiState(),
    )

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { preferences.setEnabled(enabled) }
                .onFailure { _error.value = it.message }
        }
    }

    /**
     * Called when a brand-new user completes profile onboarding, BEFORE the profile name is
     * saved. Writing the marker first means a process death between the two writes still
     * re-prompts the Enable / Skip choice on the next launch instead of silently classifying
     * the user as an existing one.
     */
    fun markOnboardingPending() {
        viewModelScope.launch {
            runCatching { preferences.setOnboardingPending(true) }
                .onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }
}

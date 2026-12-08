package com.adnan.personallifetracker.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.profile.domain.ProfileRepository
import com.adnan.personallifetracker.feature.profile.domain.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: UserProfile = UserProfile(),
    val isLoaded: Boolean = false,
    val error: String? = null,
) {
    val shouldShowOnboarding: Boolean
        get() = isLoaded && !profile.hasConfiguredName
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<ProfileUiState> = combine(
        profileRepository.observeProfile(),
        _error,
    ) { profile, error ->
        ProfileUiState(
            profile = profile,
            isLoaded = true,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    fun saveName(name: String, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                profileRepository.saveName(name)
            }.onSuccess {
                _error.value = null
                onSaved?.invoke()
            }.onFailure { err ->
                _error.value = err.message
            }
        }
    }

    fun clearError() {
        _error.value = null
    }
}

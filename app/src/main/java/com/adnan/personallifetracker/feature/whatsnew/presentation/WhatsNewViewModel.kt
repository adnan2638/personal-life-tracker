package com.adnan.personallifetracker.feature.whatsnew.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.whatsnew.domain.DismissWhatsNewUseCase
import com.adnan.personallifetracker.feature.whatsnew.domain.EvaluateWhatsNewOnLaunchUseCase
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider
import com.adnan.personallifetracker.feature.whatsnew.domain.ReleaseNote
import com.adnan.personallifetracker.feature.whatsnew.domain.WhatsNewLaunchDecision
import com.adnan.personallifetracker.feature.whatsnew.domain.WhatsNewPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WhatsNewUiState(
    val releaseToShow: ReleaseNote? = null,
    val isEvaluated: Boolean = false,
)

/**
 * Activity/NavHost-scoped ViewModel that evaluates once per process/launch whether a new
 * app version should present What's New, and records dismissal in DataStore.
 */
@HiltViewModel
class WhatsNewViewModel @Inject constructor(
    preferencesRepository: WhatsNewPreferencesRepository,
    private val versionProvider: InstalledAppVersionProvider,
) : ViewModel() {

    private val evaluateWhatsNew = EvaluateWhatsNewOnLaunchUseCase(
        preferences = preferencesRepository,
        versionProvider = versionProvider,
    )
    private val dismissWhatsNew = DismissWhatsNewUseCase(preferencesRepository)

    private val _state = MutableStateFlow(WhatsNewUiState())
    val state: StateFlow<WhatsNewUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val decision = runCatching { evaluateWhatsNew() }
                .getOrDefault(WhatsNewLaunchDecision.DoNotShow)
            val note = (decision as? WhatsNewLaunchDecision.Show)?.releaseNote
            _state.value = WhatsNewUiState(
                releaseToShow = note,
                isEvaluated = true,
            )
        }
    }

    fun dismiss() {
        val currentNote = _state.value.releaseToShow
        val versionToRecord = currentNote?.versionName ?: versionProvider.versionName
        _state.value = _state.value.copy(releaseToShow = null)
        viewModelScope.launch {
            runCatching { dismissWhatsNew(versionToRecord) }
        }
    }
}

package com.adnan.personallifetracker.feature.wellbeing.presentation

import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.wellbeing.domain.DailyUsageSummary
import com.adnan.personallifetracker.feature.wellbeing.domain.UsagePermissionStatus
import com.adnan.personallifetracker.feature.wellbeing.domain.UsageStatsRepository
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WellbeingUiState(
    val snapshot: WellbeingSnapshot? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val selectedDaySummary: DailyUsageSummary?
        get() = snapshot?.weeklyOverview?.dailySummaries
            ?.firstOrNull { it.date == selectedDate }
            ?: snapshot?.todaySummary
}

@HiltViewModel
class WellbeingViewModel @Inject constructor(
    private val repository: UsageStatsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(WellbeingUiState())
    val state: StateFlow<WellbeingUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching {
                repository.loadSnapshot(LocalDate.now())
            }.onSuccess { snap ->
                _state.value = _state.value.copy(
                    snapshot = snap,
                    isLoading = false,
                    error = null,
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = err.message ?: "Unable to read usage statistics",
                )
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _state.value = _state.value.copy(selectedDate = date)
    }

    fun loadAppIcon(packageName: String): Drawable? =
        if (_state.value.snapshot?.permissionStatus == UsagePermissionStatus.GRANTED) {
            repository.loadAppIcon(packageName)
        } else {
            null
        }
}

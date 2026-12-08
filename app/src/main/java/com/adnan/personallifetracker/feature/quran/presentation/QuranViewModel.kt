package com.adnan.personallifetracker.feature.quran.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.quran.domain.ObserveQuranOverviewUseCase
import com.adnan.personallifetracker.feature.quran.domain.QuranOverview
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import com.adnan.personallifetracker.feature.quran.domain.ToggleQuranSurahUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QuranUiState(
    val overview: QuranOverview? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class QuranViewModel @Inject constructor(
    private val repository: QuranRepository,
) : ViewModel() {

    private val observeOverview = ObserveQuranOverviewUseCase(repository)
    private val toggleSurah = ToggleQuranSurahUseCase(repository)
    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<QuranUiState> = combine(
        observeOverview(),
        _error,
    ) { overview, error ->
        QuranUiState(
            overview = overview,
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuranUiState(),
    )

    init {
        viewModelScope.launch {
            runCatching { repository.ensureStartDate(LocalDate.now()) }
                .onFailure { _error.value = it.message }
        }
    }

    fun toggleCompletion(date: LocalDate, surahNumber: Int, completed: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.ensureStartDate(LocalDate.now())
                toggleSurah(date, surahNumber, completed)
            }.onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }
}

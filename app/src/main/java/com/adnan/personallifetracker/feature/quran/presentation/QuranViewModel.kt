package com.adnan.personallifetracker.feature.quran.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferencesRepository
import com.adnan.personallifetracker.feature.quran.domain.ObserveDailySurahUseCase
import com.adnan.personallifetracker.feature.quran.domain.ObserveQuranOverviewUseCase
import com.adnan.personallifetracker.feature.quran.domain.QuranOverview
import com.adnan.personallifetracker.feature.quran.domain.QuranProgressionEngine
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingLog
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingState
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingStats
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import com.adnan.personallifetracker.feature.quran.domain.ToggleQuranSurahUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QuranUiState(
    val isEnabled: Boolean = true,
    val overview: QuranOverview? = null,
    val readingState: QuranReadingState = QuranReadingState(),
    val readingLogs: List<QuranReadingLog> = emptyList(),
    val readingStats: QuranReadingStats = QuranReadingStats(0, 0, 0, 0),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class QuranViewModel @Inject constructor(
    private val repository: QuranRepository,
    dailySurahPreferences: DailySurahPreferencesRepository,
) : ViewModel() {

    private val observeDailySurah = ObserveDailySurahUseCase(
        preferences = dailySurahPreferences,
        observeOverview = ObserveQuranOverviewUseCase(repository),
    )
    private val toggleSurah = ToggleQuranSurahUseCase(repository)
    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<QuranUiState> = combine(
        observeDailySurah(),
        repository.observeReadingState(),
        repository.observeReadingLogs(),
        _error,
    ) { dailyState, readingState, logs, error ->
        QuranUiState(
            isEnabled = dailyState.isEnabled,
            overview = dailyState.overview,
            readingState = readingState,
            readingLogs = logs,
            readingStats = QuranProgressionEngine.computeStats(logs, LocalDate.now()),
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

    fun updateReadingConfiguration(
        startSurah: Int,
        startAyah: Int,
        dailyAyahTarget: Int,
        resetPositionToStart: Boolean,
    ) {
        viewModelScope.launch {
            runCatching {
                val clampedSurah = startSurah.coerceIn(1, 114)
                val clampedAyah = QuranProgressionEngine.clampAyah(clampedSurah, startAyah)
                val clampedTarget = dailyAyahTarget.coerceIn(1, 300)
                val current = repository.getReadingState()
                val updated = current.copy(
                    startSurah = clampedSurah,
                    startAyah = clampedAyah,
                    dailyAyahTarget = clampedTarget,
                    currentSurah = if (resetPositionToStart) clampedSurah else current.currentSurah,
                    currentAyah = if (resetPositionToStart) clampedAyah else current.currentAyah,
                    updatedAt = System.currentTimeMillis(),
                )
                repository.saveReadingState(updated)
            }.onFailure { _error.value = it.message }
        }
    }

    fun logReadingSession(ayahsRead: Int) {
        viewModelScope.launch {
            runCatching {
                val now = System.currentTimeMillis()
                val today = LocalDate.now().toString()
                val current = repository.getReadingState()
                val (endAyah, nextSurah, nextAyah) = QuranProgressionEngine.advanceWithinOrNextSurah(
                    surahNumber = current.currentSurah,
                    startAyah = current.currentAyah,
                    ayahsToRead = ayahsRead,
                )
                val actualRead = (endAyah - current.currentAyah + 1).coerceAtLeast(1)
                repository.recordReadingLog(
                    QuranReadingLog(
                        id = UUID.randomUUID().toString(),
                        date = today,
                        surahNumber = current.currentSurah,
                        startAyah = current.currentAyah,
                        endAyah = endAyah,
                        ayahCount = actualRead,
                        completedAt = now,
                    ),
                )
                repository.saveReadingState(
                    current.copy(
                        currentSurah = nextSurah,
                        currentAyah = nextAyah,
                        totalAyahsRead = current.totalAyahsRead + actualRead,
                        updatedAt = now,
                    ),
                )
            }.onFailure { _error.value = it.message }
        }
    }

    fun resetProgression() {
        viewModelScope.launch {
            runCatching {
                val current = repository.getReadingState()
                repository.saveReadingState(
                    current.copy(
                        currentSurah = current.startSurah,
                        currentAyah = current.startAyah,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }.onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }
}

package com.adnan.personallifetracker.feature.tafsir.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirEntry
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirPosition
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TafsirUiState(
    val position: TafsirPosition = TafsirPosition(),
    val entries: List<TafsirEntry> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class TafsirViewModel @Inject constructor(
    private val repository: TafsirRepository,
) : ViewModel() {

    val state: StateFlow<TafsirUiState> = combine(
        repository.observePosition(),
        repository.observeEntries(),
    ) { position, entries ->
        TafsirUiState(
            position = position,
            entries = entries,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TafsirUiState(),
    )

    fun logTafsir(surahNumber: Int, startAyah: Int, endAyah: Int, notes: String?) {
        viewModelScope.launch {
            repository.recordCompletion(
                date = LocalDate.now().toString(),
                surahNumber = surahNumber,
                startAyah = startAyah,
                endAyah = endAyah,
                notes = notes,
                nowMillis = System.currentTimeMillis(),
            )
        }
    }
}

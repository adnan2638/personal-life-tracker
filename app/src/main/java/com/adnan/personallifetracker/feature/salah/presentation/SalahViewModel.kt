package com.adnan.personallifetracker.feature.salah.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.salah.domain.SalahAnalytics
import com.adnan.personallifetracker.feature.salah.domain.SalahDayStatus
import com.adnan.personallifetracker.feature.salah.domain.SalahPeriodStats
import com.adnan.personallifetracker.feature.salah.domain.SalahPrayer
import com.adnan.personallifetracker.feature.salah.domain.SalahRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SalahUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val dayStatus: SalahDayStatus = SalahDayStatus(LocalDate.now(), emptySet()),
    val weeklyStats: SalahPeriodStats = SalahPeriodStats(0, 35),
    val monthlyStats: SalahPeriodStats = SalahPeriodStats(0, 150),
    val recentDays: List<SalahDayStatus> = emptyList(),
    val remindersEnabled: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class SalahViewModel @Inject constructor(
    private val repository: SalahRepository,
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val today = LocalDate.now()

    private val dayFlow = _selectedDate.flatMapLatest { date ->
        repository.observeDay(date)
    }

    val state: StateFlow<SalahUiState> = combine(
        _selectedDate,
        dayFlow,
        repository.observeRange(today.minusDays(29), today),
        repository.observeRemindersEnabled(),
    ) { selectedDate, dayStatus, monthRecords, remindersEnabled ->
        val weekStart = today.minusDays(6)
        val weekRecords = monthRecords.filter { !it.date.isBefore(weekStart) }
        SalahUiState(
            selectedDate = selectedDate,
            today = today,
            dayStatus = dayStatus,
            weeklyStats = SalahAnalytics.computeStats(weekRecords, 7),
            monthlyStats = SalahAnalytics.computeStats(monthRecords, 30),
            recentDays = monthRecords.take(7),
            remindersEnabled = remindersEnabled,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SalahUiState(),
    )

    fun shiftDate(days: Long) {
        val next = _selectedDate.value.plusDays(days)
        if (!next.isAfter(LocalDate.now())) {
            _selectedDate.value = next
        }
    }

    fun jumpToToday() {
        _selectedDate.value = LocalDate.now()
    }

    fun togglePrayer(prayer: SalahPrayer) {
        val date = _selectedDate.value
        val currentlyDone = prayer in state.value.dayStatus.completedPrayers
        viewModelScope.launch {
            repository.setPrayerCompleted(date, prayer, !currentlyDone)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setRemindersEnabled(enabled)
        }
    }
}

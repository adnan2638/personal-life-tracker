package com.adnan.personallifetracker.feature.insights.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.insights.domain.InsightsReport
import com.adnan.personallifetracker.feature.insights.domain.ObserveInsightsUseCase
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(
    val today: LocalDate = LocalDate.now(),
    val report: InsightsReport? = null,
    val isLoading: Boolean = true,
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    taskRepository: TaskRepository,
    habitRepository: HabitRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val observeInsights = ObserveInsightsUseCase(taskRepository, habitRepository)

    val state: StateFlow<InsightsUiState> = observeInsights(selectedDate)
        .map { report ->
            InsightsUiState(
                today = LocalDate.now(),
                report = report,
                isLoading = false,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = InsightsUiState(),
        )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun shiftDate(days: Long) {
        selectedDate.value = selectedDate.value.plusDays(days)
    }

    fun jumpToToday() {
        selectedDate.value = LocalDate.now()
    }
}

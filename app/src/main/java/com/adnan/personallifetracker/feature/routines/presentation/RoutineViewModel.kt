package com.adnan.personallifetracker.feature.routines.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.routines.domain.RoutineCategory
import com.adnan.personallifetracker.feature.routines.domain.RoutineHistoryDay
import com.adnan.personallifetracker.feature.routines.domain.RoutineItem
import com.adnan.personallifetracker.feature.routines.domain.RoutineRepository
import com.adnan.personallifetracker.feature.routines.domain.RoutineScheduleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RoutineUiState(
    val selectedDayOfWeek: DayOfWeek = LocalDate.now().dayOfWeek,
    val today: LocalDate = LocalDate.now(),
    val itemsForSelectedDay: List<RoutineItem> = emptyList(),
    val completedTodayIds: Set<String> = emptySet(),
    val historyDays: List<RoutineHistoryDay> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class RoutineViewModel @Inject constructor(
    private val repository: RoutineRepository,
) : ViewModel() {

    private val _selectedDay = MutableStateFlow(LocalDate.now().dayOfWeek)

    val state: StateFlow<RoutineUiState> = combine(
        _selectedDay,
        repository.observeActiveItems(),
        repository.observeAllCompletions(),
    ) { selectedDay, allItems, completions ->
        val today = LocalDate.now()
        val todayStr = today.toString()
        val itemsById = allItems.associateBy { it.id }

        val completedTodayIds = completions
            .filter { it.date == todayStr }
            .map { it.itemId }
            .toSet()

        val history = completions
            .groupBy { it.date }
            .entries
            .mapNotNull { (dateStr, list) ->
                val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return@mapNotNull null
                val names = list.mapNotNull { itemsById[it.itemId]?.name }.distinct()
                if (names.isEmpty()) null else RoutineHistoryDay(date, names)
            }
            .sortedByDescending { it.date }
            .take(14)

        RoutineUiState(
            selectedDayOfWeek = selectedDay,
            today = today,
            itemsForSelectedDay = RoutineScheduleHelper.itemsForDay(allItems, selectedDay),
            completedTodayIds = completedTodayIds,
            historyDays = history,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RoutineUiState(),
    )

    fun selectDay(dayOfWeek: DayOfWeek) {
        _selectedDay.value = dayOfWeek
    }

    fun saveItem(
        existingId: String?,
        name: String,
        category: RoutineCategory,
        sets: Int?,
        reps: Int?,
        weightKg: Double?,
    ) {
        val day = _selectedDay.value
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.saveItem(
                RoutineItem(
                    id = existingId ?: UUID.randomUUID().toString(),
                    dayOfWeek = day,
                    category = category,
                    name = name,
                    sets = sets,
                    reps = reps,
                    weightKg = weightKg,
                    sortOrder = state.value.itemsForSelectedDay.size,
                    createdAt = now,
                ),
            )
        }
    }

    fun removeItem(id: String) {
        viewModelScope.launch { repository.archiveItem(id) }
    }

    fun toggleCompletedToday(itemId: String) {
        val today = LocalDate.now()
        val done = itemId in state.value.completedTodayIds
        viewModelScope.launch {
            repository.setCompleted(today, itemId, !done)
        }
    }
}

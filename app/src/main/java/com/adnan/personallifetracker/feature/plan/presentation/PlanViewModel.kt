package com.adnan.personallifetracker.feature.plan.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.core.domain.schedule.DerivedItemState
import com.adnan.personallifetracker.core.domain.schedule.ScheduleEvaluator
import com.adnan.personallifetracker.feature.plan.domain.PlanCalendar
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskCategoryRepository
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import com.adnan.personallifetracker.feature.tasks.domain.usecase.CompleteTaskUseCase
import com.adnan.personallifetracker.feature.tasks.domain.usecase.ObserveTaskCategoriesUseCase
import com.adnan.personallifetracker.feature.tasks.domain.usecase.ObserveTasksUseCase
import com.adnan.personallifetracker.feature.tasks.domain.usecase.StartTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlanUiState(
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val displayedMonth: YearMonth = YearMonth.now(),
    val densityByDate: Map<String, Int> = emptyMap(),
    val scheduledTasks: List<Task> = emptyList(),
    val anyTimeTasks: List<Task> = emptyList(),
    val derivedStates: Map<String, DerivedItemState> = emptyMap(),
    val categoriesById: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class PlanViewModel @Inject constructor(
    taskRepository: TaskRepository,
    categoryRepository: TaskCategoryRepository,
) : ViewModel() {

    private val observeTasks = ObserveTasksUseCase(taskRepository)
    private val observeCategories = ObserveTaskCategoriesUseCase(categoryRepository)
    private val startTask = StartTaskUseCase(taskRepository)
    private val completeTask = CompleteTaskUseCase(taskRepository)

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _displayedMonth = MutableStateFlow(YearMonth.now())
    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<PlanUiState> = combine(
        observeTasks(),
        observeCategories(),
        _selectedDate,
        _displayedMonth,
        _error,
    ) { tasks, categories, selectedDate, displayedMonth, error ->
        val nowMillis = System.currentTimeMillis()
        val partition = PlanCalendar.tasksForDate(tasks, selectedDate)
        val allForDay = partition.scheduled + partition.anyTime
        val derivedStates = allForDay.associate { task ->
            task.id to ScheduleEvaluator.deriveTaskState(task, nowMillis)
        }

        PlanUiState(
            today = LocalDate.now(),
            selectedDate = selectedDate,
            displayedMonth = displayedMonth,
            densityByDate = PlanCalendar.taskDensityByDate(tasks),
            scheduledTasks = partition.scheduled,
            anyTimeTasks = partition.anyTime,
            derivedStates = derivedStates,
            categoriesById = categories.associate { it.id to it.name },
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _displayedMonth.value = YearMonth.from(date)
    }

    fun applyExternalDate(dateIso: String?) {
        if (dateIso.isNullOrBlank()) return
        runCatching { LocalDate.parse(dateIso) }.getOrNull()?.let { parsed ->
            selectDate(parsed)
        }
    }

    fun previousMonth() {
        _displayedMonth.value = _displayedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _displayedMonth.value = _displayedMonth.value.plusMonths(1)
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        _displayedMonth.value = YearMonth.from(today)
    }

    fun startTask(id: String) = action { startTask.invoke(id) }

    fun completeTask(id: String) = action { completeTask.invoke(id) }

    fun clearError() {
        _error.value = null
    }

    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onFailure { _error.value = it.message }
    }
}

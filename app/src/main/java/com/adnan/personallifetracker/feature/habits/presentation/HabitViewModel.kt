package com.adnan.personallifetracker.feature.habits.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.habits.domain.ArchiveHabit
import com.adnan.personallifetracker.feature.habits.domain.CompleteHabit
import com.adnan.personallifetracker.feature.habits.domain.CreateHabit
import com.adnan.personallifetracker.feature.habits.domain.CreateHabitCommand
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.habits.domain.ObserveActiveHabits
import com.adnan.personallifetracker.feature.habits.domain.UndoHabitCompletion
import com.adnan.personallifetracker.feature.habits.domain.UpdateHabit
import com.adnan.personallifetracker.feature.habits.domain.UpdateHabitCommand
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitUiState(
    val habits: List<Habit> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class HabitViewModel @Inject constructor(
    habitRepository: HabitRepository,
) : ViewModel() {
    private val createHabit = CreateHabit(habitRepository)
    private val updateHabit = UpdateHabit(habitRepository)
    private val archiveHabit = ArchiveHabit(habitRepository)
    private val completeHabit = CompleteHabit(habitRepository)
    private val undoHabitCompletion = UndoHabitCompletion(habitRepository)

    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<HabitUiState> = combine(
        ObserveActiveHabits(habitRepository)(),
        _error,
    ) { habits: List<Habit>, error: String? ->
        HabitUiState(habits = habits, isLoading = false, error = error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitUiState(),
    )

    fun create(command: CreateHabitCommand, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                createHabit(command)
            }.onSuccess {
                _error.value = null
                onDone?.invoke()
            }.onFailure {
                _error.value = it.message
            }
        }
    }

    fun create(
        name: String,
        notes: String?,
        frequency: com.adnan.personallifetracker.feature.habits.domain.HabitFrequency = com.adnan.personallifetracker.feature.habits.domain.HabitFrequency.WEEKLY,
        targetPerWeek: Int = 7,
        expectedTime: String? = null,
        reminderEnabled: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) = create(
        CreateHabitCommand(
            name = name,
            notes = notes,
            frequency = frequency,
            targetPerWeek = targetPerWeek,
            expectedTime = expectedTime,
            reminderEnabled = reminderEnabled,
        ),
        onDone
    )

    fun update(command: UpdateHabitCommand, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                updateHabit(command)
            }.onSuccess {
                _error.value = null
                onDone?.invoke()
            }.onFailure {
                _error.value = it.message
            }
        }
    }

    fun update(
        id: String,
        name: String,
        notes: String?,
        frequency: com.adnan.personallifetracker.feature.habits.domain.HabitFrequency = com.adnan.personallifetracker.feature.habits.domain.HabitFrequency.WEEKLY,
        targetPerWeek: Int = 7,
        expectedTime: String? = null,
        reminderEnabled: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) = update(
        UpdateHabitCommand(
            id = id,
            name = name,
            notes = notes,
            frequency = frequency,
            targetPerWeek = targetPerWeek,
            expectedTime = expectedTime,
            reminderEnabled = reminderEnabled,
        ),
        onDone
    )

    fun complete(id: String) = action { completeHabit(id) }

    fun undo(id: String) = action { undoHabitCompletion(id) }

    fun archive(id: String, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                archiveHabit(id)
            }.onSuccess {
                _error.value = null
                onDone?.invoke()
            }.onFailure {
                _error.value = it.message
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onFailure { _error.value = it.message }
    }
}


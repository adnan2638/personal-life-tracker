package com.adnan.personallifetracker.feature.pomodoro.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.pomodoro.domain.CompletePomodoroIfDueUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.LinkPomodoroTaskUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.ObservePomodoroDailySummaryUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.ObservePomodoroTimerUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PausePomodoroUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroAlarmScheduler
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroDailySummary
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroNotifier
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroStatus
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroTimerState
import com.adnan.personallifetracker.feature.pomodoro.domain.ResetPomodoroUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.ResumePomodoroUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.StartPomodoroUseCase
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PomodoroUiState(
    val timer: PomodoroTimerState = PomodoroTimerState(),
    val summary: PomodoroDailySummary = PomodoroDailySummary(
        date = LocalDate.now().toString(),
        completedFocusSessions = 0,
        totalFocusMinutes = 0,
    ),
    val availableTasks: List<Task> = emptyList(),
    val linkedTaskTitle: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class PomodoroViewModel @Inject constructor(
    repository: PomodoroRepository,
    taskRepository: TaskRepository,
    alarmScheduler: PomodoroAlarmScheduler,
    notifier: PomodoroNotifier,
) : ViewModel() {

    private val observeTimer = ObservePomodoroTimerUseCase(repository)
    private val observeDailySummary = ObservePomodoroDailySummaryUseCase(repository)
    private val startPomodoro = StartPomodoroUseCase(repository, alarmScheduler)
    private val pausePomodoro = PausePomodoroUseCase(repository, alarmScheduler)
    private val resumePomodoro = ResumePomodoroUseCase(repository, alarmScheduler)
    private val resetPomodoro = ResetPomodoroUseCase(repository, alarmScheduler)
    private val linkTaskUseCase = LinkPomodoroTaskUseCase(repository)
    private val completeIfDue = CompletePomodoroIfDueUseCase(repository, alarmScheduler, notifier)

    private val _error = MutableStateFlow<String?>(null)
    private val todayStr = LocalDate.now().toString()

    val state: StateFlow<PomodoroUiState> = combine(
        observeTimer(),
        observeDailySummary(todayStr),
        taskRepository.observeActiveTasks(),
        _error,
    ) { timer, summary, tasks, error ->
        val activeIncompleteTasks = tasks.filter {
            it.status != TaskStatus.COMPLETED && it.status != TaskStatus.MISSED
        }
        val linkedTitle = timer.linkedTaskId?.let { id ->
            tasks.firstOrNull { it.id == id }?.title
        }
        PomodoroUiState(
            timer = timer,
            summary = summary,
            availableTasks = activeIncompleteTasks,
            linkedTaskTitle = linkedTitle,
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PomodoroUiState(),
    )

    init {
        checkElapsed()
    }

    fun checkElapsed() = action {
        completeIfDue(forceFromAlarm = false)
    }

    fun start() = action { startPomodoro() }

    fun pause() = action { pausePomodoro() }

    fun resume() = action { resumePomodoro() }

    fun reset() = action { resetPomodoro() }

    fun linkTask(taskId: String?) = action { linkTaskUseCase(taskId) }

    fun clearError() {
        _error.value = null
    }

    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onFailure { _error.value = it.message }
    }
}

package com.adnan.personallifetracker.feature.insights.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.insights.domain.InsightsReport
import com.adnan.personallifetracker.feature.insights.domain.ObserveInsightsUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroSessionType
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import com.adnan.personallifetracker.feature.wellbeing.domain.UsageStatsRepository
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PomodoroInsightsSummary(
    val daySessions: Int = 0,
    val dayMinutes: Int = 0,
    val weekSessions: Int = 0,
    val weekMinutes: Int = 0,
)

data class InsightsUiState(
    val today: LocalDate = LocalDate.now(),
    val report: InsightsReport? = null,
    val pomodoroSummary: PomodoroInsightsSummary = PomodoroInsightsSummary(),
    val wellbeingSnapshot: WellbeingSnapshot? = null,
    val isLoading: Boolean = true,
)

@HiltViewModel
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class InsightsViewModel @Inject constructor(
    taskRepository: TaskRepository,
    habitRepository: HabitRepository,
    private val pomodoroRepository: PomodoroRepository,
    private val usageStatsRepository: UsageStatsRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val wellbeingFlow = MutableStateFlow<WellbeingSnapshot?>(null)
    private val observeInsights = ObserveInsightsUseCase(taskRepository, habitRepository)

    private val pomodoroSummaryFlow = selectedDate.flatMapLatest { date ->
        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        pomodoroRepository.observeSessionsInRange(weekStart.toString(), weekEnd.toString())
            .let { flow ->
                kotlinx.coroutines.flow.flow {
                    flow.collect { sessions ->
                        val focus = sessions.filter { it.sessionType == PomodoroSessionType.FOCUS }
                        val dayStr = date.toString()
                        val dayFocus = focus.filter { it.date == dayStr }
                        emit(
                            PomodoroInsightsSummary(
                                daySessions = dayFocus.size,
                                dayMinutes = dayFocus.sumOf { it.durationMinutes },
                                weekSessions = focus.size,
                                weekMinutes = focus.sumOf { it.durationMinutes },
                            ),
                        )
                    }
                }
            }
    }

    val state: StateFlow<InsightsUiState> = combine(
        observeInsights(selectedDate),
        pomodoroSummaryFlow,
        wellbeingFlow,
    ) { report, pomodoroSummary, wellbeing ->
        InsightsUiState(
            today = LocalDate.now(),
            report = report,
            pomodoroSummary = pomodoroSummary,
            wellbeingSnapshot = wellbeing,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InsightsUiState(),
    )

    init {
        refreshWellbeing()
    }

    fun refreshWellbeing() {
        viewModelScope.launch {
            runCatching { usageStatsRepository.loadSnapshot(LocalDate.now()) }
                .onSuccess { wellbeingFlow.value = it }
        }
    }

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

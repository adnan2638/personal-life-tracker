package com.adnan.personallifetracker.feature.performance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.performance.domain.PerformanceCalculator
import com.adnan.personallifetracker.feature.performance.domain.PerformanceReport
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import com.adnan.personallifetracker.feature.routines.domain.RoutineRepository
import com.adnan.personallifetracker.feature.salah.domain.SalahRepository
import com.adnan.personallifetracker.feature.study.domain.StudyRepository
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PerformanceUiState(
    val report: PerformanceReport? = null,
    val isLoading: Boolean = true,
)

@HiltViewModel
class PerformanceViewModel @Inject constructor(
    taskRepository: TaskRepository,
    habitRepository: HabitRepository,
    salahRepository: SalahRepository,
    studyRepository: StudyRepository,
    quranRepository: QuranRepository,
    routineRepository: RoutineRepository,
) : ViewModel() {

    private val today = LocalDate.now()

    private val coreFlow = combine(
        taskRepository.observeActiveTasks(),
        habitRepository.observe(),
        salahRepository.observeRange(today.minusDays(6), today),
    ) { tasks, habits, salah ->
        Triple(tasks, habits, salah)
    }

    private val studyQuranFlow = combine(
        studyRepository.observeAllSessions(),
        studyRepository.observeDailyTargetMinutes(),
        quranRepository.observeReadingLogs(),
    ) { sessions, target, quranLogs ->
        Triple(sessions, target, quranLogs)
    }

    val state: StateFlow<PerformanceUiState> = combine(
        coreFlow,
        studyQuranFlow,
        routineRepository.observeActiveItems(),
        routineRepository.observeAllCompletions(),
    ) { (tasks, habits, salah), (sessions, target, quranLogs), routineItems, routineCompletions ->
        val report = PerformanceCalculator.buildReport(
            referenceDate = LocalDate.now(),
            tasks = tasks,
            habits = habits,
            salahDays = salah,
            studySessions = sessions,
            studyTargetMinutes = target,
            quranLogs = quranLogs,
            routineItems = routineItems,
            routineCompletions = routineCompletions,
        )
        PerformanceUiState(report = report, isLoading = false)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PerformanceUiState(),
    )
}

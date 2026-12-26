package com.adnan.personallifetracker.feature.today.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.core.domain.schedule.DailyScheduleSummary
import com.adnan.personallifetracker.core.domain.schedule.DerivedItemState
import com.adnan.personallifetracker.core.domain.schedule.ObserveDailyScheduleUseCase
import com.adnan.personallifetracker.core.domain.schedule.ScheduleItemKind
import com.adnan.personallifetracker.feature.habits.domain.CompleteHabit
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.habits.domain.ObserveActiveHabits
import com.adnan.personallifetracker.feature.habits.domain.UndoHabitCompletion
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAccessibilityStatus
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicy
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.ObservePomodoroDailySummaryUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroDailySummary
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.profile.domain.ProfileRepository
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferencesRepository
import com.adnan.personallifetracker.feature.quran.domain.ObserveDailySurahUseCase
import com.adnan.personallifetracker.feature.quran.domain.ObserveQuranOverviewUseCase
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import com.adnan.personallifetracker.feature.salah.domain.SalahPrayer
import com.adnan.personallifetracker.feature.salah.domain.SalahRepository
import com.adnan.personallifetracker.feature.study.domain.StudyRepository
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import com.adnan.personallifetracker.feature.tasks.domain.usecase.CompleteTaskUseCase
import com.adnan.personallifetracker.feature.tasks.domain.usecase.StartTaskUseCase
import com.adnan.personallifetracker.feature.today.domain.ObserveTodayTasksUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Immutable UI state for the Today screen.
 */
data class TodayUiState(
    val date: String = LocalDate.now().toString(),
    val userName: String? = null,
    val summary: DailyScheduleSummary = DailyScheduleSummary(
        date = LocalDate.now().toString(),
        totalTasks = 0,
        completedTasks = 0,
        partialTasks = 0,
        overdueTasks = 0,
        dueSoonTasks = 0,
        totalHabits = 0,
        completedHabits = 0,
        totalItems = 0,
        completedItems = 0,
        completionFraction = 0f,
    ),
    val heroTask: Task? = null,
    val heroDerivedState: DerivedItemState? = null,
    val todayTasks: List<Task> = emptyList(),
    val taskDerivedStates: Map<String, DerivedItemState> = emptyMap(),
    val activeHabits: List<Habit> = emptyList(),
    val pomodoroSummary: PomodoroDailySummary = PomodoroDailySummary(
        date = LocalDate.now().toString(),
        completedFocusSessions = 0,
        totalFocusMinutes = 0,
    ),
    val quranCompletedCount: Int = 0,
    val quranTotalCount: Int = 3,
    /** Effective Daily 3 Surah toggle — hides the Tilawat row while the feature is OFF. */
    val quranEnabled: Boolean = false,
    /** Today's recorded Salah completions, from the stored Salah records (never inferred). */
    val salahCompletedCount: Int = 0,
    val salahTotalCount: Int = SalahPrayer.entries.size,
    /** Minutes of recorded study sessions dated today. */
    val studyMinutesToday: Int = 0,
    /** Deep Focus (personal build): master switch, for the compact Home summary row. */
    val deepFocusEnabled: Boolean = false,
    /** End time of the currently ACTIVE Deep Focus session, or null when none is running. */
    val deepFocusSessionEndAt: Long? = null,
    /** Real accessibility-service state — Home must never claim blocking while it is OFF. */
    val deepFocusAccessibilityEnabled: Boolean = false,
    val deepFocusBlockedCount: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null,
)

/** Compact Deep Focus snapshot for the Home summary row (no Android types). */
private data class DeepFocusTodaySummary(
    val enabled: Boolean,
    val activeSessionEndAt: Long?,
    val accessibilityEnabled: Boolean,
    val blockedCount: Int,
)

/** Today's Salah completion count and recorded study minutes (both from stored records). */
private data class SalahStudySummary(
    val salahCompletedCount: Int,
    val studyMinutesToday: Int,
)

private data class ExtraSummaries(
    val userName: String?,
    val pomodoro: PomodoroDailySummary,
    val dailySurah: com.adnan.personallifetracker.feature.quran.domain.DailySurahState,
    val deepFocus: DeepFocusTodaySummary,
    val salahStudy: SalahStudySummary,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    taskRepository: TaskRepository,
    habitRepository: HabitRepository,
    profileRepository: ProfileRepository,
    pomodoroRepository: PomodoroRepository,
    quranRepository: QuranRepository,
    dailySurahPreferences: DailySurahPreferencesRepository,
    deepFocusRepository: DeepFocusRepository,
    private val deepFocusPermissionSource: DeepFocusPermissionSource,
    salahRepository: SalahRepository,
    studyRepository: StudyRepository,
) : ViewModel() {

    private val observeDailySchedule = ObserveDailyScheduleUseCase(taskRepository, habitRepository)
    private val observeTodayTasks = ObserveTodayTasksUseCase(taskRepository)
    private val observeActiveHabits = ObserveActiveHabits(habitRepository)
    private val observePomodoroSummary = ObservePomodoroDailySummaryUseCase(pomodoroRepository)
    private val observeDailySurah = ObserveDailySurahUseCase(
        preferences = dailySurahPreferences,
        observeOverview = ObserveQuranOverviewUseCase(quranRepository),
    )
    private val startTask = StartTaskUseCase(taskRepository)
    private val completeTask = CompleteTaskUseCase(taskRepository)
    private val completeHabit = CompleteHabit(habitRepository)
    private val undoHabitCompletion = UndoHabitCompletion(habitRepository)

    private val _error = MutableStateFlow<String?>(null)
    private val todayStr = LocalDate.now().toString()

    private val deepFocusSummaryFlow = combine(
        deepFocusRepository.observeConfig(),
        deepFocusRepository.observeSession(),
    ) { config, session ->
        val now = System.currentTimeMillis()
        DeepFocusTodaySummary(
            enabled = config.enabled,
            activeSessionEndAt = session
                ?.takeIf { DeepFocusPolicy.isActive(it, now) }
                ?.endAtEpochMillis,
            accessibilityEnabled = deepFocusPermissionSource.accessibilityStatus() ==
                DeepFocusAccessibilityStatus.ENABLED,
            blockedCount = config.blockedPackages.size,
        )
    }

    private val salahStudyFlow = combine(
        salahRepository.observeDay(LocalDate.now()),
        studyRepository.observeAllSessions(),
    ) { salahToday, studySessions ->
        SalahStudySummary(
            salahCompletedCount = salahToday.completedCount,
            studyMinutesToday = studySessions
                .filter { it.date == todayStr }
                .sumOf { it.durationMinutes },
        )
    }

    private val extraSummariesFlow = combine(
        profileRepository.observeProfile(),
        observePomodoroSummary(todayStr),
        observeDailySurah(historyDays = 0),
        deepFocusSummaryFlow,
        salahStudyFlow,
    ) { profile, pomodoro, dailySurah, deepFocus, salahStudy ->
        ExtraSummaries(profile.name, pomodoro, dailySurah, deepFocus, salahStudy)
    }

    val state: StateFlow<TodayUiState> = combine(
        observeDailySchedule(),
        observeTodayTasks(),
        observeActiveHabits(),
        extraSummariesFlow,
        _error,
    ) { snapshot, tasks, habits, extra, error ->
        val userName = extra.userName
        val pomodoroSummary = extra.pomodoro
        val dailySurah = extra.dailySurah
        val deepFocus = extra.deepFocus
        val salahStudy = extra.salahStudy
        val sortedTasks = tasks.sortedWith(
            compareBy<Task, Long?>(nullsLast()) { it.startAt ?: it.deadlineAt }
                .then(compareByDescending { it.priority })
                .thenBy { it.title },
        )
        val sortedHabits = habits.sortedWith(
            compareBy<Habit, String?>(nullsLast()) { it.expectedTime }
                .thenBy { it.name },
        )

        val derivedByTaskId = snapshot.items
            .filter { it.kind == ScheduleItemKind.TASK }
            .associate { it.id to it.derivedState }

        val nextHeroTask = sortedTasks.firstOrNull {
            it.status != TaskStatus.COMPLETED && it.status != TaskStatus.MISSED
        }

        TodayUiState(
            date = snapshot.date,
            userName = userName,
            summary = snapshot.summary,
            heroTask = nextHeroTask,
            heroDerivedState = nextHeroTask?.let { derivedByTaskId[it.id] },
            todayTasks = sortedTasks,
            taskDerivedStates = derivedByTaskId,
            activeHabits = sortedHabits,
            pomodoroSummary = pomodoroSummary,
            quranCompletedCount = dailySurah.overview?.todayPlan?.completedCount ?: 0,
            quranTotalCount = dailySurah.overview?.todayPlan?.totalCount ?: 0,
            quranEnabled = dailySurah.isEnabled,
            salahCompletedCount = salahStudy.salahCompletedCount,
            salahTotalCount = SalahPrayer.entries.size,
            studyMinutesToday = salahStudy.studyMinutesToday,
            // Previously computed but never passed through: the Home Deep Focus row always
            // showed the defaults ("Off") even while a session was running.
            deepFocusEnabled = deepFocus.enabled,
            deepFocusSessionEndAt = deepFocus.activeSessionEndAt,
            deepFocusAccessibilityEnabled = deepFocus.accessibilityEnabled,
            deepFocusBlockedCount = deepFocus.blockedCount,
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(),
    )

    fun startTask(id: String) = action { startTask.invoke(id) }

    fun completeTask(id: String) = action { completeTask.invoke(id) }

    fun completeHabit(id: String) = action {
        completeHabit.invoke(id, LocalDate.now().toString())
    }

    fun undoHabit(id: String) = action {
        undoHabitCompletion.invoke(id, LocalDate.now().toString())
    }

    fun clearError() {
        _error.value = null
    }

    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onFailure { _error.value = it.message }
    }
}

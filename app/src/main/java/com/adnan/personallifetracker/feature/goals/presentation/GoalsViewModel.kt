package com.adnan.personallifetracker.feature.goals.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.goals.domain.ArchiveGoal
import com.adnan.personallifetracker.feature.goals.domain.CompleteGoal
import com.adnan.personallifetracker.feature.goals.domain.CreateGoal
import com.adnan.personallifetracker.feature.goals.domain.GetGoalUseCase
import com.adnan.personallifetracker.feature.goals.domain.GoalAnalytics
import com.adnan.personallifetracker.feature.goals.domain.GoalRepository
import com.adnan.personallifetracker.feature.goals.domain.GoalRules
import com.adnan.personallifetracker.feature.goals.domain.GoalsSummary
import com.adnan.personallifetracker.feature.goals.domain.ObserveGoals
import com.adnan.personallifetracker.feature.goals.domain.UpdateGoal
import com.adnan.personallifetracker.feature.goals.domain.UpdateGoalProgress
import com.adnan.personallifetracker.feature.goals.domain.model.CreateGoalCommand
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.UpdateGoalCommand
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsUiState(
    val activeGoals: List<Goal> = emptyList(),
    val completedGoals: List<Goal> = emptyList(),
    val summary: GoalsSummary = GoalsSummary(activeCount = 0, completedCount = 0, averageProgress = 0),
    val isLoading: Boolean = true,
    val error: String? = null,
)

/**
 * One-shot navigation/confirmation intents.
 *
 * Delivered through a [Channel] rather than state so that a completed navigation is not
 * re-triggered on recomposition or configuration change.
 */
sealed interface GoalsEvent {
    /** Creation or edit succeeded; the caller should close the form. */
    data object Saved : GoalsEvent

    /** An archive succeeded; the caller should pop back. */
    data object Archived : GoalsEvent
}

@HiltViewModel
class GoalsViewModel @Inject constructor(
    goalRepository: GoalRepository,
) : ViewModel() {

    private val observeGoals = ObserveGoals(goalRepository)
    private val getGoal = GetGoalUseCase(goalRepository)
    private val createGoal = CreateGoal(goalRepository)
    private val updateGoal = UpdateGoal(goalRepository)
    private val updateProgress = UpdateGoalProgress(goalRepository)
    private val completeGoal = CompleteGoal(goalRepository)
    private val archiveGoal = ArchiveGoal(goalRepository)

    private val _error = MutableStateFlow<String?>(null)
    private val _events = Channel<GoalsEvent>(Channel.BUFFERED)

    /** One-shot events, collected by the routes. */
    val events = _events.receiveAsFlow()

    val state: StateFlow<GoalsUiState> = combine(
        observeGoals(),
        _error,
    ) { goals: List<Goal>, error: String? ->
        val sections = GoalAnalytics.splitForDisplay(goals)
        GoalsUiState(
            activeGoals = sections.active,
            completedGoals = sections.completed,
            summary = GoalAnalytics.summarize(goals),
            isLoading = false,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GoalsUiState(),
    )

    suspend fun findGoal(id: String): Goal? = getGoal(id)

    fun create(command: CreateGoalCommand) = action {
        createGoal(command)
        _events.send(GoalsEvent.Saved)
    }

    fun update(command: UpdateGoalCommand) = action {
        updateGoal(command)
        _events.send(GoalsEvent.Saved)
    }

    /**
     * Updates progress only. Reaching 100 does not complete the goal; the UI asks the user
     * and then calls [complete].
     */
    fun setProgress(id: String, progress: Int) = action {
        updateProgress(id, progress)
    }

    /** Explicit completion, only ever triggered after user confirmation. */
    fun complete(id: String) = action {
        completeGoal(id)
    }

    fun archive(id: String) = action {
        archiveGoal(id)
        _events.send(GoalsEvent.Archived)
    }

    fun clearError() {
        _error.value = null
    }

    /** True when [goal] has a target date already in the past and is still active. */
    fun isOverdue(goal: Goal, today: LocalDate = LocalDate.now()): Boolean =
        GoalRules.isOverdue(goal, today)

    private fun action(block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onFailure { _error.value = it.message }
    }
}

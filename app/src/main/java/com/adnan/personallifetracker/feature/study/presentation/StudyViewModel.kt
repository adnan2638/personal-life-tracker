package com.adnan.personallifetracker.feature.study.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.BuildConfig
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusDuration
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.PersonalBuildFeatures
import com.adnan.personallifetracker.feature.deepfocus.domain.StartDeepFocusSessionUseCase
import com.adnan.personallifetracker.feature.study.domain.StudyEngine
import com.adnan.personallifetracker.feature.study.domain.StudyRepository
import com.adnan.personallifetracker.feature.study.domain.StudySession
import com.adnan.personallifetracker.feature.study.domain.StudySubject
import com.adnan.personallifetracker.feature.study.domain.StudySummary
import com.adnan.personallifetracker.feature.study.domain.StudyTimerState
import com.adnan.personallifetracker.feature.study.domain.StudyTimerStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StudyUiState(
    val timer: StudyTimerState = StudyTimerState(),
    val subjects: List<StudySubject> = emptyList(),
    val sessions: List<StudySession> = emptyList(),
    val summary: StudySummary = StudySummary(0, 0, 0, 120),
    val deepFocusAvailable: Boolean = PersonalBuildFeatures.deepFocusVisible(BuildConfig.PERSONAL_BUILD),
    val canStartDeepFocus: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class StudyViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val deepFocusRepository: DeepFocusRepository,
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<StudyUiState> = combine(
        repository.observeTimerState(),
        repository.observeSubjects(),
        repository.observeAllSessions(),
        repository.observeDailyTargetMinutes(),
        deepFocusRepository.observeConfig(),
    ) { timer, subjects, sessions, targetMinutes, deepFocusConfig ->
        StudyUiState(
            timer = timer,
            subjects = subjects,
            sessions = sessions,
            summary = StudyEngine.computeSummary(sessions, targetMinutes, LocalDate.now()),
            deepFocusAvailable = PersonalBuildFeatures.deepFocusVisible(BuildConfig.PERSONAL_BUILD),
            canStartDeepFocus = deepFocusConfig.enabled && deepFocusConfig.blockedPackages.isNotEmpty(),
            isLoading = false,
            error = _error.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudyUiState(),
    )

    fun startSession(subject: StudySubject?, linkDeepFocus: Boolean) {
        viewModelScope.launch {
            runCatching {
                val now = System.currentTimeMillis()
                var linked = false
                if (linkDeepFocus && state.value.deepFocusAvailable && state.value.canStartDeepFocus) {
                    StartDeepFocusSessionUseCase(deepFocusRepository)(DeepFocusDuration.MINUTES_30)
                    linked = true
                }
                repository.saveTimerState(
                    StudyEngine.start(
                        subjectId = subject?.id,
                        subjectName = subject?.name ?: "General Study",
                        deepFocusLinked = linked,
                        nowMillis = now,
                    ),
                )
            }.onFailure { _error.value = it.message }
        }
    }

    fun pause() {
        viewModelScope.launch {
            val current = repository.getTimerState()
            repository.saveTimerState(StudyEngine.pause(current, System.currentTimeMillis()))
        }
    }

    fun resume() {
        viewModelScope.launch {
            val current = repository.getTimerState()
            repository.saveTimerState(StudyEngine.resume(current, System.currentTimeMillis()))
        }
    }

    fun finishSession() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val current = repository.getTimerState()
            if (current.status == StudyTimerStatus.IDLE) return@launch
            val elapsedMs = current.elapsedMillis(now)
            val minutes = (elapsedMs / 60_000L).toInt().coerceAtLeast(1)
            repository.recordSession(
                StudySession(
                    id = UUID.randomUUID().toString(),
                    date = LocalDate.now().toString(),
                    subjectId = current.subjectId,
                    subjectName = current.subjectName,
                    durationMinutes = minutes,
                    startedAt = current.startedAtMillis ?: now,
                    completedAt = now,
                    deepFocusLinked = current.deepFocusLinked,
                ),
            )
            repository.saveTimerState(StudyTimerState())
        }
    }

    fun addSubject(name: String) {
        viewModelScope.launch {
            runCatching { repository.addSubject(name) }
                .onFailure { _error.value = it.message }
        }
    }

    fun setDailyTarget(minutes: Int) {
        viewModelScope.launch {
            repository.setDailyTargetMinutes(minutes)
        }
    }

    fun clearError() {
        _error.value = null
    }
}

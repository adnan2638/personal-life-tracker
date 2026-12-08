package com.adnan.personallifetracker.feature.pomodoro.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObservePomodoroTimerUseCase(
    private val repository: PomodoroRepository,
) {
    operator fun invoke(): Flow<PomodoroTimerState> = repository.observeTimerState()
}

class ObservePomodoroDailySummaryUseCase(
    private val repository: PomodoroRepository,
) {
    operator fun invoke(date: String): Flow<PomodoroDailySummary> =
        repository.observeSessionsForDate(date).map { sessions ->
            val focusSessions = sessions.filter { it.sessionType == PomodoroSessionType.FOCUS }
            PomodoroDailySummary(
                date = date,
                completedFocusSessions = focusSessions.size,
                totalFocusMinutes = focusSessions.sumOf { it.durationMinutes },
            )
        }
}

class StartPomodoroUseCase(
    private val repository: PomodoroRepository,
    private val alarmScheduler: PomodoroAlarmScheduler,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke() {
        val now = nowMillis()
        val current = repository.getTimerState()
        val updated = PomodoroEngine.start(current, now)
        repository.saveTimerState(updated)
        updated.endAtMillis?.let { alarmScheduler.schedule(it, updated.sessionType) }
    }
}

class PausePomodoroUseCase(
    private val repository: PomodoroRepository,
    private val alarmScheduler: PomodoroAlarmScheduler,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke() {
        val current = repository.getTimerState()
        val updated = PomodoroEngine.pause(current, nowMillis())
        repository.saveTimerState(updated)
        alarmScheduler.cancel()
    }
}

class ResumePomodoroUseCase(
    private val repository: PomodoroRepository,
    private val alarmScheduler: PomodoroAlarmScheduler,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke() {
        val current = repository.getTimerState()
        val updated = PomodoroEngine.resume(current, nowMillis())
        repository.saveTimerState(updated)
        updated.endAtMillis?.let { alarmScheduler.schedule(it, updated.sessionType) }
    }
}

class ResetPomodoroUseCase(
    private val repository: PomodoroRepository,
    private val alarmScheduler: PomodoroAlarmScheduler,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke() {
        val current = repository.getTimerState()
        val updated = PomodoroEngine.reset(current, nowMillis())
        repository.saveTimerState(updated)
        alarmScheduler.cancel()
    }
}

class LinkPomodoroTaskUseCase(
    private val repository: PomodoroRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(taskId: String?) {
        val current = repository.getTimerState()
        repository.saveTimerState(current.copy(linkedTaskId = taskId, updatedAt = nowMillis()))
    }
}

/**
 * Completes a running Pomodoro session when its end time has elapsed (or when triggered by alarm),
 * records completed FOCUS sessions in Room, and advances the cycle state.
 */
class CompletePomodoroIfDueUseCase(
    private val repository: PomodoroRepository,
    private val alarmScheduler: PomodoroAlarmScheduler,
    private val notifier: PomodoroNotifier,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    suspend operator fun invoke(forceFromAlarm: Boolean = false): PomodoroSessionType? {
        val now = nowMillis()
        val current = repository.getTimerState()
        if (current.status != PomodoroStatus.RUNNING) return null
        if (!forceFromAlarm && !current.isExpired(now)) return null

        val completedAt = current.endAtMillis ?: now
        val completedType = current.sessionType
        if (completedType == PomodoroSessionType.FOCUS) {
            val sessionDate = Instant.ofEpochMilli(completedAt)
                .atZone(zoneId)
                .toLocalDate()
                .toString()
            repository.recordSession(
                PomodoroSession(
                    id = UUID.randomUUID().toString(),
                    date = sessionDate,
                    sessionType = PomodoroSessionType.FOCUS,
                    durationMinutes = completedType.durationMinutes,
                    linkedTaskId = current.linkedTaskId,
                    completedAt = completedAt,
                ),
            )
        }

        val nextState = PomodoroEngine.advanceAfterCompletion(current, now)
        repository.saveTimerState(nextState)
        alarmScheduler.cancel()
        notifier.showSessionCompleted(completedType)
        return completedType
    }
}

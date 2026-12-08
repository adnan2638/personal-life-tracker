package com.adnan.personallifetracker.feature.pomodoro.domain

import kotlinx.coroutines.flow.Flow

interface PomodoroRepository {
    fun observeTimerState(): Flow<PomodoroTimerState>
    suspend fun getTimerState(): PomodoroTimerState
    suspend fun saveTimerState(state: PomodoroTimerState)
    suspend fun recordSession(session: PomodoroSession)
    fun observeSessionsForDate(date: String): Flow<List<PomodoroSession>>
    fun observeSessionsInRange(startDate: String, endDate: String): Flow<List<PomodoroSession>>
}

interface PomodoroAlarmScheduler {
    fun schedule(endAtMillis: Long, sessionType: PomodoroSessionType)
    fun cancel()
}

interface PomodoroNotifier {
    fun showSessionCompleted(completedType: PomodoroSessionType)
}

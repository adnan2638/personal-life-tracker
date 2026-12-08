package com.adnan.personallifetracker.feature.pomodoro.data

import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroDao
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroSessionEntity
import com.adnan.personallifetracker.feature.pomodoro.data.local.PomodoroTimerStateEntity
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroSession
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroSessionType
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroStatus
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroTimerState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class PomodoroRepositoryImpl @Inject constructor(
    private val dao: PomodoroDao,
) : PomodoroRepository {

    override fun observeTimerState(): Flow<PomodoroTimerState> =
        dao.observeTimerState().map { entity -> entity?.toDomain() ?: PomodoroTimerState() }

    override suspend fun getTimerState(): PomodoroTimerState =
        dao.getTimerState()?.toDomain() ?: PomodoroTimerState()

    override suspend fun saveTimerState(state: PomodoroTimerState) {
        dao.upsertTimerState(state.toEntity())
    }

    override suspend fun recordSession(session: PomodoroSession) {
        dao.insertSession(session.toEntity())
    }

    override fun observeSessionsForDate(date: String): Flow<List<PomodoroSession>> =
        dao.observeSessionsForDate(date).map { list -> list.map { it.toDomain() } }

    override fun observeSessionsInRange(startDate: String, endDate: String): Flow<List<PomodoroSession>> =
        dao.observeSessionsInRange(startDate, endDate).map { list -> list.map { it.toDomain() } }
}

private fun PomodoroTimerStateEntity.toDomain(): PomodoroTimerState {
    val type = runCatching { PomodoroSessionType.valueOf(sessionType) }
        .getOrDefault(PomodoroSessionType.FOCUS)
    val stateStatus = runCatching { PomodoroStatus.valueOf(status) }
        .getOrDefault(PomodoroStatus.IDLE)
    return PomodoroTimerState(
        sessionType = type,
        status = stateStatus,
        endAtMillis = endAtMillis,
        remainingMillis = remainingMillis,
        completedFocusInCycle = completedFocusInCycle,
        linkedTaskId = linkedTaskId,
        updatedAt = updatedAt,
    )
}

private fun PomodoroTimerState.toEntity(): PomodoroTimerStateEntity =
    PomodoroTimerStateEntity(
        id = "current",
        sessionType = sessionType.name,
        status = status.name,
        endAtMillis = endAtMillis,
        remainingMillis = remainingMillis,
        completedFocusInCycle = completedFocusInCycle,
        linkedTaskId = linkedTaskId,
        updatedAt = updatedAt,
    )

private fun PomodoroSessionEntity.toDomain(): PomodoroSession =
    PomodoroSession(
        id = id,
        date = date,
        sessionType = runCatching { PomodoroSessionType.valueOf(sessionType) }
            .getOrDefault(PomodoroSessionType.FOCUS),
        durationMinutes = durationMinutes,
        linkedTaskId = linkedTaskId,
        completedAt = completedAt,
    )

private fun PomodoroSession.toEntity(): PomodoroSessionEntity =
    PomodoroSessionEntity(
        id = id,
        date = date,
        sessionType = sessionType.name,
        durationMinutes = durationMinutes,
        linkedTaskId = linkedTaskId,
        completedAt = completedAt,
    )

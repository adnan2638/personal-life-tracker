package com.adnan.personallifetracker.feature.study.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class StudyTimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
}

data class StudySubject(
    val id: String,
    val name: String,
    val createdAt: Long,
)

data class StudyTimerState(
    val subjectId: String? = null,
    val subjectName: String = "General Study",
    val status: StudyTimerStatus = StudyTimerStatus.IDLE,
    val startedAtMillis: Long? = null,
    val accumulatedMillis: Long = 0L,
    val lastResumedAtMillis: Long? = null,
    val deepFocusLinked: Boolean = false,
    val updatedAt: Long = 0L,
) {
    fun elapsedMillis(nowMillis: Long): Long = when (status) {
        StudyTimerStatus.IDLE -> 0L
        StudyTimerStatus.PAUSED -> accumulatedMillis.coerceAtLeast(0L)
        StudyTimerStatus.RUNNING -> {
            val delta = ((nowMillis - (lastResumedAtMillis ?: nowMillis))).coerceAtLeast(0L)
            (accumulatedMillis + delta).coerceAtLeast(0L)
        }
    }
}

data class StudySession(
    val id: String,
    val date: String,
    val subjectId: String?,
    val subjectName: String,
    val durationMinutes: Int,
    val startedAt: Long,
    val completedAt: Long,
    val deepFocusLinked: Boolean,
)

data class StudySummary(
    val todayMinutes: Int,
    val weeklyMinutes: Int,
    val monthlyMinutes: Int,
    val dailyTargetMinutes: Int,
)

interface StudyRepository {
    fun observeSubjects(): Flow<List<StudySubject>>
    suspend fun addSubject(name: String): StudySubject
    fun observeTimerState(): Flow<StudyTimerState>
    suspend fun getTimerState(): StudyTimerState
    suspend fun saveTimerState(state: StudyTimerState)
    fun observeAllSessions(): Flow<List<StudySession>>
    suspend fun recordSession(session: StudySession)
    fun observeDailyTargetMinutes(): Flow<Int>
    suspend fun setDailyTargetMinutes(minutes: Int)
}

object StudyEngine {

    fun start(
        subjectId: String?,
        subjectName: String,
        deepFocusLinked: Boolean,
        nowMillis: Long,
    ): StudyTimerState = StudyTimerState(
        subjectId = subjectId,
        subjectName = subjectName.trim().ifEmpty { "General Study" },
        status = StudyTimerStatus.RUNNING,
        startedAtMillis = nowMillis,
        accumulatedMillis = 0L,
        lastResumedAtMillis = nowMillis,
        deepFocusLinked = deepFocusLinked,
        updatedAt = nowMillis,
    )

    fun pause(state: StudyTimerState, nowMillis: Long): StudyTimerState {
        if (state.status != StudyTimerStatus.RUNNING) return state
        return state.copy(
            status = StudyTimerStatus.PAUSED,
            accumulatedMillis = state.elapsedMillis(nowMillis),
            lastResumedAtMillis = null,
            updatedAt = nowMillis,
        )
    }

    fun resume(state: StudyTimerState, nowMillis: Long): StudyTimerState {
        if (state.status != StudyTimerStatus.PAUSED) return state
        return state.copy(
            status = StudyTimerStatus.RUNNING,
            lastResumedAtMillis = nowMillis,
            updatedAt = nowMillis,
        )
    }

    fun computeSummary(
        sessions: List<StudySession>,
        dailyTargetMinutes: Int,
        referenceDate: LocalDate,
    ): StudySummary {
        val todayStr = referenceDate.toString()
        val weekStart = referenceDate.minusDays(6).toString()
        val monthStart = referenceDate.minusDays(29).toString()

        return StudySummary(
            todayMinutes = sessions.filter { it.date == todayStr }.sumOf { it.durationMinutes },
            weeklyMinutes = sessions.filter { it.date >= weekStart && it.date <= todayStr }.sumOf { it.durationMinutes },
            monthlyMinutes = sessions.filter { it.date >= monthStart && it.date <= todayStr }.sumOf { it.durationMinutes },
            dailyTargetMinutes = dailyTargetMinutes.coerceAtLeast(1),
        )
    }
}

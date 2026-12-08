package com.adnan.personallifetracker.feature.pomodoro.domain

enum class PomodoroSessionType(val durationMinutes: Int, val label: String) {
    FOCUS(25, "Focus Session"),
    SHORT_BREAK(5, "Short Break"),
    LONG_BREAK(15, "Long Break");

    val durationMillis: Long get() = durationMinutes * 60_000L
}

enum class PomodoroStatus {
    IDLE,
    RUNNING,
    PAUSED,
}

data class PomodoroTimerState(
    val sessionType: PomodoroSessionType = PomodoroSessionType.FOCUS,
    val status: PomodoroStatus = PomodoroStatus.IDLE,
    val endAtMillis: Long? = null,
    val remainingMillis: Long = PomodoroSessionType.FOCUS.durationMillis,
    val completedFocusInCycle: Int = 0,
    val linkedTaskId: String? = null,
    val updatedAt: Long = 0L,
) {
    fun effectiveRemainingMillis(nowMillis: Long): Long = when (status) {
        PomodoroStatus.RUNNING -> ((endAtMillis ?: nowMillis) - nowMillis).coerceAtLeast(0L)
        PomodoroStatus.PAUSED, PomodoroStatus.IDLE -> remainingMillis.coerceAtLeast(0L)
    }

    fun isExpired(nowMillis: Long): Boolean =
        status == PomodoroStatus.RUNNING && endAtMillis != null && nowMillis >= endAtMillis
}

data class PomodoroSession(
    val id: String,
    val date: String,
    val sessionType: PomodoroSessionType,
    val durationMinutes: Int,
    val linkedTaskId: String?,
    val completedAt: Long,
)

data class PomodoroDailySummary(
    val date: String,
    val completedFocusSessions: Int,
    val totalFocusMinutes: Int,
)

/**
 * Pure, deterministic state machine for Pomodoro timer transitions.
 */
object PomodoroEngine {

    const val FOCUS_SESSIONS_BEFORE_LONG_BREAK = 4

    fun start(state: PomodoroTimerState, nowMillis: Long): PomodoroTimerState {
        val duration = if (state.status == PomodoroStatus.PAUSED && state.remainingMillis > 0L) {
            state.remainingMillis
        } else {
            state.sessionType.durationMillis
        }
        return state.copy(
            status = PomodoroStatus.RUNNING,
            endAtMillis = nowMillis + duration,
            remainingMillis = duration,
            updatedAt = nowMillis,
        )
    }

    fun pause(state: PomodoroTimerState, nowMillis: Long): PomodoroTimerState {
        if (state.status != PomodoroStatus.RUNNING) return state
        val remaining = state.effectiveRemainingMillis(nowMillis)
        return state.copy(
            status = PomodoroStatus.PAUSED,
            endAtMillis = null,
            remainingMillis = remaining,
            updatedAt = nowMillis,
        )
    }

    fun resume(state: PomodoroTimerState, nowMillis: Long): PomodoroTimerState {
        if (state.status != PomodoroStatus.PAUSED) return state
        val remaining = state.remainingMillis.coerceAtLeast(0L)
        return state.copy(
            status = PomodoroStatus.RUNNING,
            endAtMillis = nowMillis + remaining,
            remainingMillis = remaining,
            updatedAt = nowMillis,
        )
    }

    fun reset(state: PomodoroTimerState, nowMillis: Long): PomodoroTimerState =
        state.copy(
            status = PomodoroStatus.IDLE,
            endAtMillis = null,
            remainingMillis = state.sessionType.durationMillis,
            updatedAt = nowMillis,
        )

    /**
     * Advances the timer after the current session completes.
     * Four completed focus sessions trigger a 15-minute long break.
     */
    fun advanceAfterCompletion(state: PomodoroTimerState, nowMillis: Long): PomodoroTimerState {
        return when (state.sessionType) {
            PomodoroSessionType.FOCUS -> {
                val newCount = state.completedFocusInCycle + 1
                val nextType = if (newCount >= FOCUS_SESSIONS_BEFORE_LONG_BREAK) {
                    PomodoroSessionType.LONG_BREAK
                } else {
                    PomodoroSessionType.SHORT_BREAK
                }
                val nextCycleCount = if (newCount >= FOCUS_SESSIONS_BEFORE_LONG_BREAK) 0 else newCount
                PomodoroTimerState(
                    sessionType = nextType,
                    status = PomodoroStatus.IDLE,
                    endAtMillis = null,
                    remainingMillis = nextType.durationMillis,
                    completedFocusInCycle = nextCycleCount,
                    linkedTaskId = state.linkedTaskId,
                    updatedAt = nowMillis,
                )
            }
            PomodoroSessionType.SHORT_BREAK, PomodoroSessionType.LONG_BREAK -> {
                PomodoroTimerState(
                    sessionType = PomodoroSessionType.FOCUS,
                    status = PomodoroStatus.IDLE,
                    endAtMillis = null,
                    remainingMillis = PomodoroSessionType.FOCUS.durationMillis,
                    completedFocusInCycle = state.completedFocusInCycle,
                    linkedTaskId = state.linkedTaskId,
                    updatedAt = nowMillis,
                )
            }
        }
    }
}

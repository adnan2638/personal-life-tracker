package com.adnan.personallifetracker.feature.pomodoro.domain

import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroEngineTest {

    @Test
    fun standard_durations_match_pomodoro_spec() {
        assertEquals(25, PomodoroSessionType.FOCUS.durationMinutes)
        assertEquals(5, PomodoroSessionType.SHORT_BREAK.durationMinutes)
        assertEquals(15, PomodoroSessionType.LONG_BREAK.durationMinutes)
        assertEquals(25 * 60_000L, PomodoroSessionType.FOCUS.durationMillis)
    }

    @Test
    fun pause_and_resume_preserve_remaining_time_across_recreation() {
        val t0 = 1_000_000L
        val started = PomodoroEngine.start(PomodoroTimerState(), t0)
        assertEquals(PomodoroStatus.RUNNING, started.status)
        assertEquals(t0 + 1_500_000L, started.endAtMillis)

        val tPause = t0 + 600_000L // 10 min elapsed -> 15 min remaining
        val paused = PomodoroEngine.pause(started, tPause)
        assertEquals(PomodoroStatus.PAUSED, paused.status)
        assertNull(paused.endAtMillis)
        assertEquals(900_000L, paused.remainingMillis)

        val tResume = tPause + 120_000L
        val resumed = PomodoroEngine.resume(paused, tResume)
        assertEquals(PomodoroStatus.RUNNING, resumed.status)
        assertEquals(tResume + 900_000L, resumed.endAtMillis)
        assertEquals(900_000L, resumed.effectiveRemainingMillis(tResume))
    }

    @Test
    fun four_completed_focus_sessions_trigger_long_break() {
        var state = PomodoroTimerState()
        for (session in 1..3) {
            state = PomodoroEngine.advanceAfterCompletion(state, session * 1000L)
            assertEquals(PomodoroSessionType.SHORT_BREAK, state.sessionType)
            assertEquals(session, state.completedFocusInCycle)

            state = PomodoroEngine.advanceAfterCompletion(state, session * 1000L + 500L)
            assertEquals(PomodoroSessionType.FOCUS, state.sessionType)
        }

        // 4th focus completion -> Long Break + cycle count resets to 0
        state = PomodoroEngine.advanceAfterCompletion(state, 5000L)
        assertEquals(PomodoroSessionType.LONG_BREAK, state.sessionType)
        assertEquals(0, state.completedFocusInCycle)
    }

    @Test
    fun completeIfDue_records_focus_session_with_linked_task_and_notifies() = runTest {
        val repo = InMemoryPomodoroRepository()
        val scheduler = FakePomodoroScheduler()
        val notifier = FakePomodoroNotifier()
        var clock = 1_700_000_000_000L

        LinkPomodoroTaskUseCase(repo) { clock }("task-42")
        StartPomodoroUseCase(repo, scheduler) { clock }()
        assertTrue(scheduler.scheduledEndAt != null)

        // Not expired yet
        val notDue = CompletePomodoroIfDueUseCase(repo, scheduler, notifier, { clock + 10_000L }, ZoneOffset.UTC)()
        assertNull(notDue)

        // Advance past 25 minutes (process recreation simulation via persisted repo state)
        clock += PomodoroSessionType.FOCUS.durationMillis
        val completed = CompletePomodoroIfDueUseCase(repo, scheduler, notifier, { clock }, ZoneOffset.UTC)()
        assertEquals(PomodoroSessionType.FOCUS, completed)
        assertEquals(listOf(PomodoroSessionType.FOCUS), notifier.notified)
        assertEquals(1, repo.recordedSessions.size)
        assertEquals("task-42", repo.recordedSessions.first().linkedTaskId)
        assertEquals(25, repo.recordedSessions.first().durationMinutes)

        val nextState = repo.observeTimerState().first()
        assertEquals(PomodoroSessionType.SHORT_BREAK, nextState.sessionType)
        assertEquals(PomodoroStatus.IDLE, nextState.status)
        assertFalse(nextState.isExpired(clock))
    }
}

private class InMemoryPomodoroRepository : PomodoroRepository {
    private val timerFlow = MutableStateFlow(PomodoroTimerState())
    val recordedSessions = mutableListOf<PomodoroSession>()
    private val sessionsFlow = MutableStateFlow<List<PomodoroSession>>(emptyList())

    override fun observeTimerState(): Flow<PomodoroTimerState> = timerFlow
    override suspend fun getTimerState(): PomodoroTimerState = timerFlow.value
    override suspend fun saveTimerState(state: PomodoroTimerState) { timerFlow.value = state }
    override suspend fun recordSession(session: PomodoroSession) {
        recordedSessions.add(session)
        sessionsFlow.value = recordedSessions.toList()
    }
    override fun observeSessionsForDate(date: String): Flow<List<PomodoroSession>> = sessionsFlow
    override fun observeSessionsInRange(startDate: String, endDate: String): Flow<List<PomodoroSession>> = sessionsFlow
}

private class FakePomodoroScheduler : PomodoroAlarmScheduler {
    var scheduledEndAt: Long? = null
    override fun schedule(endAtMillis: Long, sessionType: PomodoroSessionType) {
        scheduledEndAt = endAtMillis
    }
    override fun cancel() { scheduledEndAt = null }
}

private class FakePomodoroNotifier : PomodoroNotifier {
    val notified = mutableListOf<PomodoroSessionType>()
    override fun showSessionCompleted(completedType: PomodoroSessionType) {
        notified.add(completedType)
    }
}

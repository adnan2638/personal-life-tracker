package com.adnan.personallifetracker.feature.deepfocus.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deep Focus session lifecycle through the use cases: start validation and snapshotting,
 * explicit end, app-restart revalidation, and the reboot clear that guarantees the device can
 * never come back up locked.
 */
class DeepFocusSessionUseCasesTest {

    private val t0 = 1_700_000_000_000L
    private val blocked = setOf("com.social.distracting")
    private val allowed = setOf("com.notes.app")

    @Test
    fun start_requires_the_master_switch_to_be_on() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = false, blockedPackages = blocked),
        )

        val error = runCatching {
            StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.MINUTES_30)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull("no session may start while the feature is off", repo.getSession())
    }

    @Test
    fun start_requires_at_least_one_blocked_app() = runTest {
        val repo = FakeDeepFocusRepository(config = DeepFocusConfig(enabled = true))

        val error = runCatching {
            StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.MINUTES_30)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repo.getSession())
    }

    @Test
    fun start_snapshots_configuration_and_schedules_the_end_time() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked, allowedPackages = allowed),
        )

        val session = StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.HOUR_1)

        assertEquals(t0, session.startedAtEpochMillis)
        assertEquals(t0 + DeepFocusDuration.HOUR_1.durationMillis, session.endAtEpochMillis)
        assertEquals(blocked, session.blockedPackages)
        assertEquals(allowed, session.allowedPackages)
        assertEquals(session, repo.getSession())
        assertTrue(DeepFocusPolicy.isActive(session, t0 + 1_000L))
    }

    @Test
    fun end_session_clears_state_and_is_idempotent() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked),
        )
        StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.MINUTES_30)

        EndDeepFocusSessionUseCase(repo)()
        assertNull(repo.getSession())
        assertFalseBlocking(repo)

        // Ending again (e.g. notification action double-tap) must be a safe no-op.
        EndDeepFocusSessionUseCase(repo)()
        assertNull(repo.getSession())
    }

    @Test
    fun app_restart_revalidation_clears_an_expired_session_but_keeps_a_running_one() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked),
        )
        StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.MINUTES_30)

        // Restart while the session is still running: it survives and keeps protecting.
        RevalidateDeepFocusSessionUseCase(repo) { t0 + 60_000L }()
        assertTrue(repo.getSession() != null)

        // Restart after the end time: the stale session is cleared, nothing can stay locked.
        RevalidateDeepFocusSessionUseCase(repo) { t0 + 31 * 60_000L }()
        assertNull(repo.getSession())
        assertFalseBlocking(repo)
    }

    @Test
    fun reboot_clears_a_running_session_unconditionally() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked),
        )
        StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.HOUR_4)
        assertTrue(repo.getSession() != null)

        ClearDeepFocusSessionOnBootUseCase(repo)()

        assertNull("reboot must never leave the device locked", repo.getSession())
        assertFalseBlocking(repo)
        // Configuration survives the reboot; only the session is dropped.
        assertEquals(blocked, repo.getConfig().blockedPackages)
        assertTrue(repo.getConfig().enabled)
    }

    @Test
    fun duration_presets_stay_within_the_hard_cap() {
        DeepFocusDuration.entries.forEach { duration ->
            assertTrue(
                "${duration.name} exceeds the safety cap",
                duration.durationMillis <= DeepFocusDuration.MAX_SESSION_MILLIS,
            )
        }
        assertEquals(
            DeepFocusDuration.HOUR_4,
            DeepFocusDuration.fromMinutes(240),
        )
        assertNull(DeepFocusDuration.fromMinutes(45))
    }

    private suspend fun assertFalseBlocking(repo: FakeDeepFocusRepository) {
        val config = repo.getConfig()
        val session = repo.getSession()
        val anyBlocked = listOf("com.social.distracting", "com.any.app").any { pkg ->
            DeepFocusPolicy.shouldBlock(config.enabled, session, pkg, t0 + 60_000L, "com.adnan.personallifetracker")
        }
        assertTrue(!anyBlocked)
    }
}

private class FakeDeepFocusRepository(
    private val config: DeepFocusConfig = DeepFocusConfig(),
) : DeepFocusRepository {

    private val configFlow = MutableStateFlow(config)
    private val sessionFlow = MutableStateFlow<DeepFocusSession?>(null)

    override fun observeConfig(): Flow<DeepFocusConfig> = configFlow
    override fun observeSession(): Flow<DeepFocusSession?> = sessionFlow
    override suspend fun getConfig(): DeepFocusConfig = configFlow.value
    override suspend fun getSession(): DeepFocusSession? = sessionFlow.value

    override suspend fun setEnabled(enabled: Boolean) {
        configFlow.value = configFlow.value.copy(enabled = enabled)
    }

    override suspend fun setBlockedPackages(packages: Set<String>) {
        configFlow.value = configFlow.value.copy(blockedPackages = packages)
    }

    override suspend fun setAllowedPackages(packages: Set<String>) {
        configFlow.value = configFlow.value.copy(allowedPackages = packages)
    }

    override suspend fun saveSession(session: DeepFocusSession) {
        sessionFlow.value = session
    }

    override suspend fun clearSession() {
        sessionFlow.value = null
    }
}

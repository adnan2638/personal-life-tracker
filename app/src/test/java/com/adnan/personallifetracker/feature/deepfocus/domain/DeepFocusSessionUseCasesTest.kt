package com.adnan.personallifetracker.feature.deepfocus.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deep Focus session lifecycle through the use cases: start validation and snapshotting,
 * app-restart / process-death revalidation, and reboot recovery that preserves a still-running
 * session (full-session rule) while guaranteeing an expired one can never lock the device.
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
    fun app_restart_revalidation_clears_an_expired_session_but_keeps_a_running_one() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked),
        )
        StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.MINUTES_30)

        // Restart while the session is still running: it survives and keeps protecting.
        val clearedWhileRunning = RevalidateDeepFocusSessionUseCase(repo) { t0 + 60_000L }()
        assertFalse("a running session must never be cleared by recovery", clearedWhileRunning)
        assertTrue(repo.getSession() != null)

        // Restart after the end time: the stale session is cleared, nothing can stay locked.
        val clearedAfterEnd = RevalidateDeepFocusSessionUseCase(repo) { t0 + 31 * 60_000L }()
        assertTrue(clearedAfterEnd)
        assertNull(repo.getSession())
        assertFalseBlocking(repo)
    }

    @Test
    fun reboot_recovery_preserves_a_running_session_until_its_scheduled_end_time() = runTest {
        val repo = FakeDeepFocusRepository(
            config = DeepFocusConfig(enabled = true, blockedPackages = blocked),
        )
        StartDeepFocusSessionUseCase(repo) { t0 }(DeepFocusDuration.HOUR_4)
        val endAt = t0 + DeepFocusDuration.HOUR_4.durationMillis
        assertTrue(repo.getSession() != null)

        // Reboot mid-session: the session is preserved with its original end time — a
        // reboot must not silently end a valid session early (full-session rule).
        val clearedOnBoot = RevalidateDeepFocusSessionUseCase(repo) { t0 + 60_000L }()
        assertFalse(clearedOnBoot)
        assertEquals(endAt, repo.getSession()?.endAtEpochMillis)
        assertTrue(
            DeepFocusPolicy.shouldBlock(
                repo.getConfig().enabled,
                repo.getSession(),
                blocked.first(),
                t0 + 60_000L,
                "com.adnan.personallifetracker",
            ),
        )

        // Device was powered off past the scheduled end time: the session ended on schedule,
        // recovery clears it, and blocking decisions are all false — never a permanent lockout.
        val clearedAfterEnd = RevalidateDeepFocusSessionUseCase(repo) { endAt + 1L }()
        assertTrue(clearedAfterEnd)
        assertNull(repo.getSession())
        assertFalseBlocking(repo)

        // Configuration survives the reboot; only stale session state is dropped.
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

    override suspend fun toggleBlockedPackage(packageName: String) {
        val current = configFlow.value
        val nextBlocked = if (packageName in current.blockedPackages) {
            current.blockedPackages - packageName
        } else {
            current.blockedPackages + packageName
        }
        configFlow.value = current.copy(
            blockedPackages = nextBlocked,
            allowedPackages = if (packageName in nextBlocked) {
                current.allowedPackages - packageName
            } else {
                current.allowedPackages
            },
        )
    }

    override suspend fun toggleAllowedPackage(packageName: String) {
        val current = configFlow.value
        val nextAllowed = if (packageName in current.allowedPackages) {
            current.allowedPackages - packageName
        } else {
            current.allowedPackages + packageName
        }
        configFlow.value = current.copy(
            allowedPackages = nextAllowed,
            blockedPackages = if (packageName in nextAllowed) {
                current.blockedPackages - packageName
            } else {
                current.blockedPackages
            },
        )
    }

    override suspend fun saveSession(session: DeepFocusSession) {
        sessionFlow.value = session
    }

    override suspend fun clearSession() {
        sessionFlow.value = null
    }
}

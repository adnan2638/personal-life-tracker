package com.adnan.personallifetracker.feature.deepfocus.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusSession
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Verifies the real DataStore-backed Deep Focus repository: defaults, mutual exclusion of the
 * blocked/allowed lists, atomic toggles under concurrency (the read-modify-write race that
 * previously lost rapid picker taps), own-package exclusion, session round-trip, and
 * persistence across a simulated process restart (second instance over the same file).
 */
class DataStoreDeepFocusRepositoryTest {

    private val ownPackage = "com.adnan.personallifetracker"

    private lateinit var tempDir: File
    private val activeScopes = mutableListOf<CoroutineScope>()

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("deep_focus_prefs_test").toFile()
    }

    /** Simulates process death: cancel AND join so the per-file registration is released. */
    private suspend fun simulateProcessDeath() {
        activeScopes.forEach { scope -> scope.cancel() }
        activeScopes.forEach { scope -> scope.coroutineContext.job.join() }
        activeScopes.clear()
    }

    @After
    fun tearDown() {
        activeScopes.forEach { scope -> scope.cancel() }
        activeScopes.clear()
        tempDir.deleteRecursively()
    }

    private fun storeFile(): File = File(tempDir, "app_preferences.preferences_pb")

    private fun newRepository(file: File = storeFile()): DataStoreDeepFocusRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        activeScopes.add(scope)
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) { file }
        return DataStoreDeepFocusRepository(dataStore)
    }

    @Test
    fun fresh_store_defaults_to_disabled_with_empty_lists_and_no_session() = runTest {
        val repo = newRepository()

        val config = repo.getConfig()
        assertFalse(config.enabled)
        assertTrue(config.blockedPackages.isEmpty())
        assertTrue(config.allowedPackages.isEmpty())
        assertNull(repo.getSession())
    }

    @Test
    fun blocked_and_allowed_lists_are_mutually_exclusive() = runTest {
        val repo = newRepository()

        repo.setBlockedPackages(setOf("com.a.app", "com.b.app"))
        repo.setAllowedPackages(setOf("com.b.app", "com.c.app"))

        val config = repo.getConfig()
        assertEquals(setOf("com.a.app"), config.blockedPackages)
        assertEquals(setOf("com.b.app", "com.c.app"), config.allowedPackages)

        // Moving it back removes it from Allowed in the same write.
        repo.setBlockedPackages(setOf("com.a.app", "com.b.app"))
        val moved = repo.getConfig()
        assertEquals(setOf("com.a.app", "com.b.app"), moved.blockedPackages)
        assertEquals(setOf("com.c.app"), moved.allowedPackages)
    }

    @Test
    fun own_package_is_never_stored_in_either_list_or_a_session() = runTest {
        val repo = newRepository()

        repo.setBlockedPackages(setOf(ownPackage, "com.distracting.app"))
        repo.setAllowedPackages(setOf(ownPackage, "com.notes.app"))
        repo.toggleBlockedPackage(ownPackage)
        repo.toggleAllowedPackage(ownPackage)

        val config = repo.getConfig()
        assertFalse(ownPackage in config.blockedPackages)
        assertFalse(ownPackage in config.allowedPackages)
        assertEquals(setOf("com.distracting.app"), config.blockedPackages)

        repo.saveSession(
            DeepFocusSession(
                startedAtEpochMillis = 1_000L,
                endAtEpochMillis = 2_000L,
                blockedPackages = setOf(ownPackage, "com.distracting.app"),
                allowedPackages = setOf(ownPackage),
            ),
        )
        val session = repo.getSession()
        assertEquals(setOf("com.distracting.app"), session?.blockedPackages)
        assertTrue(session?.allowedPackages?.isEmpty() == true)
    }

    @Test
    fun toggles_move_packages_between_lists_atomically() = runTest {
        val repo = newRepository()

        repo.toggleBlockedPackage("com.a.app")
        repo.toggleBlockedPackage("com.b.app")
        repo.toggleAllowedPackage("com.a.app")

        var config = repo.getConfig()
        assertEquals(setOf("com.b.app"), config.blockedPackages)
        assertEquals(setOf("com.a.app"), config.allowedPackages)

        // Toggling off does not resurrect the opposite list entry.
        repo.toggleAllowedPackage("com.a.app")
        config = repo.getConfig()
        assertTrue(config.allowedPackages.isEmpty())
        assertEquals(setOf("com.b.app"), config.blockedPackages)
    }

    @Test
    fun concurrent_toggles_of_distinct_packages_do_not_lose_updates() = runTest {
        val repo = newRepository()
        val packages = (1..16).map { "com.app.$it" }

        // All toggles race on the same DataStore; each must land exactly once because the
        // read-modify-write runs inside a single serialized DataStore transaction.
        packages.map { pkg ->
            async(Dispatchers.Default) { repo.toggleBlockedPackage(pkg) }
        }.awaitAll()

        val config = repo.getConfig()
        assertEquals(packages.toSet(), config.blockedPackages)
        assertTrue((config.blockedPackages intersect config.allowedPackages).isEmpty())
    }

    @Test
    fun session_round_trips_and_clears_without_touching_configuration() = runTest {
        val repo = newRepository()
        repo.setEnabled(true)
        repo.setBlockedPackages(setOf("com.distracting.app"))

        val session = DeepFocusSession(
            startedAtEpochMillis = 10_000L,
            endAtEpochMillis = 20_000L,
            blockedPackages = setOf("com.distracting.app"),
            allowedPackages = setOf("com.notes.app"),
        )
        repo.saveSession(session)
        assertEquals(session, repo.getSession())

        repo.clearSession()
        assertNull(repo.getSession())
        val config = repo.getConfig()
        assertTrue(config.enabled)
        assertEquals(setOf("com.distracting.app"), config.blockedPackages)
    }

    @Test
    fun configuration_and_session_survive_a_process_restart() = runTest {
        val first = newRepository()
        first.setEnabled(true)
        first.setBlockedPackages(setOf("com.distracting.app"))
        first.saveSession(
            DeepFocusSession(
                startedAtEpochMillis = 10_000L,
                endAtEpochMillis = 20_000L,
                blockedPackages = setOf("com.distracting.app"),
                allowedPackages = emptySet(),
            ),
        )
        simulateProcessDeath()

        val second = newRepository()
        val config = second.getConfig()
        assertTrue(config.enabled)
        assertEquals(setOf("com.distracting.app"), config.blockedPackages)
        assertEquals(20_000L, second.getSession()?.endAtEpochMillis)
    }
}

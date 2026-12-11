package com.adnan.personallifetracker.feature.quran.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPolicy
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
 * Verifies the real DataStore-backed repository: defaults, read-your-writes, the onboarding
 * marker lifecycle, and — via a second repository instance over the same file — that the
 * preference actually survives a process restart (persistence across restarts/upgrades).
 */
class DataStoreDailySurahPreferencesRepositoryTest {

    private lateinit var tempDir: File
    private val activeScopes = mutableListOf<CoroutineScope>()

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("daily_surah_prefs_test").toFile()
    }

    /**
     * Simulates process death: cancels every live DataStore scope and then JOINS each
     * scope's job so cancellation has fully completed. DataStore releases its per-file
     * active-instance registration as part of scope-job completion (the exact mechanism the
     * "multiple DataStores active for the same file" error points at), so joining — not just
     * cancelling — makes reopening the same file deterministic instead of racing the
     * asynchronous teardown on a loaded CI machine.
     */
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

    private fun newRepository(file: File = storeFile()): DataStoreDailySurahPreferencesRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        activeScopes.add(scope)
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) { file }
        return DataStoreDailySurahPreferencesRepository(dataStore)
    }

    @Test
    fun fresh_store_is_undecided_and_resolves_to_the_existing_user_default() = runTest {
        val state = newRepository().getState()

        assertNull(state.enabled)
        assertFalse(state.onboardingPending)
        // Absent key + no pending marker = existing user retaining default-enabled behavior.
        assertTrue(DailySurahPolicy.effectiveEnabled(state))
        assertFalse(DailySurahPolicy.shouldPrompt(state))
    }

    @Test
    fun disabled_choice_is_readable_immediately_on_the_same_instance() = runTest {
        val repo = newRepository()

        repo.setEnabled(false)
        val state = repo.getState()

        assertEquals(false, state.enabled)
        assertFalse("choosing resolves the onboarding marker", state.onboardingPending)
        assertFalse(DailySurahPolicy.effectiveEnabled(state))
    }

    @Test
    fun onboarding_pending_marker_drives_the_prompt_until_a_choice_is_stored() = runTest {
        val repo = newRepository()

        repo.setOnboardingPending(true)
        val pendingState = repo.getState()
        assertTrue(pendingState.onboardingPending)
        assertNull(pendingState.enabled)
        assertTrue(DailySurahPolicy.shouldPrompt(pendingState))

        // User taps "Enable": stored value set, marker cleared, prompt gone.
        repo.setEnabled(true)
        val chosenState = repo.getState()
        assertEquals(true, chosenState.enabled)
        assertFalse(chosenState.onboardingPending)
        assertFalse(DailySurahPolicy.shouldPrompt(chosenState))
    }

    @Test
    fun stored_choice_survives_a_repository_restart_over_the_same_file() = runTest {
        val file = storeFile()

        // First process: the user turns the feature OFF.
        newRepository(file).setEnabled(false)
        simulateProcessDeath()

        // "Restart": a brand-new repository instance over the same underlying file.
        val restarted = newRepository(file).getState()

        assertEquals(false, restarted.enabled)
        assertFalse(DailySurahPolicy.effectiveEnabled(restarted))
        assertFalse(DailySurahPolicy.shouldPrompt(restarted))
    }

    @Test
    fun pending_marker_survives_a_restart_so_the_prompt_is_never_lost() = runTest {
        val file = storeFile()

        // New user completed profile onboarding; process dies before the Surah choice.
        newRepository(file).setOnboardingPending(true)
        simulateProcessDeath()

        val restarted = newRepository(file).getState()

        assertTrue("prompt reappears after restart", DailySurahPolicy.shouldPrompt(restarted))
    }
}

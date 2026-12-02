package com.adnan.personallifetracker.feature.whatsnew.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryWhatsNewPreferencesRepository(
    initialVersion: String? = null,
) : WhatsNewPreferencesRepository {
    private val stored = MutableStateFlow(initialVersion)

    override fun observeLastSeenVersion(): Flow<String?> = stored

    override suspend fun getLastSeenVersion(): String? = stored.value

    override suspend fun setLastSeenVersion(versionName: String) {
        stored.value = versionName
    }
}

private class FakeAppVersionProvider(
    override var versionName: String,
    override var versionCode: Long = 1L,
) : InstalledAppVersionProvider

class WhatsNewUseCasesTest {

    // ── Version Comparison ──────────────────────────────────────────────────

    @Test
    fun version_comparator_orders_semantic_versions_accurately() {
        assertTrue(AppVersionComparator.isNewer("0.2.0", "0.1.0"))
        assertTrue(AppVersionComparator.isNewer("1.0.0", "0.9.9"))
        assertTrue(AppVersionComparator.isNewer("0.2.1", "0.2.0"))
        assertTrue(AppVersionComparator.isNewer("0.10.0", "0.2.0"))

        assertFalse(AppVersionComparator.isNewer("0.2.0", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("0.2", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("0.1.0", "0.2.0"))
    }

    @Test
    fun version_comparator_handles_suffixes_and_rejects_invalid_strings() {
        assertEquals(0, AppVersionComparator.compare("0.2.0-debug", "0.2.0"))
        assertEquals(0, AppVersionComparator.compare("0.2.0+42", "0.2.0"))
        assertTrue(AppVersionComparator.isNewer("0.2.0-rc1", "0.1.9"))

        assertNull(AppVersionComparator.compare("", "0.1.0"))
        assertNull(AppVersionComparator.compare("abc", "0.1.0"))
        assertFalse(AppVersionComparator.isNewer("invalid", "0.1.0"))
        assertFalse(AppVersionComparator.isNewer("0.2.0", "invalid"))
    }

    // ── First Installation Behavior ─────────────────────────────────────────

    @Test
    fun first_installation_records_current_version_and_does_not_show_whats_new() = runTest {
        val prefs = InMemoryWhatsNewPreferencesRepository(initialVersion = null)
        val versionProvider = FakeAppVersionProvider(versionName = "0.2.0", versionCode = 2L)
        val evaluate = EvaluateWhatsNewOnLaunchUseCase(prefs, versionProvider)

        val firstDecision = evaluate()
        assertEquals(WhatsNewLaunchDecision.FirstInstallRecorded("0.2.0"), firstDecision)
        assertEquals("0.2.0", prefs.getLastSeenVersion())

        // Subsequent launch on the same version continues not showing What's New.
        val secondDecision = evaluate()
        assertEquals(WhatsNewLaunchDecision.DoNotShow, secondDecision)
    }

    // ── New-Version Detection & Same-Version Dismissal ──────────────────────

    @Test
    fun upgrade_from_older_version_shows_whats_new_once_until_dismissed() = runTest {
        val prefs = InMemoryWhatsNewPreferencesRepository(initialVersion = "0.1.0")
        val versionProvider = FakeAppVersionProvider(versionName = "0.2.0", versionCode = 2L)
        val evaluate = EvaluateWhatsNewOnLaunchUseCase(prefs, versionProvider)
        val dismiss = DismissWhatsNewUseCase(prefs)

        val upgradeDecision = evaluate()
        assertTrue(upgradeDecision is WhatsNewLaunchDecision.Show)
        val shownNote = (upgradeDecision as WhatsNewLaunchDecision.Show).releaseNote
        assertEquals("0.2.0", shownNote.versionName)
        assertTrue(shownNote.title.isNotBlank())
        assertTrue(shownNote.highlights.isNotEmpty())

        // User dismisses What's New
        dismiss(shownNote.versionName)
        assertEquals("0.2.0", prefs.getLastSeenVersion())

        // Relaunching the same version does NOT show What's New again
        assertEquals(WhatsNewLaunchDecision.DoNotShow, evaluate())
        assertEquals(WhatsNewLaunchDecision.DoNotShow, evaluate())
    }

    // ── Subsequent App Update Behavior ──────────────────────────────────────

    @Test
    fun subsequent_update_after_first_install_or_previous_dismissal_shows_new_release() = runTest {
        val prefs = InMemoryWhatsNewPreferencesRepository(initialVersion = null)
        val versionProvider = FakeAppVersionProvider(versionName = "0.1.0", versionCode = 1L)
        val evaluate = EvaluateWhatsNewOnLaunchUseCase(prefs, versionProvider)
        val dismiss = DismissWhatsNewUseCase(prefs)

        // Fresh install on 0.1.0: silent baseline recorded
        assertEquals(WhatsNewLaunchDecision.FirstInstallRecorded("0.1.0"), evaluate())

        // App updates to 0.2.0: What's New is shown
        versionProvider.versionName = "0.2.0"
        versionProvider.versionCode = 2L
        val afterUpdate = evaluate()
        assertTrue(afterUpdate is WhatsNewLaunchDecision.Show)
        assertEquals("0.2.0", (afterUpdate as WhatsNewLaunchDecision.Show).releaseNote.versionName)

        // Dismissed on 0.2.0 -> stays dismissed
        dismiss("0.2.0")
        assertEquals(WhatsNewLaunchDecision.DoNotShow, evaluate())
    }

    @Test
    fun downgrade_or_unlisted_version_does_not_crash_or_spam() = runTest {
        val prefs = InMemoryWhatsNewPreferencesRepository(initialVersion = "0.2.0")
        val versionProvider = FakeAppVersionProvider(versionName = "0.1.0", versionCode = 1L)
        val evaluate = EvaluateWhatsNewOnLaunchUseCase(prefs, versionProvider)

        // Older version than lastSeen -> DoNotShow
        assertEquals(WhatsNewLaunchDecision.DoNotShow, evaluate())

        // Uncatalogued newer version -> advances baseline silently and returns DoNotShow
        versionProvider.versionName = "9.9.9"
        assertEquals(WhatsNewLaunchDecision.DoNotShow, evaluate())
        assertEquals("9.9.9", prefs.getLastSeenVersion())
    }
}

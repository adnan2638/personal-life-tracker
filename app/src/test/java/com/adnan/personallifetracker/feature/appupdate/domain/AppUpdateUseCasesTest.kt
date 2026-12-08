package com.adnan.personallifetracker.feature.appupdate.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeLatestReleaseSource(
    private val result: () -> AvailableRelease,
) : LatestReleaseSource {
    override suspend fun fetchLatestRelease(): AvailableRelease = result()
}

private class FakeAppUpdatePreferences(
    initialPrompted: String? = null,
    initialCheckedAt: Long? = null,
) : AppUpdatePreferencesRepository {
    private val prompted = MutableStateFlow(initialPrompted)
    private val checkedAt = MutableStateFlow(initialCheckedAt)

    override fun observeLastPromptedVersion(): Flow<String?> = prompted
    override suspend fun getLastPromptedVersion(): String? = prompted.value
    override suspend fun setLastPromptedVersion(versionName: String) {
        prompted.value = versionName
    }

    override suspend fun getLastCheckedAtMillis(): Long? = checkedAt.value
    override suspend fun setLastCheckedAtMillis(epochMillis: Long) {
        checkedAt.value = epochMillis
    }
}

private class FakeInstalledVersion(override val versionName: String) : com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider {
    override val versionCode: Long = 1L
}

private fun release(version: String, tag: String = "v$version") = AvailableRelease(
    versionName = version,
    tagName = tag,
    releaseName = "Release $version",
    notes = null,
    downloadUrl = "https://github.com/adnan2638/personal-life-tracker/releases/tag/$tag",
    releaseUrl = "https://github.com/adnan2638/personal-life-tracker/releases/tag/$tag",
    publishedAt = "2026-12-08T00:00:00Z",
    isDirectApkAsset = false,
)

class AppUpdateUseCasesTest {

    // ── Tag parsing ─────────────────────────────────────────────────────────

    @Test
    fun release_version_parser_accepts_v_prefixed_tags_only_when_numeric() {
        assertEquals("0.4.0", ReleaseVersionParser.fromTag("v0.4.0"))
        assertEquals("0.4.0", ReleaseVersionParser.fromTag("0.4.0"))
        assertEquals("1.2", ReleaseVersionParser.fromTag(" V1.2 "))
        assertNull(ReleaseVersionParser.fromTag("release-2026"))
        assertNull(ReleaseVersionParser.fromTag("vNext"))
        assertNull(ReleaseVersionParser.fromTag(""))
    }

    // ── Update availability ────────────────────────────────────────────────

    @Test
    fun newer_published_release_is_an_update() {
        assertTrue(AppUpdatePolicy.isUpdateAvailable("0.4.0", release("0.5.0")))
        assertTrue(AppUpdatePolicy.isUpdateAvailable("0.4", release("0.4.1")))
        assertFalse(AppUpdatePolicy.isUpdateAvailable("0.4.0", release("0.4.0")))
        assertFalse(AppUpdatePolicy.isUpdateAvailable("0.4.0", release("0.3.9")))
        assertFalse(AppUpdatePolicy.isUpdateAvailable("0.4.0-debug", release("0.4.0")))
    }

    @Test
    fun major_jump_detection_uses_minor_distance_and_major_change() {
        assertTrue(AppUpdatePolicy.isMajorJump("0.1.0", "0.4.0"))
        assertTrue(AppUpdatePolicy.isMajorJump("0.1.0", "1.0.0"))
        assertFalse(AppUpdatePolicy.isMajorJump("0.1.0", "0.3.9"))
        assertFalse(AppUpdatePolicy.isMajorJump("0.4.0", "0.5.0"))
        assertFalse(AppUpdatePolicy.isMajorJump("not-a-version", "1.0.0"))
    }

    // ── Check use case: honest outcomes ────────────────────────────────────

    @Test
    fun check_reports_update_available_with_release_metadata() = runTest {
        val useCase = CheckForAppUpdateUseCase(
            releaseSource = FakeLatestReleaseSource { release("0.5.0") },
            versionProvider = FakeInstalledVersion("0.4.0"),
        )

        val result = useCase.invoke()

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        result as UpdateCheckResult.UpdateAvailable
        assertEquals("0.5.0", result.release.versionName)
        assertEquals("0.4.0", result.installedVersionName)
    }

    @Test
    fun check_reports_up_to_date_when_release_is_not_newer() = runTest {
        val useCase = CheckForAppUpdateUseCase(
            releaseSource = FakeLatestReleaseSource { release("0.4.0") },
            versionProvider = FakeInstalledVersion("0.4.0"),
        )

        val result = useCase.invoke()

        assertTrue(result is UpdateCheckResult.UpToDate)
        assertEquals("0.4.0", (result as UpdateCheckResult.UpToDate).latestVersionName)
    }

    @Test
    fun check_reports_each_transport_failure_instead_of_up_to_date() = runTest {
        val reasons = listOf(
            UpdateCheckFailure.NETWORK_UNAVAILABLE,
            UpdateCheckFailure.HTTP_ERROR,
            UpdateCheckFailure.RATE_LIMITED,
            UpdateCheckFailure.NO_PUBLIC_RELEASES,
            UpdateCheckFailure.MALFORMED_RESPONSE,
        )

        reasons.forEach { reason ->
            val useCase = CheckForAppUpdateUseCase(
                releaseSource = FakeLatestReleaseSource {
                    throw UpdateSourceException(reason, "simulated")
                },
                versionProvider = FakeInstalledVersion("0.4.0"),
            )

            val result = useCase.invoke()

            assertTrue("expected failure for $reason", result is UpdateCheckResult.Failed)
            assertEquals(reason, (result as UpdateCheckResult.Failed).reason)
        }
    }

    @Test
    fun check_never_claims_up_to_date_for_unparseable_installed_version() = runTest {
        val useCase = CheckForAppUpdateUseCase(
            releaseSource = FakeLatestReleaseSource { release("0.5.0") },
            versionProvider = FakeInstalledVersion("dev-build"),
        )

        val result = useCase.invoke()

        assertTrue(result is UpdateCheckResult.Failed)
    }

    // ── Launch prompt policy ────────────────────────────────────────────────

    @Test
    fun launch_prompt_requires_major_jump_and_is_not_repeated_for_same_release() {
        val available = UpdateCheckResult.UpdateAvailable(release("0.5.0"), "0.1.0")
        val now = 1_000_000_000_000L
        val day = EvaluateUpdatePromptOnLaunchUseCase.DEFAULT_MIN_CHECK_INTERVAL_MILLIS

        assertTrue(
            AppUpdatePolicy.shouldPromptOnLaunch(
                result = available,
                lastPromptedVersion = null,
                lastCheckedAtMillis = now - day - 1,
                nowMillis = now,
                minCheckIntervalMillis = day,
            ),
        )
        assertFalse(
            "same release already offered",
            AppUpdatePolicy.shouldPromptOnLaunch(
                result = available,
                lastPromptedVersion = "0.5.0",
                lastCheckedAtMillis = now - day - 1,
                nowMillis = now,
                minCheckIntervalMillis = day,
            ),
        )
        assertFalse(
            "checked too recently",
            AppUpdatePolicy.shouldPromptOnLaunch(
                result = available,
                lastPromptedVersion = null,
                lastCheckedAtMillis = now - 1000,
                nowMillis = now,
                minCheckIntervalMillis = day,
            ),
        )
        assertFalse(
            "single point release is not a jump",
            AppUpdatePolicy.shouldPromptOnLaunch(
                result = UpdateCheckResult.UpdateAvailable(release("0.1.1"), "0.1.0"),
                lastPromptedVersion = null,
                lastCheckedAtMillis = null,
                nowMillis = now,
                minCheckIntervalMillis = day,
            ),
        )
    }

    @Test
    fun launch_evaluation_records_check_and_prompted_version() = runTest {
        val preferences = FakeAppUpdatePreferences()
        val now = 1_700_000_000_000L
        val useCase = EvaluateUpdatePromptOnLaunchUseCase(
            preferences = preferences,
            checkForUpdate = CheckForAppUpdateUseCase(
                releaseSource = FakeLatestReleaseSource { release("1.0.0") },
                versionProvider = FakeInstalledVersion("0.4.0"),
            ),
            nowMillis = { now },
        )

        val prompted = useCase.invoke()

        assertEquals("1.0.0", prompted?.versionName)
        assertEquals("1.0.0", preferences.getLastPromptedVersion())
        assertEquals(now, preferences.getLastCheckedAtMillis())

        // A second launch within the interval must not prompt again, and must not hit the source.
        val quiet = EvaluateUpdatePromptOnLaunchUseCase(
            preferences = preferences,
            checkForUpdate = CheckForAppUpdateUseCase(
                releaseSource = FakeLatestReleaseSource { error("source must not be consulted") },
                versionProvider = FakeInstalledVersion("0.4.0"),
            ),
            nowMillis = { now + 1_000L },
        ).invoke()

        assertNull(quiet)
    }

    @Test
    fun launch_evaluation_stays_silent_when_check_fails() = runTest {
        val preferences = FakeAppUpdatePreferences()
        val prompted = EvaluateUpdatePromptOnLaunchUseCase(
            preferences = preferences,
            checkForUpdate = CheckForAppUpdateUseCase(
                releaseSource = FakeLatestReleaseSource {
                    throw UpdateSourceException(UpdateCheckFailure.NETWORK_UNAVAILABLE)
                },
                versionProvider = FakeInstalledVersion("0.4.0"),
            ),
            nowMillis = { 1L },
        ).invoke()

        assertNull(prompted)
        assertNull(preferences.getLastPromptedVersion())
    }
}

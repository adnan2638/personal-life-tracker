package com.adnan.personallifetracker.feature.appupdate.data

import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckFailure
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateSourceException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixture-shaped GitHub `releases/latest` payloads. These pin the exact fields the app reads so a
 * future GitHub response change fails loudly in unit tests instead of silently at runtime.
 */
class GitHubReleaseJsonParserTest {

    @Test
    fun parses_apk_asset_release_and_prefers_direct_apk_download() {
        val json = """
            {
              "tag_name": "v0.4.0",
              "name": "Reliable Reminders follow-up",
              "body": "  Fixes alarm re-arming.  ",
              "html_url": "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.4.0",
              "published_at": "2026-12-08T09:30:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt"
                },
                {
                  "name": "PersonalLifeTracker-0.4.0.apk",
                  "browser_download_url": "https://example.com/PersonalLifeTracker-0.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(json)

        assertEquals("0.4.0", release.versionName)
        assertEquals("v0.4.0", release.tagName)
        assertEquals("Reliable Reminders follow-up", release.releaseName)
        assertEquals("Fixes alarm re-arming.", release.notes)
        assertEquals("https://example.com/PersonalLifeTracker-0.4.0.apk", release.downloadUrl)
        assertTrue(release.isDirectApkAsset)
        assertEquals("2026-12-08T09:30:00Z", release.publishedAt)
    }

    @Test
    fun falls_back_to_release_page_when_no_apk_asset_is_published() {
        val json = """
            {
              "tag_name": "0.5",
              "name": "",
              "body": "",
              "html_url": "https://github.com/adnan2638/personal-life-tracker/releases/tag/0.5",
              "assets": []
            }
        """.trimIndent()

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(json)

        assertEquals("0.5", release.versionName)
        assertNull(release.releaseName)
        assertNull(release.notes)
        assertFalse(release.isDirectApkAsset)
        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/tag/0.5",
            release.downloadUrl,
        )
    }

    @Test
    fun rejects_draft_and_prerelease_payloads() {
        listOf(
            """{"tag_name":"v1.0.0","draft":true,"html_url":"https://x"}""",
            """{"tag_name":"v1.0.0","prerelease":true,"html_url":"https://x"}""",
        ).forEach { json ->
            val error = runCatching { GitHubReleaseJsonParser.parseLatestStableRelease(json) }
                .exceptionOrNull()
            assertTrue(error is UpdateSourceException)
            assertTrue(error is UpdateSourceException)
            assertEquals(UpdateCheckFailure.NO_PUBLIC_RELEASES, (error as UpdateSourceException).reason)
        }
    }

    @Test
    fun rejects_non_version_tags_and_non_release_bodies() {
        val badTag = runCatching {
            GitHubReleaseJsonParser.parseLatestStableRelease(
                """{"tag_name":"nightly-2026-12-08","html_url":"https://x"}""",
            )
        }.exceptionOrNull()
        assertTrue(badTag is UpdateSourceException)
        assertEquals(
            UpdateCheckFailure.MALFORMED_RESPONSE,
            (badTag as UpdateSourceException).reason,
        )

        val badBody = runCatching {
            GitHubReleaseJsonParser.parseLatestStableRelease("<html>rate limited</html>")
        }.exceptionOrNull()
        assertTrue(badBody is UpdateSourceException)
        assertEquals(
            UpdateCheckFailure.MALFORMED_RESPONSE,
            (badBody as UpdateSourceException).reason,
        )
    }

    @Test
    fun json_null_fields_are_treated_as_absent_not_as_the_string_null() {
        val json = """
            {
              "tag_name": "v0.6.0",
              "name": null,
              "body": null,
              "html_url": "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.6.0",
              "published_at": null,
              "assets": [
                { "name": "app.apk", "browser_download_url": null }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(json)

        assertEquals("0.6.0", release.versionName)
        assertNull(release.releaseName)
        assertNull(release.notes)
        assertNull(release.publishedAt)
        // The APK asset has no download URL, so the release page is used instead of "null".
        assertFalse(release.isDirectApkAsset)
        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.6.0",
            release.downloadUrl,
        )
    }

    @Test
    fun rejects_release_without_any_installable_location() {
        val error = runCatching {
            GitHubReleaseJsonParser.parseLatestStableRelease(
                """{"tag_name":"v1.0.0","assets":[]}""",
            )
        }.exceptionOrNull()

        assertTrue(error is UpdateSourceException)
        assertEquals(UpdateCheckFailure.MALFORMED_RESPONSE, (error as UpdateSourceException).reason)
    }
}

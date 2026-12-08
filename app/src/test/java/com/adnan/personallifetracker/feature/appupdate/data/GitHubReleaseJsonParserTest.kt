package com.adnan.personallifetracker.feature.appupdate.data

import com.adnan.personallifetracker.feature.appupdate.domain.TrustedUpdateUrls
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

    private val releasePage =
        "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.4.0"
    private val apkAsset =
        "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/PersonalLifeTracker-0.4.0.apk"

    @Test
    fun parses_apk_asset_release_and_prefers_direct_apk_download() {
        val json = """
            {
              "tag_name": "v0.4.0",
              "name": "Reliable Reminders follow-up",
              "body": "  Fixes alarm re-arming.  ",
              "html_url": "$releasePage",
              "published_at": "2026-12-08T09:30:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/notes.txt"
                },
                {
                  "name": "PersonalLifeTracker-0.4.0.apk",
                  "browser_download_url": "$apkAsset"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(json)

        assertEquals("0.4.0", release.versionName)
        assertEquals("v0.4.0", release.tagName)
        assertEquals("Reliable Reminders follow-up", release.releaseName)
        assertEquals("Fixes alarm re-arming.", release.notes)
        assertEquals(apkAsset, release.downloadUrl)
        assertEquals(releasePage, release.releaseUrl)
        assertTrue(release.isDirectApkAsset)
        assertEquals("2026-12-08T09:30:00Z", release.publishedAt)
    }

    @Test
    fun apk_selection_is_independent_of_the_asset_array_order() {
        val assets = listOf(
            assetJson(
                "PersonalLifeTracker-0.4.0-arm64-v8a.apk",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/PersonalLifeTracker-0.4.0-arm64-v8a.apk",
            ),
            assetJson(
                "PersonalLifeTracker-0.4.0-universal.apk",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/PersonalLifeTracker-0.4.0-universal.apk",
            ),
            assetJson(
                "PersonalLifeTracker-0.3.9.apk",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.3.9/PersonalLifeTracker-0.3.9.apk",
            ),
            assetJson(
                "checksums.txt",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/checksums.txt",
            ),
        )

        val forward = GitHubReleaseJsonParser.parseLatestStableRelease(releaseJson(assets))
        val reversed = GitHubReleaseJsonParser.parseLatestStableRelease(releaseJson(assets.reversed()))

        val expected =
            "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/PersonalLifeTracker-0.4.0-universal.apk"
        assertEquals(expected, forward.downloadUrl)
        assertEquals(expected, reversed.downloadUrl)
        assertTrue(forward.isDirectApkAsset)
        assertTrue(reversed.isDirectApkAsset)
    }

    @Test
    fun prefers_the_asset_named_for_the_release_over_an_unversioned_apk() {
        val assets = listOf(
            assetJson(
                "app-release.apk",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/app-release.apk",
            ),
            assetJson(
                "Tracker-0.4.0.apk",
                "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/Tracker-0.4.0.apk",
            ),
        )

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(releaseJson(assets))

        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/Tracker-0.4.0.apk",
            release.downloadUrl,
        )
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
    fun ignores_untrusted_apk_assets_and_uses_the_trusted_release_page() {
        val assets = listOf(
            assetJson(
                "PersonalLifeTracker-0.4.0.apk",
                "https://downloads.example.com/PersonalLifeTracker-0.4.0.apk",
            ),
            assetJson(
                "PersonalLifeTracker-0.4.0-http.apk",
                "http://github.com/adnan2638/personal-life-tracker/releases/download/v0.4.0/app.apk",
            ),
        )

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(releaseJson(assets))

        assertFalse(release.isDirectApkAsset)
        assertEquals(releasePage, release.downloadUrl)
        assertTrue(TrustedUpdateUrls.isTrusted(release.downloadUrl))
    }

    @Test
    fun replaces_an_untrusted_html_url_with_the_canonical_trusted_release_page() {
        val json = """
            {
              "tag_name": "v0.5.0",
              "html_url": "https://phishing.example/adnan2638/personal-life-tracker/releases",
              "assets": []
            }
        """.trimIndent()

        val release = GitHubReleaseJsonParser.parseLatestStableRelease(json)

        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.5.0",
            release.releaseUrl,
        )
        assertEquals(release.releaseUrl, release.downloadUrl)
        assertFalse(release.isDirectApkAsset)
        assertTrue(TrustedUpdateUrls.isTrusted(release.downloadUrl))
    }

    @Test
    fun drafts_and_prereleases_are_never_offered_as_stable() {
        listOf(
            """{"tag_name":"v1.0.0","draft":true,"html_url":"https://github.com/adnan2638/personal-life-tracker/releases/tag/v1.0.0"}""",
            """{"tag_name":"v1.0.0","prerelease":true,"html_url":"https://github.com/adnan2638/personal-life-tracker/releases/tag/v1.0.0"}""",
        ).forEach { json ->
            val error = runCatching { GitHubReleaseJsonParser.parseLatestStableRelease(json) }
                .exceptionOrNull()
            assertTrue("expected UpdateSourceException for $json", error is UpdateSourceException)
            assertEquals(
                UpdateCheckFailure.NO_PUBLIC_RELEASES,
                (error as UpdateSourceException).reason,
            )
        }
    }

    @Test
    fun rejects_non_version_tags_and_non_release_bodies() {
        val badTag = runCatching {
            GitHubReleaseJsonParser.parseLatestStableRelease(
                """{"tag_name":"nightly-2026-12-08","html_url":"https://github.com/adnan2638/personal-life-tracker/releases/tag/nightly"}""",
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
              "html_url": null,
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
        // The APK asset has no download URL, so the canonical release page is used instead of "null".
        assertFalse(release.isDirectApkAsset)
        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/tag/v0.6.0",
            release.downloadUrl,
        )
    }

    @Test
    fun release_without_any_urls_falls_back_to_the_canonical_release_page() {
        val release = GitHubReleaseJsonParser.parseLatestStableRelease(
            """{"tag_name":"v1.0.0","assets":[]}""",
        )

        assertEquals(
            "https://github.com/adnan2638/personal-life-tracker/releases/tag/v1.0.0",
            release.downloadUrl,
        )
        assertEquals(release.downloadUrl, release.releaseUrl)
        assertFalse(release.isDirectApkAsset)
    }

    private fun releaseJson(assets: List<String>): String = """
        {
          "tag_name": "v0.4.0",
          "name": "Release 0.4.0",
          "html_url": "$releasePage",
          "draft": false,
          "prerelease": false,
          "assets": [${assets.joinToString(",")}]
        }
    """.trimIndent()

    private fun assetJson(name: String, url: String): String = """
        { "name": "$name", "browser_download_url": "$url" }
    """.trimIndent()
}

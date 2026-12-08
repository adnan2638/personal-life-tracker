package com.adnan.personallifetracker.feature.appupdate.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The updater consumes public HTTP metadata, so URL trust is a security boundary: these tests pin
 * exactly which links are allowed to reach the user's browser.
 */
class TrustedUpdateUrlsTest {

    private val repoBase = "https://github.com/adnan2638/personal-life-tracker"

    @Test
    fun accepts_this_repository_pages_and_github_asset_hosts() {
        assertTrue(TrustedUpdateUrls.isTrusted("$repoBase/releases/tag/v0.4.0"))
        assertTrue(
            TrustedUpdateUrls.isTrusted(
                "$repoBase/releases/download/v0.4.0/PersonalLifeTracker-0.4.0.apk",
            ),
        )
        assertTrue(TrustedUpdateUrls.isTrusted("https://github.com/adnan2638/personal-life-tracker"))
        assertTrue(
            TrustedUpdateUrls.isTrusted(
                "https://objects.githubusercontent.com/github-production-release-asset/123/app.apk",
            ),
        )
        assertTrue(
            TrustedUpdateUrls.isTrusted(
                "https://github-releases.githubusercontent.com/123/abc?X-Amz-Signature=xyz",
            ),
        )
    }

    @Test
    fun rejects_non_https_links() {
        assertFalse(TrustedUpdateUrls.isTrusted("http://github.com/adnan2638/personal-life-tracker/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("ftp://github.com/adnan2638/personal-life-tracker/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("javascript:alert(1)"))
        assertFalse(TrustedUpdateUrls.isTrusted("file:///data/local/tmp/app.apk"))
        assertFalse(TrustedUpdateUrls.isTrusted(null))
        assertFalse(TrustedUpdateUrls.isTrusted(""))
        assertFalse(TrustedUpdateUrls.isTrusted("   "))
        assertFalse(TrustedUpdateUrls.isTrusted("not a url"))
    }

    @Test
    fun rejects_other_hosts_even_when_they_look_like_github() {
        assertFalse(TrustedUpdateUrls.isTrusted("https://example.com/adnan2638/personal-life-tracker/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://github.com.evil.example/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://notgithub.com/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://evilgithubusercontent.com/app.apk"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://api.github.com/repos/adnan2638/personal-life-tracker"))
    }

    @Test
    fun rejects_other_repositories_on_github() {
        assertFalse(TrustedUpdateUrls.isTrusted("https://github.com/someone-else/personal-life-tracker/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://github.com/adnan2638/other-project/releases"))
        assertFalse(TrustedUpdateUrls.isTrusted("https://github.com/adnan2638/personal-life-tracker-evil/releases"))
    }

    @Test
    fun rejects_embedded_credentials_and_non_default_ports() {
        assertFalse(
            TrustedUpdateUrls.isTrusted(
                "https://github.com@evil.example/adnan2638/personal-life-tracker/releases",
            ),
        )
        assertFalse(
            TrustedUpdateUrls.isTrusted(
                "https://user:pass@github.com/adnan2638/personal-life-tracker/releases",
            ),
        )
        assertFalse(
            TrustedUpdateUrls.isTrusted(
                "https://github.com:8443/adnan2638/personal-life-tracker/releases",
            ),
        )
        assertTrue(
            TrustedUpdateUrls.isTrusted(
                "https://github.com:443/adnan2638/personal-life-tracker/releases/tag/v0.4.0",
            ),
        )
    }

    @Test
    fun builds_a_canonical_release_page_from_a_tag() {
        assertEquals(
            "$repoBase/releases/tag/v0.4.0",
            TrustedUpdateUrls.releasePage("v0.4.0"),
        )
        assertEquals(
            "$repoBase/releases/tag/v0.4.0",
            TrustedUpdateUrls.releasePage("  v0.4.0 "),
        )
        assertEquals(
            "$repoBase/releases/tag/release%20candidate",
            TrustedUpdateUrls.releasePage("release candidate"),
        )
        assertEquals(TrustedUpdateUrls.RELEASES_PAGE_URL, TrustedUpdateUrls.releasePage(""))
        assertTrue(TrustedUpdateUrls.isTrusted(TrustedUpdateUrls.releasePage("v0.4.0")))
    }
}

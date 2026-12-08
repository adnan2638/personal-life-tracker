package com.adnan.personallifetracker.feature.appupdate.domain

import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/**
 * Allowlist for every link the updater is willing to show or open.
 *
 * Release metadata comes from a public HTTP API, so it is untrusted input: a malformed, spoofed,
 * or tampered payload must never be able to send the user to an arbitrary site. Only HTTPS links
 * that point at this repository's GitHub pages, or at GitHub's asset CDN, are accepted.
 *
 * Pure JVM code (no Android types) so the exact rules are unit-tested.
 */
object TrustedUpdateUrls {

    const val OWNER = "adnan2638"
    const val REPOSITORY = "personal-life-tracker"

    const val RELEASES_PAGE_URL = "https://github.com/$OWNER/$REPOSITORY/releases"

    private const val GITHUB_HOST = "github.com"
    private const val GITHUB_ASSET_HOST_SUFFIX = ".githubusercontent.com"
    private const val HTTPS_PORT = 443

    /** Canonical, always-trusted HTML page for [tagName]. */
    fun releasePage(tagName: String): String {
        val tag = tagName.trim()
        if (tag.isEmpty()) return RELEASES_PAGE_URL
        val encoded = runCatching {
            URLEncoder.encode(tag, Charsets.UTF_8.name()).replace("+", "%20")
        }.getOrNull().orEmpty()
        return if (encoded.isEmpty()) RELEASES_PAGE_URL else "$RELEASES_PAGE_URL/tag/$encoded"
    }

    /**
     * True only for an absolute HTTPS URL without embedded credentials, on the default HTTPS
     * port, hosted on this repository's `github.com` pages or GitHub's release asset CDN.
     */
    fun isTrusted(url: String?): Boolean {
        val candidate = url?.trim().orEmpty()
        if (candidate.isEmpty()) return false

        val uri = runCatching { URI(candidate) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        if (uri.port != -1 && uri.port != HTTPS_PORT) return false

        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return when {
            host == GITHUB_HOST -> isThisRepositoryPage(uri.path)
            host.endsWith(GITHUB_ASSET_HOST_SUFFIX) -> true
            else -> false
        }
    }

    /** Accepts only `github.com/adnan2638/personal-life-tracker` and paths below it. */
    private fun isThisRepositoryPage(path: String?): Boolean {
        val normalized = path.orEmpty().lowercase(Locale.ROOT).trimEnd('/')
        val root = "/$OWNER/$REPOSITORY".lowercase(Locale.ROOT)
        return normalized == root || normalized.startsWith("$root/")
    }
}

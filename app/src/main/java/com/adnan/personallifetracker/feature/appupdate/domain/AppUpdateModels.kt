package com.adnan.personallifetracker.feature.appupdate.domain

/**
 * A published, installable release discovered from the project's public GitHub Releases feed.
 *
 * Only public metadata is represented here: nothing about the user or their local records is
 * ever sent anywhere by the update check.
 */
data class AvailableRelease(
    /** Numeric release version derived from the git tag, e.g. `"0.4.0"` for tag `"v0.4.0"`. */
    val versionName: String,
    /** Raw git tag as published, kept for honest display and diagnostics. */
    val tagName: String,
    /** Human-readable release title, when the release defines one. */
    val releaseName: String?,
    /** Release notes body, exactly as published (may contain Markdown). */
    val notes: String?,
    /**
     * Where to send the user to obtain the build: a direct APK asset URL when the release ships
     * one, otherwise the release page itself.
     */
    val downloadUrl: String,
    /** Canonical HTML release page, for "view on GitHub". */
    val releaseUrl: String?,
    /** ISO-8601 publication timestamp as published by GitHub. */
    val publishedAt: String?,
    /** True when [downloadUrl] points at an APK asset rather than the release page. */
    val isDirectApkAsset: Boolean,
)

/** Outcome of comparing the installed version against the newest published release. */
sealed interface UpdateCheckResult {
    /** Installed build is the newest published release (or newer, e.g. a local debug build). */
    data class UpToDate(
        val installedVersionName: String,
        val latestVersionName: String?,
    ) : UpdateCheckResult

    /** The published release is strictly newer than the installed build. */
    data class UpdateAvailable(
        val release: AvailableRelease,
        val installedVersionName: String,
    ) : UpdateCheckResult

    /**
     * The check could not produce an answer. Failures are never treated as "up to date":
     * the UI states plainly that the check failed, and launch-time prompts stay silent.
     */
    data class Failed(
        val reason: UpdateCheckFailure,
        val detail: String? = null,
    ) : UpdateCheckResult
}

/** Why an update check could not complete. */
enum class UpdateCheckFailure {
    /** Device is offline or the host was unreachable. */
    NETWORK_UNAVAILABLE,

    /** GitHub rejected the request (non-2xx response). */
    HTTP_ERROR,

    /** Unauthenticated GitHub API rate limit reached. */
    RATE_LIMITED,

    /** The repository has no public release yet, or only drafts/prereleases. */
    NO_PUBLIC_RELEASES,

    /** The response was not the expected release payload, or its tag is not a version. */
    MALFORMED_RESPONSE,

    /** Anything else; see [UpdateCheckResult.Failed.detail]. */
    UNKNOWN,
}

/** Raised by a [LatestReleaseSource] so the use case can map transport problems to a failure. */
class UpdateSourceException(
    val reason: UpdateCheckFailure,
    val detail: String? = null,
    cause: Throwable? = null,
) : Exception(detail, cause)

/**
 * Normalizes a published git tag into a comparable numeric version.
 * Returns null when the tag does not describe a version (never guesses).
 */
object ReleaseVersionParser {

    fun fromTag(tagName: String): String? {
        val cleaned = tagName.trim().removePrefix("v").removePrefix("V").trim()
        return if (AppVersionSegments.isValid(cleaned)) cleaned else null
    }
}

/**
 * Thin indirection over the version comparator owned by the release-notes system so both
 * features compare versions identically (e.g. `"0.4"` == `"0.4.0"`, `"0.4.0-debug"` == `"0.4.0"`).
 */
internal object AppVersionSegments {

    fun isValid(version: String): Boolean =
        com.adnan.personallifetracker.feature.whatsnew.domain.AppVersionComparator
            .parseSegments(version) != null
}

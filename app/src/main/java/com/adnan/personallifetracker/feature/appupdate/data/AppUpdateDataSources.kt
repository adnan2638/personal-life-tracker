package com.adnan.personallifetracker.feature.appupdate.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.adnan.personallifetracker.feature.appupdate.domain.AppUpdatePreferencesRepository
import com.adnan.personallifetracker.feature.appupdate.domain.AvailableRelease
import com.adnan.personallifetracker.feature.appupdate.domain.LatestReleaseSource
import com.adnan.personallifetracker.feature.appupdate.domain.ReleaseVersionParser
import com.adnan.personallifetracker.feature.appupdate.domain.TrustedUpdateUrls
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckFailure
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateDownloadLauncher
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateSourceException
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/**
 * Reads releases from the public GitHub Releases API for this repository.
 *
 * Only public release metadata is fetched; no user data, identifiers, or local records are sent.
 * Drafts and prereleases are ignored, so a half-finished release can never be offered as stable.
 */
@Singleton
class GitHubReleaseSource @Inject constructor() : LatestReleaseSource {

    override suspend fun fetchLatestRelease(): AvailableRelease {
        val payload = fetch()
        return GitHubReleaseJsonParser.parseLatestStableRelease(payload)
    }

    private suspend fun fetch(): String = withContext(Dispatchers.IO) {
        val connection = runCatching {
            (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MILLIS
                readTimeout = READ_TIMEOUT_MILLIS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
                setRequestProperty("User-Agent", USER_AGENT)
            }
        }.getOrElse { error ->
            throw UpdateSourceException(UpdateCheckFailure.NETWORK_UNAVAILABLE, error.message, error)
        }

        try {
            val status = runCatching { connection.responseCode }.getOrElse { error ->
                throw UpdateSourceException(
                    UpdateCheckFailure.NETWORK_UNAVAILABLE,
                    error.message,
                    error,
                )
            }
            when {
                status == HTTP_NOT_FOUND -> throw UpdateSourceException(
                    UpdateCheckFailure.NO_PUBLIC_RELEASES,
                    "HTTP 404 for $LATEST_RELEASE_URL",
                )

                status == HTTP_RATE_LIMITED || status == HTTP_FORBIDDEN -> throw UpdateSourceException(
                    UpdateCheckFailure.RATE_LIMITED,
                    "HTTP $status for $LATEST_RELEASE_URL",
                )

                status !in 200..299 -> throw UpdateSourceException(
                    UpdateCheckFailure.HTTP_ERROR,
                    "HTTP $status for $LATEST_RELEASE_URL",
                )
            }

            runCatching {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrElse { error ->
                throw UpdateSourceException(
                    UpdateCheckFailure.NETWORK_UNAVAILABLE,
                    error.message,
                    error,
                )
            }
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    companion object {
        // Shared with TrustedUpdateUrls so the fetched releases and the URLs accepted from them
        // can never drift to a different repository.
        const val OWNER = TrustedUpdateUrls.OWNER
        const val REPOSITORY = TrustedUpdateUrls.REPOSITORY
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/$OWNER/$REPOSITORY/releases/latest"
        private const val CONNECT_TIMEOUT_MILLIS = 10_000
        private const val READ_TIMEOUT_MILLIS = 10_000
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_RATE_LIMITED = 429
        private const val HTTP_FORBIDDEN = 403
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val USER_AGENT = "PersonalLifeTracker-UpdateCheck"
    }
}

/**
 * Pure JSON → model mapping, separated from the HTTP call so the exact GitHub payload shape
 * (including its edge cases) is unit-testable with plain JVM tests.
 */
object GitHubReleaseJsonParser {

    /**
     * @throws UpdateSourceException [UpdateCheckFailure.MALFORMED_RESPONSE] when the JSON is not
     *   a release object or its tag is not a version.
     */
    fun parseLatestStableRelease(json: String): AvailableRelease {
        val root = try {
            JSONObject(json)
        } catch (error: JSONException) {
            throw UpdateSourceException(
                UpdateCheckFailure.MALFORMED_RESPONSE,
                "Response is not a GitHub release object.",
                error,
            )
        }

        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
            throw UpdateSourceException(
                UpdateCheckFailure.NO_PUBLIC_RELEASES,
                "Latest release was a draft or prerelease.",
            )
        }

        val tagName = root.stringOrNull("tag_name").orEmpty()
        val versionName = ReleaseVersionParser.fromTag(tagName)
            ?: throw UpdateSourceException(
                UpdateCheckFailure.MALFORMED_RESPONSE,
                "Release tag \"$tagName\" is not a numeric version.",
            )

        val releaseName = root.stringOrNull("name")
        val notes = root.stringOrNull("body")
        val publishedAt = root.stringOrNull("published_at")

        // Only this repository's GitHub pages are ever offered, so a compromised or spoofed
        // payload cannot send the user to an arbitrary site. When GitHub does not publish a
        // usable (trusted) release page URL, the canonical page derived from the tag is used.
        val releaseUrl = root.stringOrNull("html_url")
            ?.takeIf(TrustedUpdateUrls::isTrusted)
            ?: TrustedUpdateUrls.releasePage(tagName)

        val apkAssetUrl = ApkAssetSelector.selectApkDownloadUrl(
            assets = root.releaseAssets(),
            versionName = versionName,
            tagName = tagName,
        )

        return AvailableRelease(
            versionName = versionName,
            tagName = tagName,
            releaseName = releaseName,
            notes = notes,
            downloadUrl = apkAssetUrl ?: releaseUrl,
            releaseUrl = releaseUrl,
            publishedAt = publishedAt,
            isDirectApkAsset = apkAssetUrl != null,
        )
    }

    /**
     * Reads the published assets without interpreting them. Asset order in the GitHub payload is
     * not guaranteed, so selection happens in [ApkAssetSelector], which is order-independent.
     */
    private fun JSONObject.releaseAssets(): List<ReleaseAsset> {
        val assets = optJSONArray("assets") ?: return emptyList()
        return (0 until assets.length()).mapNotNull { index ->
            val asset = assets.optJSONObject(index) ?: return@mapNotNull null
            ReleaseAsset(
                name = asset.stringOrNull("name").orEmpty(),
                downloadUrl = asset.stringOrNull("browser_download_url"),
            )
        }
    }

    /**
     * `optString` renders a JSON `null` as the literal string `"null"` on some Android versions,
     * so absence and JSON null are handled explicitly instead of leaking that value as a URL.
     */
    private fun JSONObject.stringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().ifEmpty { null }
    }
}

/** One entry of a GitHub release's `assets` array, reduced to the fields the updater uses. */
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String?,
)

/**
 * Chooses the APK to offer from a release's assets, deterministically.
 *
 * GitHub does not promise an asset order, so "first `.apk` wins" could change between two
 * fetches of the same release. This selector instead:
 *  1. ignores anything that is not a `.apk` with a trusted GitHub download URL;
 *  2. prefers an APK whose file name names the release version (so a stale or extra APK built
 *     for a different release is never preferred);
 *  3. prefers a universal build over an ABI-specific one, which is the safest single file for an
 *     unknown device;
 *  4. breaks any remaining tie on the lowercased asset name, then on the URL.
 *
 * When nothing qualifies, it returns `null` so the caller can fall back to the release page.
 */
object ApkAssetSelector {

    private val ABI_TOKENS = listOf(
        "arm64-v8a",
        "armeabi-v7a",
        "armeabi",
        "x86_64",
        "x86",
    )

    fun selectApkDownloadUrl(
        assets: List<ReleaseAsset>,
        versionName: String,
        tagName: String,
    ): String? {
        val candidates = assets.mapNotNull { asset ->
            val name = asset.name.trim()
            val url = asset.downloadUrl?.trim().orEmpty()
            if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
            if (!TrustedUpdateUrls.isTrusted(url)) return@mapNotNull null
            ApkCandidate(
                name = name,
                url = url,
                versionMatched = mentionsVersion(name, versionName, tagName),
                abiSpecific = ABI_TOKENS.any { token ->
                    name.lowercase(Locale.ROOT).contains(token)
                },
            )
        }

        return candidates
            .sortedWith(
                compareByDescending<ApkCandidate> { it.versionMatched }
                    .thenBy { it.abiSpecific }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
                    .thenBy { it.url },
            )
            .firstOrNull()
            ?.url
    }

    private fun mentionsVersion(name: String, versionName: String, tagName: String): Boolean {
        val normalizedName = name.lowercase(Locale.ROOT)
        val needles = listOf(versionName, tagName.removePrefix("v").removePrefix("V"))
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
        return needles.any { needle -> normalizedName.contains(needle) }
    }

    private data class ApkCandidate(
        val name: String,
        val url: String,
        val versionMatched: Boolean,
        val abiSpecific: Boolean,
    )
}

/** DataStore-backed, device-local record of update checks and the last version we prompted. */
@Singleton
class DataStoreAppUpdatePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : AppUpdatePreferencesRepository {

    private val safeData = dataStore.data.catch { exception ->
        if (exception is IOException) emit(emptyPreferences()) else throw exception
    }

    override fun observeLastPromptedVersion(): Flow<String?> =
        safeData.map { prefs -> prefs[KEY_LAST_PROMPTED_UPDATE_VERSION] }

    override suspend fun getLastPromptedVersion(): String? = observeLastPromptedVersion().first()

    override suspend fun setLastPromptedVersion(versionName: String) {
        dataStore.edit { prefs -> prefs[KEY_LAST_PROMPTED_UPDATE_VERSION] = versionName }
    }

    override suspend fun getLastCheckedAtMillis(): Long? =
        safeData.map { prefs -> prefs[KEY_LAST_UPDATE_CHECK_AT] }.first()

    override suspend fun setLastCheckedAtMillis(epochMillis: Long) {
        dataStore.edit { prefs -> prefs[KEY_LAST_UPDATE_CHECK_AT] = epochMillis }
    }

    companion object {
        val KEY_LAST_PROMPTED_UPDATE_VERSION = stringPreferencesKey("app_update_last_prompted_version")
        val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("app_update_last_checked_at")
    }
}

/** Opens the release page / APK asset in whatever browser-like app the user has. */
@Singleton
class BrowserUpdateDownloadLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) : UpdateDownloadLauncher {

    override suspend fun openDownload(release: AvailableRelease): Boolean {
        // Last line of defence: never hand a non-GitHub or non-HTTPS link to another app, even if
        // a release payload was tampered with after parsing.
        if (!TrustedUpdateUrls.isTrusted(release.downloadUrl)) return false
        val uri = runCatching { Uri.parse(release.downloadUrl) }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

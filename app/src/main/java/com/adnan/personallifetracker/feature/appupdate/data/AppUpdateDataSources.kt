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
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckFailure
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateDownloadLauncher
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateSourceException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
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
        return parseLatestStableRelease(payload)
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
        const val OWNER = "adnan2638"
        const val REPOSITORY = "personal-life-tracker"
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
        val releaseUrl = root.stringOrNull("html_url")
        val publishedAt = root.stringOrNull("published_at")

        val apkAssetUrl = firstApkAssetUrl(root.optJSONArray("assets"))
        val downloadUrl = apkAssetUrl
            ?: releaseUrl
            ?: throw UpdateSourceException(
                UpdateCheckFailure.MALFORMED_RESPONSE,
                "Release has neither an APK asset nor a release page URL.",
            )

        return AvailableRelease(
            versionName = versionName,
            tagName = tagName,
            releaseName = releaseName,
            notes = notes,
            downloadUrl = downloadUrl,
            releaseUrl = releaseUrl,
            publishedAt = publishedAt,
            isDirectApkAsset = apkAssetUrl != null,
        )
    }

    private fun firstApkAssetUrl(assets: JSONArray?): String? {
        if (assets == null) return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.stringOrNull("name") ?: continue
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            asset.stringOrNull("browser_download_url")?.let { return it }
        }
        return null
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

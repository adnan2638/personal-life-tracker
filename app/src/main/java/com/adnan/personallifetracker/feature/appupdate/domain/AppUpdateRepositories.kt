package com.adnan.personallifetracker.feature.appupdate.domain

import kotlinx.coroutines.flow.Flow

/**
 * Fetches the newest published release of this app.
 *
 * Implementations throw [UpdateSourceException] for every failure mode so the calling use case
 * can report a precise reason instead of guessing.
 */
interface LatestReleaseSource {
    suspend fun fetchLatestRelease(): AvailableRelease
}

/**
 * Local-only memory of update checks: when the last successful check happened and which release
 * version was already offered to the user, so a dismissed prompt does not nag on every launch.
 */
interface AppUpdatePreferencesRepository {
    fun observeLastPromptedVersion(): Flow<String?>
    suspend fun getLastPromptedVersion(): String?
    suspend fun setLastPromptedVersion(versionName: String)

    suspend fun getLastCheckedAtMillis(): Long?
    suspend fun setLastCheckedAtMillis(epochMillis: Long)
}

/**
 * Hands the user off to obtain the new build. Kept behind an interface so presentation code never
 * touches Android intents directly.
 */
interface UpdateDownloadLauncher {
    /** @return true when an activity was actually started to handle [release]. */
    suspend fun openDownload(release: AvailableRelease): Boolean
}

package com.adnan.personallifetracker.feature.whatsnew.domain

import kotlinx.coroutines.flow.Flow

/** Provides the currently installed application package version information. */
interface InstalledAppVersionProvider {
    val versionName: String
    val versionCode: Long
}

/** Persists the last app version for which What's New was recorded/acknowledged. */
interface WhatsNewPreferencesRepository {
    fun observeLastSeenVersion(): Flow<String?>
    suspend fun getLastSeenVersion(): String?
    suspend fun setLastSeenVersion(versionName: String)
}

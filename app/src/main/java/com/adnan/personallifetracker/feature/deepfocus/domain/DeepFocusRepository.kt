package com.adnan.personallifetracker.feature.deepfocus.domain

import kotlinx.coroutines.flow.Flow

/**
 * Persistence contract for Deep Focus configuration and the running session.
 *
 * Backed by the existing `app_preferences` DataStore: no Room schema change, survives restarts
 * and upgrades, and never touches task/habit/goal data. The session keys are deliberately
 * separate from the configuration keys so ending or losing a session cannot affect the user's
 * blocked/allowed selections.
 */
interface DeepFocusRepository {
    fun observeConfig(): Flow<DeepFocusConfig>
    fun observeSession(): Flow<DeepFocusSession?>
    suspend fun getConfig(): DeepFocusConfig
    suspend fun getSession(): DeepFocusSession?

    suspend fun setEnabled(enabled: Boolean)
    suspend fun setBlockedPackages(packages: Set<String>)
    suspend fun setAllowedPackages(packages: Set<String>)

    suspend fun saveSession(session: DeepFocusSession)
    suspend fun clearSession()
}

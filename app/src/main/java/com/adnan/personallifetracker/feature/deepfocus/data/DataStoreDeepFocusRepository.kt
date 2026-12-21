package com.adnan.personallifetracker.feature.deepfocus.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusConfig
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicy
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusSession
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * DataStore-backed Deep Focus persistence in the existing single `app_preferences` store.
 * No Room tables are involved, so no schema migration is needed and existing user data cannot
 * be affected by enabling or disabling the feature.
 */
@Singleton
class DataStoreDeepFocusRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : DeepFocusRepository {

    override fun observeConfig(): Flow<DeepFocusConfig> =
        dataStore.data
            .catchIOException()
            .map { prefs ->
                // Legacy overlaps (a package stored in both lists by an older build) are
                // reconciled on read with the single precedence rule — Always Allowed wins —
                // so the UI and new sessions never observe a conflicting config. The cleanup
                // is persisted by the next mutually-exclusive write.
                DeepFocusPolicy.reconcileLegacyOverrides(
                    DeepFocusConfig(
                        enabled = prefs[KEY_ENABLED] ?: false,
                        blockedPackages = prefs[KEY_BLOCKED] ?: emptySet(),
                        allowedPackages = prefs[KEY_ALLOWED] ?: emptySet(),
                    ),
                )
            }

    override fun observeSession(): Flow<DeepFocusSession?> =
        dataStore.data
            .catchIOException()
            .map { prefs -> readSession(prefs) }

    override suspend fun getConfig(): DeepFocusConfig = observeConfig().first()

    override suspend fun getSession(): DeepFocusSession? = observeSession().first()

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ENABLED] = enabled }
    }

    /**
     * Mutually exclusive writes (Bug B): each update happens inside a single DataStore
     * transaction and removes the newly selected packages from the opposite list in the same
     * edit, so the two lists can never contain the same package — even if a caller passes a
     * set that overlaps the other list, and even across process death mid-write.
     */
    override suspend fun setBlockedPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_BLOCKED] = packages
            prefs[KEY_ALLOWED] = (prefs[KEY_ALLOWED] ?: emptySet()) - packages
        }
    }

    override suspend fun setAllowedPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_ALLOWED] = packages
            prefs[KEY_BLOCKED] = (prefs[KEY_BLOCKED] ?: emptySet()) - packages
        }
    }

    override suspend fun saveSession(session: DeepFocusSession) {
        dataStore.edit { prefs ->
            prefs[KEY_SESSION_ACTIVE] = true
            prefs[KEY_SESSION_START] = session.startedAtEpochMillis
            prefs[KEY_SESSION_END] = session.endAtEpochMillis
            prefs[KEY_SESSION_BLOCKED] = session.blockedPackages
            prefs[KEY_SESSION_ALLOWED] = session.allowedPackages
        }
    }

    override suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SESSION_ACTIVE)
            prefs.remove(KEY_SESSION_START)
            prefs.remove(KEY_SESSION_END)
            prefs.remove(KEY_SESSION_BLOCKED)
            prefs.remove(KEY_SESSION_ALLOWED)
        }
    }

    private fun readSession(prefs: Preferences): DeepFocusSession? {
        if (prefs[KEY_SESSION_ACTIVE] != true) return null
        val start = prefs[KEY_SESSION_START] ?: return null
        val end = prefs[KEY_SESSION_END] ?: return null
        return DeepFocusSession(
            startedAtEpochMillis = start,
            endAtEpochMillis = end,
            blockedPackages = prefs[KEY_SESSION_BLOCKED] ?: emptySet(),
            allowedPackages = prefs[KEY_SESSION_ALLOWED] ?: emptySet(),
        )
    }

    private fun Flow<Preferences>.catchIOException(): Flow<Preferences> =
        catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    companion object {
        val KEY_ENABLED = booleanPreferencesKey("deep_focus_enabled")
        val KEY_BLOCKED = stringSetPreferencesKey("deep_focus_blocked_packages")
        val KEY_ALLOWED = stringSetPreferencesKey("deep_focus_allowed_packages")
        val KEY_SESSION_ACTIVE = booleanPreferencesKey("deep_focus_session_active")
        val KEY_SESSION_START = longPreferencesKey("deep_focus_session_start")
        val KEY_SESSION_END = longPreferencesKey("deep_focus_session_end")
        val KEY_SESSION_BLOCKED = stringSetPreferencesKey("deep_focus_session_blocked_packages")
        val KEY_SESSION_ALLOWED = stringSetPreferencesKey("deep_focus_session_allowed_packages")
    }
}

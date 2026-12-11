package com.adnan.personallifetracker.feature.quran.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferenceState
import com.adnan.personallifetracker.feature.quran.domain.DailySurahPreferencesRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * DataStore-backed Daily 3 Surah preference, stored alongside the existing profile and
 * What's New keys in the single `app_preferences` store. Nothing here touches Room, so
 * toggling the feature cannot reset Surah progress or reading history.
 */
@Singleton
class DataStoreDailySurahPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : DailySurahPreferencesRepository {

    override fun observeState(): Flow<DailySurahPreferenceState> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                DailySurahPreferenceState(
                    enabled = prefs[KEY_ENABLED],
                    onboardingPending = prefs[KEY_ONBOARDING_PENDING] ?: false,
                )
            }

    override suspend fun getState(): DailySurahPreferenceState = observeState().first()

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ENABLED] = enabled
            // A stored choice resolves the policy, so the onboarding marker is no longer needed.
            prefs.remove(KEY_ONBOARDING_PENDING)
        }
    }

    override suspend fun setOnboardingPending(pending: Boolean) {
        dataStore.edit { prefs ->
            if (pending) {
                prefs[KEY_ONBOARDING_PENDING] = true
            } else {
                prefs.remove(KEY_ONBOARDING_PENDING)
            }
        }
    }

    companion object {
        val KEY_ENABLED = booleanPreferencesKey("daily_surah_enabled")
        val KEY_ONBOARDING_PENDING = booleanPreferencesKey("daily_surah_onboarding_pending")
    }
}

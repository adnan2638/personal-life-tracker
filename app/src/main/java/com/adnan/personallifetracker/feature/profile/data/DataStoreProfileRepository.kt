package com.adnan.personallifetracker.feature.profile.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.adnan.personallifetracker.feature.profile.domain.ProfileRepository
import com.adnan.personallifetracker.feature.profile.domain.UserProfile
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
class DataStoreProfileRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ProfileRepository {

    override fun observeProfile(): Flow<UserProfile> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                UserProfile(name = prefs[KEY_USER_NAME]?.trim()?.ifEmpty { null })
            }

    override suspend fun getProfile(): UserProfile = observeProfile().first()

    override suspend fun saveName(name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Name cannot be blank." }
        dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = trimmed
        }
    }

    companion object {
        val KEY_USER_NAME = stringPreferencesKey("user_profile_name")
    }
}

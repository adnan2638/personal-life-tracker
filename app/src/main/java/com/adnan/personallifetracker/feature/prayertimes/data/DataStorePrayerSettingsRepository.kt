package com.adnan.personallifetracker.feature.prayertimes.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.adnan.personallifetracker.feature.prayertimes.domain.AsrMadhhab
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerAdjustments
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCalculationMethod
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCalculationSettings
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerLocation
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerSettingsRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Singleton
class DataStorePrayerSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PrayerSettingsRepository {

    override fun observeSettings(): Flow<PrayerCalculationSettings> =
        dataStore.data
            .catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception }
            .map { prefs ->
                val method = prefs[KEY_METHOD]?.let { raw ->
                    runCatching { PrayerCalculationMethod.valueOf(raw) }.getOrNull()
                } ?: PrayerCalculationMethod.KARACHI
                val madhhab = prefs[KEY_MADHHAB]?.let { raw ->
                    runCatching { AsrMadhhab.valueOf(raw) }.getOrNull()
                } ?: AsrMadhhab.HANAFI
                val location = PrayerLocation(
                    cityName = prefs[KEY_CITY] ?: "Dhaka, Bangladesh",
                    latitude = prefs[KEY_LAT] ?: 23.8103,
                    longitude = prefs[KEY_LON] ?: 90.4125,
                    isAutoDetected = prefs[KEY_AUTO_LOC] ?: false,
                )
                val adjustments = PrayerAdjustments(
                    fajrMinutes = prefs[KEY_ADJ_FAJR] ?: 0,
                    sunriseMinutes = prefs[KEY_ADJ_SUNRISE] ?: 0,
                    dhuhrMinutes = prefs[KEY_ADJ_DHUHR] ?: 0,
                    asrMinutes = prefs[KEY_ADJ_ASR] ?: 0,
                    maghribMinutes = prefs[KEY_ADJ_MAGHRIB] ?: 0,
                    ishaMinutes = prefs[KEY_ADJ_ISHA] ?: 0,
                )
                PrayerCalculationSettings(
                    method = method,
                    asrMadhhab = madhhab,
                    location = location,
                    adjustments = adjustments,
                )
            }

    override suspend fun updateMethod(method: PrayerCalculationMethod) {
        dataStore.edit { it[KEY_METHOD] = method.name }
    }

    override suspend fun updateAsrMadhhab(madhhab: AsrMadhhab) {
        dataStore.edit { it[KEY_MADHHAB] = madhhab.name }
    }

    override suspend fun updateLocation(location: PrayerLocation) {
        dataStore.edit { prefs ->
            prefs[KEY_CITY] = location.cityName
            prefs[KEY_LAT] = location.latitude
            prefs[KEY_LON] = location.longitude
            prefs[KEY_AUTO_LOC] = location.isAutoDetected
        }
    }

    override suspend fun updateAdjustments(adjustments: PrayerAdjustments) {
        dataStore.edit { prefs ->
            prefs[KEY_ADJ_FAJR] = adjustments.fajrMinutes
            prefs[KEY_ADJ_SUNRISE] = adjustments.sunriseMinutes
            prefs[KEY_ADJ_DHUHR] = adjustments.dhuhrMinutes
            prefs[KEY_ADJ_ASR] = adjustments.asrMinutes
            prefs[KEY_ADJ_MAGHRIB] = adjustments.maghribMinutes
            prefs[KEY_ADJ_ISHA] = adjustments.ishaMinutes
        }
    }

    companion object {
        val KEY_METHOD = stringPreferencesKey("prayer_calc_method")
        val KEY_MADHHAB = stringPreferencesKey("prayer_asr_madhhab")
        val KEY_CITY = stringPreferencesKey("prayer_location_city")
        val KEY_LAT = doublePreferencesKey("prayer_location_lat")
        val KEY_LON = doublePreferencesKey("prayer_location_lon")
        val KEY_AUTO_LOC = booleanPreferencesKey("prayer_location_auto")
        val KEY_ADJ_FAJR = intPreferencesKey("prayer_adj_fajr")
        val KEY_ADJ_SUNRISE = intPreferencesKey("prayer_adj_sunrise")
        val KEY_ADJ_DHUHR = intPreferencesKey("prayer_adj_dhuhr")
        val KEY_ADJ_ASR = intPreferencesKey("prayer_adj_asr")
        val KEY_ADJ_MAGHRIB = intPreferencesKey("prayer_adj_maghrib")
        val KEY_ADJ_ISHA = intPreferencesKey("prayer_adj_isha")
    }
}

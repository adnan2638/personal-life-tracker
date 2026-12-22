package com.adnan.personallifetracker.feature.salah.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.adnan.personallifetracker.feature.salah.data.local.SalahDao
import com.adnan.personallifetracker.feature.salah.data.local.SalahRecordEntity
import com.adnan.personallifetracker.feature.salah.domain.SalahDayStatus
import com.adnan.personallifetracker.feature.salah.domain.SalahPrayer
import com.adnan.personallifetracker.feature.salah.domain.SalahRepository
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Singleton
class SalahRepositoryImpl @Inject constructor(
    private val dao: SalahDao,
    private val dataStore: DataStore<Preferences>,
) : SalahRepository {

    override fun observeDay(date: LocalDate): Flow<SalahDayStatus> =
        dao.observeForDate(date.toString()).map { entities ->
            val completed = entities
                .filter { it.completed }
                .mapNotNull { runCatching { SalahPrayer.valueOf(it.prayer) }.getOrNull() }
                .toSet()
            SalahDayStatus(date = date, completedPrayers = completed)
        }

    override fun observeRange(startDate: LocalDate, endDate: LocalDate): Flow<List<SalahDayStatus>> =
        dao.observeInRange(startDate.toString(), endDate.toString()).map { entities ->
            val grouped = entities
                .filter { it.completed }
                .groupBy { it.date }
            grouped.mapNotNull { (dateStr, list) ->
                val parsed = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return@mapNotNull null
                val prayers = list.mapNotNull { runCatching { SalahPrayer.valueOf(it.prayer) }.getOrNull() }.toSet()
                SalahDayStatus(date = parsed, completedPrayers = prayers)
            }.sortedByDescending { it.date }
        }

    override suspend fun setPrayerCompleted(date: LocalDate, prayer: SalahPrayer, completed: Boolean) {
        dao.upsert(
            SalahRecordEntity(
                date = date.toString(),
                prayer = prayer.name,
                completed = completed,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    override fun observeRemindersEnabled(): Flow<Boolean> =
        dataStore.data
            .catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception }
            .map { prefs -> prefs[KEY_SALAH_REMINDERS] ?: false }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_SALAH_REMINDERS] = enabled }
    }

    companion object {
        val KEY_SALAH_REMINDERS = booleanPreferencesKey("salah_reminders_enabled")
    }
}

package com.adnan.personallifetracker.feature.prayertimes.domain

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

enum class PrayerCalculationMethod(
    val displayName: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int? = null,
) {
    KARACHI("University of Islamic Sciences, Karachi", 18.0, 18.0),
    MWL("Muslim World League", 18.0, 17.0),
    ISNA("Islamic Society of North America", 15.0, 15.0),
    EGYPTIAN("Egyptian General Authority", 19.5, 17.5),
    UMM_AL_QURA("Umm al-Qura, Makkah", 18.5, null, ishaMinutesAfterMaghrib = 90),
}

enum class AsrMadhhab(val displayName: String, val shadowFactor: Int) {
    SHAFI("Standard (Shafi, Maliki, Hanbali)", 1),
    HANAFI("Hanafi", 2),
}

data class PrayerLocation(
    val cityName: String = "Dhaka, Bangladesh",
    val latitude: Double = 23.8103,
    val longitude: Double = 90.4125,
    val isAutoDetected: Boolean = false,
)

data class PrayerAdjustments(
    val fajrMinutes: Int = 0,
    val sunriseMinutes: Int = 0,
    val dhuhrMinutes: Int = 0,
    val asrMinutes: Int = 0,
    val maghribMinutes: Int = 0,
    val ishaMinutes: Int = 0,
)

data class PrayerCalculationSettings(
    val method: PrayerCalculationMethod = PrayerCalculationMethod.KARACHI,
    val asrMadhhab: AsrMadhhab = AsrMadhhab.HANAFI,
    val location: PrayerLocation = PrayerLocation(),
    val adjustments: PrayerAdjustments = PrayerAdjustments(),
)

data class DailyPrayerTimes(
    val date: LocalDate,
    val fajr: LocalTime,
    val sunrise: LocalTime,
    val dhuhr: LocalTime,
    val asr: LocalTime,
    val maghrib: LocalTime,
    val isha: LocalTime,
    val sunset: LocalTime,
)

enum class UpcomingPrayerType(val displayName: String) {
    FAJR("Fajr"),
    DHUHR("Dhuhr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Isha"),
}

data class NextPrayerInfo(
    val prayer: UpcomingPrayerType,
    val time: LocalTime,
    val isTomorrow: Boolean,
    val remainingMillis: Long,
)

data class CityPreset(
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

object PrayerCityPresets {
    val all = listOf(
        CityPreset("Dhaka, Bangladesh", 23.8103, 90.4125),
        CityPreset("Chittagong, Bangladesh", 22.3569, 91.7832),
        CityPreset("Makkah, Saudi Arabia", 21.3891, 39.8579),
        CityPreset("Madinah, Saudi Arabia", 24.5247, 39.5692),
        CityPreset("London, UK", 51.5074, -0.1278),
        CityPreset("New York, USA", 40.7128, -74.0060),
        CityPreset("Toronto, Canada", 43.6532, -79.3832),
        CityPreset("Kuala Lumpur, Malaysia", 3.1390, 101.6869),
    )
}

interface PrayerSettingsRepository {
    fun observeSettings(): Flow<PrayerCalculationSettings>
    suspend fun updateMethod(method: PrayerCalculationMethod)
    suspend fun updateAsrMadhhab(madhhab: AsrMadhhab)
    suspend fun updateLocation(location: PrayerLocation)
    suspend fun updateAdjustments(adjustments: PrayerAdjustments)
}

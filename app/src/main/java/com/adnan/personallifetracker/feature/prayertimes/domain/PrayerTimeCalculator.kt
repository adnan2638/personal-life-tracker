package com.adnan.personallifetracker.feature.prayertimes.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure astronomical solar-position prayer-time calculator (standard PrayTimes / USNO equations).
 * Produces Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha, and Sunset for any date, coordinate,
 * timezone, and calculation method.
 */
object PrayerTimeCalculator {

    fun calculate(
        date: LocalDate,
        settings: PrayerCalculationSettings,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): DailyPrayerTimes {
        val lat = settings.location.latitude.coerceIn(-65.0, 65.0)
        val lon = settings.location.longitude.coerceIn(-180.0, 180.0)
        val tzHours = zoneId.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0

        val jd = julianDate(date.year, date.monthValue, date.dayOfMonth) - lon / (15.0 * 24.0)
        val d = jd - 2451545.0

        // Sun position at local solar noon approximation
        val (decl, eqTime) = sunPosition(d + 0.5)
        val dhuhrHours = 12.0 + tzHours - (lon / 15.0) - eqTime

        val sunriseAngle = 0.833
        val sunriseDiff = hourAngle(lat, decl, sunriseAngle)
        val sunriseHours = dhuhrHours - sunriseDiff
        val sunsetHours = dhuhrHours + sunriseDiff

        val fajrHours = dhuhrHours - hourAngle(lat, decl, settings.method.fajrAngle)
        val asrHours = dhuhrHours + asrHourAngle(lat, decl, settings.asrMadhhab.shadowFactor)
        val maghribHours = sunsetHours
        val ishaHours = settings.method.ishaMinutesAfterMaghrib?.let { mins ->
            maghribHours + mins / 60.0
        } ?: (dhuhrHours + hourAngle(lat, decl, settings.method.ishaAngle ?: 17.0))

        val adj = settings.adjustments
        return DailyPrayerTimes(
            date = date,
            fajr = hoursToLocalTime(fajrHours, adj.fajrMinutes),
            sunrise = hoursToLocalTime(sunriseHours, adj.sunriseMinutes),
            dhuhr = hoursToLocalTime(dhuhrHours, adj.dhuhrMinutes),
            asr = hoursToLocalTime(asrHours, adj.asrMinutes),
            maghrib = hoursToLocalTime(maghribHours, adj.maghribMinutes),
            isha = hoursToLocalTime(ishaHours, adj.ishaMinutes),
            sunset = hoursToLocalTime(sunsetHours, adj.maghribMinutes),
        )
    }

    fun nextPrayer(
        now: LocalDateTime,
        settings: PrayerCalculationSettings,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): NextPrayerInfo {
        val todayTimes = calculate(now.toLocalDate(), settings, zoneId)
        val todaySchedule = listOf(
            UpcomingPrayerType.FAJR to todayTimes.fajr,
            UpcomingPrayerType.DHUHR to todayTimes.dhuhr,
            UpcomingPrayerType.ASR to todayTimes.asr,
            UpcomingPrayerType.MAGHRIB to todayTimes.maghrib,
            UpcomingPrayerType.ISHA to todayTimes.isha,
        )

        val currentTime = now.toLocalTime()
        val upcomingToday = todaySchedule.firstOrNull { (_, time) -> time.isAfter(currentTime) }
        if (upcomingToday != null) {
            val targetDateTime = now.toLocalDate().atTime(upcomingToday.second)
            val remaining = Duration.between(now, targetDateTime).toMillis().coerceAtLeast(0L)
            return NextPrayerInfo(
                prayer = upcomingToday.first,
                time = upcomingToday.second,
                isTomorrow = false,
                remainingMillis = remaining,
            )
        }

        val tomorrow = now.toLocalDate().plusDays(1)
        val tomorrowFajr = calculate(tomorrow, settings, zoneId).fajr
        val targetDateTime = tomorrow.atTime(tomorrowFajr)
        val remaining = Duration.between(now, targetDateTime).toMillis().coerceAtLeast(0L)
        return NextPrayerInfo(
            prayer = UpcomingPrayerType.FAJR,
            time = tomorrowFajr,
            isTomorrow = true,
            remainingMillis = remaining,
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(d: Double): Pair<Double, Double> {
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2.0 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = radToDeg(atan2(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0
        val decl = radToDeg(asin(sinDeg(e) * sinDeg(l)))
        val eqTime = q / 15.0 - fixHour(ra)
        return decl to eqTime
    }

    private fun hourAngle(lat: Double, decl: Double, angleBelowHorizon: Double): Double {
        val num = -sinDeg(angleBelowHorizon) - sinDeg(lat) * sinDeg(decl)
        val den = cosDeg(lat) * cosDeg(decl)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun asrHourAngle(lat: Double, decl: Double, shadowFactor: Int): Double {
        val diff = kotlin.math.abs(lat - decl)
        val targetAltitude = radToDeg(atan(1.0 / (shadowFactor + tanDeg(diff))))
        val num = sinDeg(targetAltitude) - sinDeg(lat) * sinDeg(decl)
        val den = cosDeg(lat) * cosDeg(decl)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun hoursToLocalTime(hours: Double, offsetMinutes: Int): LocalTime {
        val totalMinutes = ((fixHour(hours) * 60.0) + offsetMinutes).toInt()
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        return LocalTime.of(wrapped / 60, wrapped % 60)
    }

    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double): Double = a - 24.0 * floor(a / 24.0)
    private fun degToRad(d: Double): Double = d * PI / 180.0
    private fun radToDeg(r: Double): Double = r * 180.0 / PI
    private fun sinDeg(d: Double): Double = sin(degToRad(d))
    private fun cosDeg(d: Double): Double = cos(degToRad(d))
    private fun tanDeg(d: Double): Double = tan(degToRad(d))
}

package com.adnan.personallifetracker.feature.wellbeing.domain

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WellbeingAnalyticsTest {

    private val date = LocalDate.of(2026, 12, 8)

    @Test
    fun aggregateDailyUsage_sorts_descending_and_computes_contributions() {
        val raw = listOf(
            RawAppUsage("com.app.a", "App A", 30 * 60_000L),
            RawAppUsage("com.app.b", "App B", 60 * 60_000L),
            RawAppUsage("com.app.a", "App A", 30 * 60_000L), // merged: 60m total
            RawAppUsage("com.app.zero", "Zero", 0L),
        )
        // Wait: App A = 60m, App B = 60m -> alphabetical tie-break ("App A" before "App B")
        val summary = WellbeingAnalytics.aggregateDailyUsage(date, raw)
        assertTrue(summary.hasRecords)
        assertEquals(120 * 60_000L, summary.totalTrackedForegroundMillis)
        assertEquals(2, summary.apps.size)
        assertEquals("App A", summary.apps[0].appName)
        assertEquals(50f, summary.apps[0].contributionPercent, 0.01f)
        assertEquals(50f, summary.apps[1].contributionPercent, 0.01f)
    }

    @Test
    fun aggregateDailyUsage_handles_missing_records_gracefully() {
        val summary = WellbeingAnalytics.aggregateDailyUsage(date, emptyList())
        assertFalse(summary.hasRecords)
        assertEquals(0L, summary.totalTrackedForegroundMillis)
        assertTrue(summary.apps.isEmpty())
    }

    @Test
    fun buildWeeklyOverview_fills_missing_days_and_totals() {
        val day1 = WellbeingAnalytics.aggregateDailyUsage(
            date.minusDays(2),
            listOf(RawAppUsage("pkg.1", "App 1", 40 * 60_000L)),
        )
        val today = WellbeingAnalytics.aggregateDailyUsage(
            date,
            listOf(RawAppUsage("pkg.2", "App 2", 20 * 60_000L)),
        )

        val overview = WellbeingAnalytics.buildWeeklyOverview(date, listOf(day1, today))
        assertEquals(7, overview.dailySummaries.size)
        assertEquals(2, overview.activeDaysCount)
        assertEquals(60 * 60_000L, overview.totalTrackedForegroundMillis)
    }

    @Test
    fun dayWindowMillis_clamps_to_now_for_today_and_full_day_for_past() {
        val zone = ZoneOffset.UTC
        val noonToday = date.atTime(12, 0).toInstant(zone).toEpochMilli()

        val (todayStart, todayEnd) = WellbeingAnalytics.dayWindowMillis(date, noonToday, zone)
        assertEquals(12 * 3_600_000L, todayEnd - todayStart)

        val yesterday = date.minusDays(1)
        val (pastStart, pastEnd) = WellbeingAnalytics.dayWindowMillis(yesterday, noonToday, zone)
        assertEquals(24 * 3_600_000L, pastEnd - pastStart)
    }
}

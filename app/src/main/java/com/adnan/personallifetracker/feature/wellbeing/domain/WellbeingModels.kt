package com.adnan.personallifetracker.feature.wellbeing.domain

import java.time.LocalDate
import java.time.ZoneId

data class RawAppUsage(
    val packageName: String,
    val appName: String,
    val foregroundTimeMillis: Long,
)

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val foregroundTimeMillis: Long,
    val contributionPercent: Float,
)

data class DailyUsageSummary(
    val date: LocalDate,
    val totalTrackedForegroundMillis: Long,
    val apps: List<AppUsageItem>,
    val hasRecords: Boolean,
)

data class WeeklyUsageOverview(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dailySummaries: List<DailyUsageSummary>,
    val totalTrackedForegroundMillis: Long,
    val activeDaysCount: Int,
)

enum class UsagePermissionStatus {
    GRANTED,
    DENIED,
}

data class WellbeingSnapshot(
    val permissionStatus: UsagePermissionStatus,
    val todaySummary: DailyUsageSummary,
    val weeklyOverview: WeeklyUsageOverview,
)

/**
 * Pure, deterministic aggregation and sorting helpers for Digital Wellbeing.
 */
object WellbeingAnalytics {

    fun aggregateDailyUsage(
        date: LocalDate,
        rawUsages: List<RawAppUsage>,
    ): DailyUsageSummary {
        val mergedByPackage = rawUsages
            .filter { it.foregroundTimeMillis > 0L }
            .groupBy { it.packageName }
            .map { (pkg, entries) ->
                val total = entries.sumOf { it.foregroundTimeMillis }
                val label = entries.firstOrNull { it.appName.isNotBlank() }?.appName ?: pkg
                RawAppUsage(pkg, label, total)
            }
            .sortedWith(
                compareByDescending<RawAppUsage> { it.foregroundTimeMillis }
                    .thenBy { it.appName.lowercase() },
            )

        val totalMillis = mergedByPackage.sumOf { it.foregroundTimeMillis }
        val items = mergedByPackage.map { raw ->
            val pct = if (totalMillis <= 0L) 0f else (raw.foregroundTimeMillis.toFloat() / totalMillis.toFloat()) * 100f
            AppUsageItem(
                packageName = raw.packageName,
                appName = raw.appName,
                foregroundTimeMillis = raw.foregroundTimeMillis,
                contributionPercent = pct,
            )
        }

        return DailyUsageSummary(
            date = date,
            totalTrackedForegroundMillis = totalMillis,
            apps = items,
            hasRecords = items.isNotEmpty(),
        )
    }

    fun buildWeeklyOverview(
        endDate: LocalDate,
        dailySummaries: List<DailyUsageSummary>,
    ): WeeklyUsageOverview {
        val startDate = endDate.minusDays(6)
        val byDate = dailySummaries.associateBy { it.date }
        val orderedDays = (0L..6L).map { offset ->
            val day = startDate.plusDays(offset)
            byDate[day] ?: DailyUsageSummary(
                date = day,
                totalTrackedForegroundMillis = 0L,
                apps = emptyList(),
                hasRecords = false,
            )
        }
        val total = orderedDays.sumOf { it.totalTrackedForegroundMillis }
        val activeDays = orderedDays.count { it.hasRecords }
        return WeeklyUsageOverview(
            startDate = startDate,
            endDate = endDate,
            dailySummaries = orderedDays,
            totalTrackedForegroundMillis = total,
            activeDaysCount = activeDays,
        )
    }

    fun dayWindowMillis(
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long, Long> {
        val start = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endOfDay = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = minOf(endOfDay, nowMillis).coerceAtLeast(start)
        return start to end
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            totalMinutes > 0 -> "${minutes}m"
            millis > 0 -> "<1m"
            else -> "0m"
        }
    }
}

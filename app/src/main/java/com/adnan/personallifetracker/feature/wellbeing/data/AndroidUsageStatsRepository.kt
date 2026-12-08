package com.adnan.personallifetracker.feature.wellbeing.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import com.adnan.personallifetracker.feature.wellbeing.domain.RawAppUsage
import com.adnan.personallifetracker.feature.wellbeing.domain.UsagePermissionStatus
import com.adnan.personallifetracker.feature.wellbeing.domain.UsageStatsRepository
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingAnalytics
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AndroidUsageStatsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : UsageStatsRepository {

    override fun checkPermission(): UsagePermissionStatus {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return UsagePermissionStatus.DENIED
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return if (mode == AppOpsManager.MODE_ALLOWED) {
            UsagePermissionStatus.GRANTED
        } else {
            UsagePermissionStatus.DENIED
        }
    }

    override suspend fun loadSnapshot(referenceDate: LocalDate): WellbeingSnapshot =
        withContext(Dispatchers.IO) {
            val permission = checkPermission()
            if (permission == UsagePermissionStatus.DENIED) {
                val emptyToday = WellbeingAnalytics.aggregateDailyUsage(referenceDate, emptyList())
                val emptyWeek = WellbeingAnalytics.buildWeeklyOverview(referenceDate, listOf(emptyToday))
                return@withContext WellbeingSnapshot(
                    permissionStatus = UsagePermissionStatus.DENIED,
                    todaySummary = emptyToday,
                    weeklyOverview = emptyWeek,
                )
            }

            val nowMillis = System.currentTimeMillis()
            val zoneId = ZoneId.systemDefault()
            val startDate = referenceDate.minusDays(6)
            val dailySummaries = (0L..6L).map { offset ->
                val day = startDate.plusDays(offset)
                val (start, end) = WellbeingAnalytics.dayWindowMillis(day, nowMillis, zoneId)
                val raw = queryForegroundUsageForWindow(start, end)
                WellbeingAnalytics.aggregateDailyUsage(day, raw)
            }

            val todaySummary = dailySummaries.last()
            val weeklyOverview = WellbeingAnalytics.buildWeeklyOverview(referenceDate, dailySummaries)

            WellbeingSnapshot(
                permissionStatus = UsagePermissionStatus.GRANTED,
                todaySummary = todaySummary,
                weeklyOverview = weeklyOverview,
            )
        }

    override fun loadAppIcon(packageName: String): Drawable? =
        runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()

    private fun queryForegroundUsageForWindow(startMillis: Long, endMillis: Long): List<RawAppUsage> {
        if (endMillis <= startMillis) return emptyList()
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()

        val events = runCatching { usageStatsManager.queryEvents(startMillis, endMillis) }.getOrNull()
            ?: return emptyList()

        val activeStarts = HashMap<String, Long>()
        val totals = HashMap<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val ts = event.timeStamp
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStarts.putIfAbsent(pkg, ts)
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                -> {
                    val started = activeStarts.remove(pkg)
                    if (started != null && ts > started) {
                        totals[pkg] = (totals[pkg] ?: 0L) + (ts - started)
                    }
                }
            }
        }

        // Close any session still active at the end of the query window.
        for ((pkg, started) in activeStarts) {
            if (endMillis > started) {
                totals[pkg] = (totals[pkg] ?: 0L) + (endMillis - started)
            }
        }

        // Fallback to queryAndAggregateUsageStats when event stream is empty on OEMs.
        if (totals.isEmpty()) {
            val aggregated = runCatching {
                usageStatsManager.queryAndAggregateUsageStats(startMillis, endMillis)
            }.getOrNull().orEmpty()
            aggregated.forEach { (pkg, stats) ->
                val fg = stats.totalTimeInForeground
                if (fg > 0L) totals[pkg] = fg
            }
        }

        return totals.entries.map { (pkg, duration) ->
            RawAppUsage(
                packageName = pkg,
                appName = resolveAppLabel(pkg),
                foregroundTimeMillis = duration,
            )
        }
    }

    private fun resolveAppLabel(packageName: String): String =
        runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString().trim().ifEmpty { packageName }
        }.getOrDefault(packageName)
}

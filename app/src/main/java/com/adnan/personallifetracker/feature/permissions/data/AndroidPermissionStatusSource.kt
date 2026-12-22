package com.adnan.personallifetracker.feature.permissions.data

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.adnan.personallifetracker.BuildConfig
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAccessibilityStatus
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.domain.PersonalBuildFeatures
import com.adnan.personallifetracker.feature.permissions.domain.PermissionItemStatus
import com.adnan.personallifetracker.feature.permissions.domain.PermissionKind
import com.adnan.personallifetracker.feature.permissions.domain.PermissionSetupSummary
import com.adnan.personallifetracker.feature.permissions.domain.PermissionStatusSource
import com.adnan.personallifetracker.feature.wellbeing.domain.UsagePermissionStatus
import com.adnan.personallifetracker.feature.wellbeing.domain.UsageStatsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Evaluates all permissions genuinely required by active Personal Life Tracker features.
 * Deliberately excludes Install Unknown Apps (not required by this application).
 */
@Singleton
class AndroidPermissionStatusSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val usageStatsRepository: UsageStatsRepository,
    private val deepFocusPermissionSource: DeepFocusPermissionSource,
) : PermissionStatusSource {

    override fun evaluateAll(): PermissionSetupSummary {
        val items = buildList {
            add(
                PermissionItemStatus(
                    kind = PermissionKind.NOTIFICATIONS,
                    title = "Notifications",
                    featureLabel = "Reminders, Prayer & Pomodoro Alerts",
                    reason = "Allows scheduled task, habit, prayer, and Pomodoro completion alerts to appear on your device.",
                    isGranted = areNotificationsGranted(),
                    requiresSystemSettings = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
                ),
            )
            add(
                PermissionItemStatus(
                    kind = PermissionKind.USAGE_ACCESS,
                    title = "Usage Access",
                    featureLabel = "Digital Wellbeing",
                    reason = "Allows Android's UsageStatsManager to summarize your daily foreground app usage locally on this device.",
                    isGranted = usageStatsRepository.checkPermission() == UsagePermissionStatus.GRANTED,
                    requiresSystemSettings = true,
                ),
            )
            add(
                PermissionItemStatus(
                    kind = PermissionKind.EXACT_ALARMS,
                    title = "Alarms & Reminders",
                    featureLabel = "Reliable Scheduled Reminders",
                    reason = "Ensures scheduled reminders and focus timers fire at their exact configured times.",
                    isGranted = canScheduleExactAlarms(),
                    requiresSystemSettings = true,
                ),
            )
            add(
                PermissionItemStatus(
                    kind = PermissionKind.BATTERY_OPTIMIZATION,
                    title = "Unrestricted Background Battery",
                    featureLabel = "Background Reminders & Timers",
                    reason = "Prevents the system from delaying scheduled alarms while the device is idle.",
                    isGranted = isIgnoringBatteryOptimizations(),
                    requiresSystemSettings = true,
                ),
            )
            if (PersonalBuildFeatures.deepFocusVisible(BuildConfig.PERSONAL_BUILD)) {
                add(
                    PermissionItemStatus(
                        kind = PermissionKind.ACCESSIBILITY_DEEP_FOCUS,
                        title = "Deep Focus Accessibility Service",
                        featureLabel = "Deep Focus App Blocking",
                        reason = "Detects foreground app switches during an active Deep Focus session so blocked apps can be covered.",
                        isGranted = deepFocusPermissionSource.accessibilityStatus() == DeepFocusAccessibilityStatus.ENABLED,
                        requiresSystemSettings = true,
                    ),
                )
            }
        }
        return PermissionSetupSummary(items = items)
    }

    private fun areNotificationsGranted(): Boolean {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return enabled
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        return enabled && granted
    }

    private fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}

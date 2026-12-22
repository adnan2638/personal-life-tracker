package com.adnan.personallifetracker.feature.permissions.domain

enum class PermissionKind {
    NOTIFICATIONS,
    USAGE_ACCESS,
    EXACT_ALARMS,
    BATTERY_OPTIMIZATION,
    ACCESSIBILITY_DEEP_FOCUS,
}

data class PermissionItemStatus(
    val kind: PermissionKind,
    val title: String,
    val featureLabel: String,
    val reason: String,
    val isGranted: Boolean,
    val requiresSystemSettings: Boolean,
)

data class PermissionSetupSummary(
    val items: List<PermissionItemStatus>,
) {
    val grantedCount: Int get() = items.count { it.isGranted }
    val totalCount: Int get() = items.size
    val isComplete: Boolean get() = items.isNotEmpty() && grantedCount == totalCount
}

interface PermissionStatusSource {
    fun evaluateAll(): PermissionSetupSummary
}

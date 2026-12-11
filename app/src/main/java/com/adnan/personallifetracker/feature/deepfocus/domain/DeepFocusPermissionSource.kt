package com.adnan.personallifetracker.feature.deepfocus.domain

/** Status of the one platform capability Deep Focus depends on: the accessibility service. */
enum class DeepFocusAccessibilityStatus {
    ENABLED,
    DISABLED,
}

/**
 * Reports whether the Deep Focus accessibility service is enabled in Android settings.
 * Implemented on Android in the data layer; the UI explains and requests consent before ever
 * sending the user to the system Accessibility screen.
 */
interface DeepFocusPermissionSource {
    fun accessibilityStatus(): DeepFocusAccessibilityStatus

    val isAccessibilityEnabled: Boolean
        get() = accessibilityStatus() == DeepFocusAccessibilityStatus.ENABLED
}

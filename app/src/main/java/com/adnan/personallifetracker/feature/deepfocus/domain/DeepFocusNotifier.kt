package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Ongoing session notification used as an always-available safety exit. Kept as an interface
 * so the domain and tests never touch the Android notification system.
 */
interface DeepFocusNotifier {
    /** Posts (or refreshes) the ongoing "session active until …" notification. */
    fun showSessionActive(endAtEpochMillis: Long)

    /** Removes the session notification; safe to call when none is shown. */
    fun cancelSessionNotification()
}

package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Preset Deep Focus session lengths. Deep Focus is not a timer: the duration only bounds how
 * long app blocking stays armed, and [MAX_SESSION_MILLIS] doubles as the hard safety cap so no
 * stored state can ever block apps indefinitely.
 */
enum class DeepFocusDuration(val minutes: Int, val label: String) {
    MINUTES_30(30, "30 minutes"),
    HOUR_1(60, "1 hour"),
    HOUR_2(120, "2 hours"),
    HOUR_4(240, "4 hours");

    val durationMillis: Long get() = minutes * 60_000L

    companion object {
        /** Hard cap: sessions longer than this are treated as corrupt and never enforced. */
        val MAX_SESSION_MILLIS: Long = HOUR_4.durationMillis

        fun fromMinutes(minutes: Int): DeepFocusDuration? =
            entries.firstOrNull { it.minutes == minutes }
    }
}

/** User configuration: master switch plus the blocked and always-allowed package sets. */
data class DeepFocusConfig(
    val enabled: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val allowedPackages: Set<String> = emptySet(),
)

/**
 * A running restriction session. The blocked/allowed sets are snapshotted when the session
 * starts so mid-session edits never change the rules under the user's feet.
 */
data class DeepFocusSession(
    val startedAtEpochMillis: Long,
    val endAtEpochMillis: Long,
    val blockedPackages: Set<String>,
    val allowedPackages: Set<String>,
) {
    val durationMillis: Long get() = endAtEpochMillis - startedAtEpochMillis
}

/** A launchable app shown in the blocked/allowed pickers (label resolved on device). */
data class DeepFocusAppEntry(
    val packageName: String,
    val label: String,
)

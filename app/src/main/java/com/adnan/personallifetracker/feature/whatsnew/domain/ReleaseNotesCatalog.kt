package com.adnan.personallifetracker.feature.whatsnew.domain

/**
 * Concise, factual release notes for a specific app version.
 *
 * Only features actually implemented in the codebase may be listed here.
 */
data class ReleaseNote(
    val versionName: String,
    val title: String,
    val summary: String,
    val highlights: List<String>,
)

object ReleaseNotesCatalog {

    val allReleases: List<ReleaseNote> = listOf(
        ReleaseNote(
            versionName = "0.2.0",
            title = "Goals, Release Notes & Data Safety",
            summary = "Track long-term goals alongside your daily schedule, and inspect how your data stays on this device.",
            highlights = listOf(
                "Goals tab: create long-term goals, update manual 0–100% progress, confirm completion explicitly, and soft-archive without losing history.",
                "Local Data & Safety screen in Settings: clear overview of on-device storage and record preservation guarantees.",
                "What's New: concise release notes shown once after an app update and available anytime in Settings.",
                "Unified Today, Plan, Track, and Insights tabs built on the offline-first Calm Precision design system.",
            ),
        ),
        ReleaseNote(
            versionName = "0.1.0",
            title = "Core Daily Execution Foundation",
            summary = "Offline-first daily task, habit, calendar planning, and consistency tracking.",
            highlights = listOf(
                "Today view with next scheduled task hero, chronological timeline, and quick habit check-ins.",
                "Plan calendar with date navigation and task lifecycle tracking (planned, in progress, completed, partial).",
                "Habits with daily or weekly targets, streaks, and preserved completion history.",
                "Insights with daily and weekly completion breakdowns derived from recorded activity.",
            ),
        ),
    )

    /**
     * Returns the release note matching [versionName] (normalized numerically when possible),
     * or null if no release note is catalogued for that version.
     */
    fun forVersion(versionName: String): ReleaseNote? {
        val exact = allReleases.firstOrNull { it.versionName == versionName.trim() }
        if (exact != null) return exact
        return allReleases.firstOrNull { note ->
            AppVersionComparator.compare(note.versionName, versionName) == 0
        }
    }

    /** Latest catalogued release note (fallback for manual "What's New" viewing in Settings). */
    fun latestOrForVersion(versionName: String): ReleaseNote =
        forVersion(versionName) ?: allReleases.first()
}

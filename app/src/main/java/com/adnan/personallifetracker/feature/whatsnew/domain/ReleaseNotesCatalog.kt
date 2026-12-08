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
            versionName = "0.4.0",
            title = "Update Checks",
            summary = "See when a newer release is published on GitHub, without an account.",
            highlights = listOf(
                "Settings gains a Check for updates screen that compares this build with the newest release published on GitHub and shows its notes.",
                "Updates download from the release page in your browser, so installing stays fully under your control — nothing installs silently.",
                "At most one quiet launch check per day, shown only when you are several releases behind, and a release you decline is never offered again.",
                "The update check is the only feature that uses the internet: it fetches public release metadata and sends nothing about you or your data.",
            ),
        ),
        ReleaseNote(
            versionName = "0.3.0",
            title = "Reliable Reminders",
            summary = "Set reminders for tasks and habits, and know exactly when they will fire.",
            highlights = listOf(
                "Task reminders: set a date and time on any task, choose once or every day, and edit or cancel it at any moment.",
                "Habit reminders: the habit reminder toggle now really schedules a daily check-in at your chosen time instead of only saving a flag.",
                "Reliability: reminders are restored after a reboot, after the app updates, and after a time-zone change, with a periodic background check re-arming anything Android drops.",
                "Honest status: every reminder shows whether it is armed, paused, or blocked, plus the notification and exact-alarm permissions that decide delivery.",
                "Reminders are included in local backup and restore, and they never mark a task or habit as done for you.",
            ),
        ),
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

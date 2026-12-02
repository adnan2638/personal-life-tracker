package com.adnan.personallifetracker.feature.whatsnew.domain

/**
 * Outcome of evaluating whether What's New should be presented on app launch.
 */
sealed interface WhatsNewLaunchDecision {
    /**
     * Fresh installation: no baseline version existed yet.
     * The current version is recorded silently so What's New is not shown on first install,
     * while future app updates will be detected against this baseline.
     */
    data class FirstInstallRecorded(val recordedVersion: String) : WhatsNewLaunchDecision

    /** Installed version is not newer than the last seen version (or has no release note). */
    data object DoNotShow : WhatsNewLaunchDecision

    /** Installed version is newer than the last seen version; present [releaseNote] once. */
    data class Show(val releaseNote: ReleaseNote) : WhatsNewLaunchDecision
}

/**
 * Evaluates What's New visibility on launch and handles baseline persistence for first installs.
 *
 * Rules:
 *  1. First install (`lastSeen == null`): record current `versionName` as baseline and do NOT
 *     show the What's New dialog on first launch.
 *  2. Same or older version (`!isNewer(installed, lastSeen)`): do NOT show.
 *  3. Newer version (`isNewer(installed, lastSeen)`):
 *     - If a `ReleaseNote` exists for `installed`, return [WhatsNewLaunchDecision.Show].
 *       `lastSeen` is updated when the user dismisses (so configuration change does not lose
 *       the sheet mid-view, and once dismissed it never reappears for this version).
 *     - If no `ReleaseNote` is catalogued for `installed`, advance `lastSeen` silently and
 *       return [WhatsNewLaunchDecision.DoNotShow].
 */
class EvaluateWhatsNewOnLaunchUseCase(
    private val preferences: WhatsNewPreferencesRepository,
    private val versionProvider: InstalledAppVersionProvider,
) {
    suspend operator fun invoke(): WhatsNewLaunchDecision {
        val installed = versionProvider.versionName.trim()
        if (installed.isEmpty() || AppVersionComparator.parseSegments(installed) == null) {
            return WhatsNewLaunchDecision.DoNotShow
        }

        val lastSeen = preferences.getLastSeenVersion()?.trim()?.ifEmpty { null }
        if (lastSeen == null) {
            preferences.setLastSeenVersion(installed)
            return WhatsNewLaunchDecision.FirstInstallRecorded(installed)
        }

        if (AppVersionComparator.parseSegments(lastSeen) == null) {
            // Corrupted stored value: reset baseline safely without spamming the user.
            preferences.setLastSeenVersion(installed)
            return WhatsNewLaunchDecision.DoNotShow
        }

        if (!AppVersionComparator.isNewer(installed, lastSeen)) {
            return WhatsNewLaunchDecision.DoNotShow
        }

        val releaseNote = ReleaseNotesCatalog.forVersion(installed)
        if (releaseNote == null) {
            preferences.setLastSeenVersion(installed)
            return WhatsNewLaunchDecision.DoNotShow
        }

        return WhatsNewLaunchDecision.Show(releaseNote)
    }
}

/** Marks a release version as seen so What's New is not shown again until a newer update. */
class DismissWhatsNewUseCase(
    private val preferences: WhatsNewPreferencesRepository,
) {
    suspend operator fun invoke(versionName: String) {
        val trimmed = versionName.trim()
        if (trimmed.isNotEmpty()) {
            preferences.setLastSeenVersion(trimmed)
        }
    }
}

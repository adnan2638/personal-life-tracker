package com.adnan.personallifetracker.feature.appupdate.domain

import com.adnan.personallifetracker.feature.whatsnew.domain.AppVersionComparator
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider

/**
 * Pure rules deciding whether a published release should be offered to this installation.
 *
 * Kept free of Android and network types so the policy is unit-testable and identical for the
 * manual "Check for updates" action and the launch-time check.
 */
object AppUpdatePolicy {

    /** Installations behind by more than this many minor releases are treated as a major jump. */
    const val MAJOR_JUMP_MINOR_THRESHOLD = 3

    /**
     * True only when [release] is strictly newer than [installedVersionName] under the shared
     * version comparator. Invalid versions never produce an update offer.
     */
    fun isUpdateAvailable(installedVersionName: String, release: AvailableRelease): Boolean =
        AppVersionComparator.isNewer(release.versionName, installedVersionName)

    /**
     * True when a launch-time prompt is allowed: the check must be recent, must not already have
     * been offered, and the device must be several minor versions behind (so reminder-style
     * steady-state users are not interrupted by single point releases).
     */
    fun shouldPromptOnLaunch(
        result: UpdateCheckResult,
        lastPromptedVersion: String?,
        lastCheckedAtMillis: Long?,
        nowMillis: Long,
        minCheckIntervalMillis: Long,
    ): Boolean {
        val available = result as? UpdateCheckResult.UpdateAvailable ?: return false
        if (lastPromptedVersion != null &&
            AppVersionComparator.compare(lastPromptedVersion, available.release.versionName) == 0
        ) {
            return false
        }
        if (lastCheckedAtMillis != null && nowMillis - lastCheckedAtMillis < minCheckIntervalMillis) {
            return false
        }
        return isMajorJump(available.installedVersionName, available.release.versionName)
    }

    /**
     * True when moving from [installedVersionName] to [candidateVersionName] skips
     * [MAJOR_JUMP_MINOR_THRESHOLD] or more minor releases within the same major version.
     * Crossing a major version is also a jump.
     */
    fun isMajorJump(installedVersionName: String, candidateVersionName: String): Boolean {
        val installed = AppVersionComparator.parseSegments(installedVersionName) ?: return false
        val candidate = AppVersionComparator.parseSegments(candidateVersionName) ?: return false
        val installedMajor = installed.getOrElse(0) { 0 }
        val candidateMajor = candidate.getOrElse(0) { 0 }
        if (candidateMajor != installedMajor) return true
        val installedMinor = installed.getOrElse(1) { 0 }
        val candidateMinor = candidate.getOrElse(1) { 0 }
        return candidateMinor - installedMinor >= MAJOR_JUMP_MINOR_THRESHOLD
    }
}

/**
 * Compares the installed build against the newest published release.
 *
 * Success (`UpToDate` / `UpdateAvailable`) is reported honestly; every transport or parsing
 * problem becomes [UpdateCheckResult.Failed] and is never presented as "up to date".
 */
class CheckForAppUpdateUseCase(
    private val releaseSource: LatestReleaseSource,
    private val versionProvider: InstalledAppVersionProvider,
) {
    suspend operator fun invoke(): UpdateCheckResult {
        val installed = versionProvider.versionName.trim()
        if (installed.isEmpty() || AppVersionComparator.parseSegments(installed) == null) {
            return UpdateCheckResult.Failed(
                reason = UpdateCheckFailure.MALFORMED_RESPONSE,
                detail = "Installed version name is not comparable.",
            )
        }

        val release = try {
            releaseSource.fetchLatestRelease()
        } catch (error: UpdateSourceException) {
            return UpdateCheckResult.Failed(reason = error.reason, detail = error.detail)
        } catch (error: Exception) {
            return UpdateCheckResult.Failed(
                reason = UpdateCheckFailure.UNKNOWN,
                detail = error.message,
            )
        }

        return if (AppUpdatePolicy.isUpdateAvailable(installed, release)) {
            UpdateCheckResult.UpdateAvailable(release = release, installedVersionName = installed)
        } else {
            UpdateCheckResult.UpToDate(
                installedVersionName = installed,
                latestVersionName = release.versionName,
            )
        }
    }
}

/**
 * Decides and records whether a launch-time "update available" prompt should be shown.
 *
 * The available version is recorded as prompted *before* the UI is told to show it, so a process
 * death mid-dialog cannot produce a prompt loop; the user can always check manually afterwards.
 */
class EvaluateUpdatePromptOnLaunchUseCase(
    private val preferences: AppUpdatePreferencesRepository,
    private val checkForUpdate: CheckForAppUpdateUseCase,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val minCheckIntervalMillis: Long = DEFAULT_MIN_CHECK_INTERVAL_MILLIS,
) {
    suspend operator fun invoke(): AvailableRelease? {
        val lastChecked = runCatching { preferences.getLastCheckedAtMillis() }.getOrNull()
        val now = nowMillis()
        if (lastChecked != null && now - lastChecked < minCheckIntervalMillis) return null

        val result = checkForUpdate()
        if (result !is UpdateCheckResult.UpdateAvailable) return null
        runCatching { preferences.setLastCheckedAtMillis(now) }

        val lastPrompted = runCatching { preferences.getLastPromptedVersion() }.getOrNull()
        if (!AppUpdatePolicy.shouldPromptOnLaunch(
                result = result,
                lastPromptedVersion = lastPrompted,
                lastCheckedAtMillis = lastChecked,
                nowMillis = now,
                minCheckIntervalMillis = minCheckIntervalMillis,
            )
        ) {
            return null
        }

        runCatching { preferences.setLastPromptedVersion(result.release.versionName) }
        return result.release
    }

    companion object {
        /** At most one launch-time update check per day. */
        const val DEFAULT_MIN_CHECK_INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1000L
    }
}

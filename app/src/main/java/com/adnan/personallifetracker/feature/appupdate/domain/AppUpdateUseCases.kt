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

    /**
     * True only when [release] is strictly newer than [installedVersionName] under the shared
     * version comparator. Invalid versions never produce an update offer.
     */
    fun isUpdateAvailable(installedVersionName: String, release: AvailableRelease): Boolean =
        AppVersionComparator.isNewer(release.versionName, installedVersionName)

    /**
     * True when a launch-time prompt is allowed.
     *
     * Every strictly newer stable release qualifies — including a single step such as
     * `0.3.0 -> 0.4.0` and ordinary patch releases — because the user should not have to wait
     * for an arbitrary number of skipped versions before being told a newer build exists. The
     * prompt still stays quiet and non-repeating:
     *  - the same release is never offered twice ([lastPromptedVersion] is recorded when shown),
     *  - at most one check/prompt happens per [minCheckIntervalMillis] window.
     */
    fun shouldPromptOnLaunch(
        result: UpdateCheckResult,
        lastPromptedVersion: String?,
        lastCheckedAtMillis: Long?,
        nowMillis: Long,
        minCheckIntervalMillis: Long,
    ): Boolean {
        val available = result as? UpdateCheckResult.UpdateAvailable ?: return false
        if (!isUpdateAvailable(available.installedVersionName, available.release)) return false

        val alreadyOffered = lastPromptedVersion != null &&
            AppVersionComparator.compare(lastPromptedVersion, available.release.versionName) == 0
        if (alreadyOffered) return false

        if (lastCheckedAtMillis != null && nowMillis - lastCheckedAtMillis < minCheckIntervalMillis) {
            return false
        }
        return true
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
 * At most one check runs per [DEFAULT_MIN_CHECK_INTERVAL_MILLIS] window, and every definite
 * outcome consumes that window. Any newer stable release can prompt, but each release is offered
 * at most once: the available version is recorded as prompted *before* the UI is told to show it,
 * so a process death mid-dialog cannot produce a prompt loop; the user can always check manually
 * afterwards.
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
        // Any definite answer (up to date or update available) consumes the interval, so an
        // up-to-date device is not re-checked on every single launch. Failures are not recorded,
        // keeping the next launch free to retry.
        if (result !is UpdateCheckResult.Failed) {
            runCatching { preferences.setLastCheckedAtMillis(now) }
        }
        if (result !is UpdateCheckResult.UpdateAvailable) return null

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

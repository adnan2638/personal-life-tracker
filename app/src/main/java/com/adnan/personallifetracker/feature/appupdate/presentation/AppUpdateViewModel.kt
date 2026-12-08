package com.adnan.personallifetracker.feature.appupdate.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.appupdate.domain.AppUpdatePreferencesRepository
import com.adnan.personallifetracker.feature.appupdate.domain.AvailableRelease
import com.adnan.personallifetracker.feature.appupdate.domain.CheckForAppUpdateUseCase
import com.adnan.personallifetracker.feature.appupdate.domain.EvaluateUpdatePromptOnLaunchUseCase
import com.adnan.personallifetracker.feature.appupdate.domain.LatestReleaseSource
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckFailure
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckResult
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateDownloadLauncher
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Manual "Check for updates" progress/state shown on the Update screen. */
data class AppUpdateUiState(
    val installedVersionName: String = "",
    val isChecking: Boolean = false,
    val result: UpdateCheckResult? = null,
    val lastCheckedAtMillis: Long? = null,
    val launchPromptRelease: AvailableRelease? = null,
    val downloadFailed: Boolean = false,
) {
    val availableRelease: AvailableRelease?
        get() = (result as? UpdateCheckResult.UpdateAvailable)?.release
}

/**
 * Owns the manual update check and the one-at-a-time launch-time update prompt.
 *
 * The launch check runs at most once per process, at most once per day, and prompts for any
 * strictly newer stable release (once per release); every failure is silent at launch and
 * reported only when the user explicitly asks to check.
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val releaseSource: LatestReleaseSource,
    private val preferences: AppUpdatePreferencesRepository,
    private val downloadLauncher: UpdateDownloadLauncher,
    versionProvider: InstalledAppVersionProvider,
) : ViewModel() {

    private val checkForUpdate = CheckForAppUpdateUseCase(releaseSource, versionProvider)
    private val evaluateOnLaunch = EvaluateUpdatePromptOnLaunchUseCase(
        preferences = preferences,
        checkForUpdate = checkForUpdate,
    )

    private val _state = MutableStateFlow(
        AppUpdateUiState(installedVersionName = versionProvider.versionName),
    )
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    private var launchCheckStarted = false

    /** Invoked once by the nav host; safe to call on every recomposition. */
    fun runLaunchCheckOnce() {
        if (launchCheckStarted) return
        launchCheckStarted = true
        viewModelScope.launch {
            val release = runCatching { evaluateOnLaunch() }.getOrNull() ?: return@launch
            _state.value = _state.value.copy(launchPromptRelease = release)
        }
    }

    /** Explicit user-initiated check. Always reports a definite outcome, including failures. */
    fun checkForUpdates() {
        if (_state.value.isChecking) return
        _state.value = _state.value.copy(
            isChecking = true,
            result = null,
            downloadFailed = false,
        )
        viewModelScope.launch {
            val result = checkForUpdate()
            if (result !is UpdateCheckResult.Failed) {
                runCatching { preferences.setLastCheckedAtMillis(System.currentTimeMillis()) }
            }
            val lastChecked = runCatching { preferences.getLastCheckedAtMillis() }.getOrNull()
            _state.value = _state.value.copy(
                isChecking = false,
                result = result,
                lastCheckedAtMillis = lastChecked,
            )
        }
    }

    fun openDownloadFor(result: UpdateCheckResult.UpdateAvailable) {
        viewModelScope.launch {
            val opened = runCatching { downloadLauncher.openDownload(result.release) }
                .getOrDefault(false)
            if (!opened) {
                _state.value = _state.value.copy(downloadFailed = true)
            }
        }
    }

    fun openDownloadFromLaunchPrompt() {
        val release = _state.value.launchPromptRelease ?: return
        viewModelScope.launch {
            runCatching { downloadLauncher.openDownload(release) }
        }
    }

    fun dismissLaunchPrompt() {
        _state.value = _state.value.copy(launchPromptRelease = null)
    }

    fun clearDownloadFailure() {
        _state.value = _state.value.copy(downloadFailed = false)
    }
}

/** Human-readable, non-alarming explanation for each failure mode. */
fun UpdateCheckFailure.toUserMessage(): String = when (this) {
    UpdateCheckFailure.NETWORK_UNAVAILABLE ->
        "Couldn't reach GitHub. Check your internet connection and try again."
    UpdateCheckFailure.HTTP_ERROR ->
        "GitHub returned an error. Try again in a moment."
    UpdateCheckFailure.RATE_LIMITED ->
        "GitHub is temporarily limiting update checks. Try again later."
    UpdateCheckFailure.NO_PUBLIC_RELEASES ->
        "No public release has been published yet, so there is nothing to install."
    UpdateCheckFailure.MALFORMED_RESPONSE ->
        "The published release information couldn't be read."
    UpdateCheckFailure.UNKNOWN ->
        "The update check failed unexpectedly."
}

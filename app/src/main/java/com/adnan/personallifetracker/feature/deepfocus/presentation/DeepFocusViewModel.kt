package com.adnan.personallifetracker.feature.deepfocus.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAccessibilityStatus
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusDuration
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicy
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.RevalidateDeepFocusSessionUseCase
import com.adnan.personallifetracker.feature.deepfocus.domain.StartDeepFocusSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeepFocusUiState(
    val isLoading: Boolean = true,
    /**
     * Master switch: when OFF no session can start and blocking is suspended. An already
     * running session is never ended early by the switch — it keeps its clock and still
     * expires automatically at its configured end time (full-session rule).
     */
    val isEnabled: Boolean = false,
    val blockedPackages: Set<String> = emptySet(),
    val allowedPackages: Set<String> = emptySet(),
    /** Display labels for the selected packages (resolved on device). */
    val blockedLabels: Map<String, String> = emptyMap(),
    val allowedLabels: Map<String, String> = emptyMap(),
    /** End time of the running session, or null when no session is active. */
    val sessionEndAt: Long? = null,
    val accessibilityEnabled: Boolean = false,
    val error: String? = null,
    val message: String? = null,
) {
    val canStartSession: Boolean
        get() = isEnabled && accessibilityEnabled && blockedPackages.isNotEmpty()
}

@HiltViewModel
class DeepFocusViewModel @Inject constructor(
    private val repository: DeepFocusRepository,
    private val permissionSource: DeepFocusPermissionSource,
    private val appCatalog: DeepFocusAppCatalog,
    private val notifier: DeepFocusNotifier,
) : ViewModel() {

    // Use cases are plain domain objects built from the injected repository (repo convention).
    private val startSessionUseCase = StartDeepFocusSessionUseCase(repository)
    private val accessibilityState = MutableStateFlow(permissionSource.accessibilityStatus())
    private val _error = MutableStateFlow<String?>(null)
    private val _message = MutableStateFlow<String?>(null)

    val state: StateFlow<DeepFocusUiState> = combine(
        repository.observeConfig(),
        repository.observeSession(),
        accessibilityState,
        combine(_error, _message) { error, message -> error to message },
    ) { config, session, accessibility, (error, message) ->
        DeepFocusUiState(
            isLoading = false,
            isEnabled = config.enabled,
            blockedPackages = config.blockedPackages,
            allowedPackages = config.allowedPackages,
            blockedLabels = config.blockedPackages.associateWith { appCatalog.labelFor(it) },
            allowedLabels = config.allowedPackages.associateWith { appCatalog.labelFor(it) },
            sessionEndAt = session?.endAtEpochMillis,
            accessibilityEnabled = accessibility == DeepFocusAccessibilityStatus.ENABLED,
            error = error,
            message = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeepFocusUiState(),
    )

    init {
        viewModelScope.launch {
            // App-restart / process-death cleanup: an expired or corrupt stored session is
            // cleared at startup (a still-running session is preserved until its end time),
            // and a stale status notification is dropped with it.
            runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .onSuccess { clearedStaleSession ->
                    if (clearedStaleSession) notifier.cancelSessionNotification()
                }
                .onFailure { _error.value = it.message }
            // Stored selections for apps uninstalled since they were picked are pruned so a
            // session can never be armed by (or claim to block) a package that no longer
            // exists. Own-package entries are already stripped by the repository on read.
            runCatching {
                withContext(Dispatchers.IO) {
                    val config = repository.getConfig()
                    val keptBlocked = config.blockedPackages
                        .filter { appCatalog.isInstalled(it) }
                        .toSet()
                    val keptAllowed = config.allowedPackages
                        .filter { appCatalog.isInstalled(it) }
                        .toSet()
                    if (keptBlocked != config.blockedPackages) {
                        repository.setBlockedPackages(keptBlocked)
                    }
                    if (keptAllowed != config.allowedPackages) {
                        repository.setAllowedPackages(keptAllowed)
                    }
                }
            }.onFailure { _error.value = it.message }
        }
        refreshPermissions()
    }

    /**
     * Clears the stored session when the screen's clock shows it has reached its scheduled
     * end (used when the accessibility service/block screen is not running to notice first).
     * A still-running session is preserved untouched.
     */
    fun revalidateExpiredSession() {
        viewModelScope.launch {
            runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .onSuccess { cleared ->
                    if (cleared) notifier.cancelSessionNotification()
                }
                .onFailure { _error.value = it.message }
        }
    }

    /** Re-reads the accessibility status; called whenever the screen resumes. */
    fun refreshPermissions() {
        accessibilityState.value = permissionSource.accessibilityStatus()
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setEnabled(enabled)
                val session = repository.getSession()
                val active = session != null &&
                    DeepFocusPolicy.isActive(session, System.currentTimeMillis())

                if (active) {
                    notifier.showSessionActive(session!!.endAtEpochMillis)
                    _message.value = if (enabled) {
                        "Deep Focus on — a session is running until its scheduled end time."
                    } else {
                        "Deep Focus off for new sessions — current session continues until its scheduled end."
                    }
                } else {
                    notifier.cancelSessionNotification()
                    if (!enabled) {
                        _message.value = "Deep Focus off — new sessions are disabled."
                    }
                }
            }.onFailure { _error.value = it.message }
        }
    }

    fun startSession(duration: DeepFocusDuration) {
        viewModelScope.launch {
            runCatching {
                // Never arm blocking the platform cannot enforce (Bug C): re-read the real
                // accessibility state at start time rather than trusting a stale snapshot.
                require(permissionSource.accessibilityStatus() ==
                    DeepFocusAccessibilityStatus.ENABLED) {
                    "Enable the accessibility service first — without it, no app can be blocked."
                }
                val session = startSessionUseCase(duration)
                notifier.showSessionActive(session.endAtEpochMillis)
                _message.value = "Session started — apps stay blocked until the session ends."
            }.onFailure { _error.value = it.message }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearMessage() {
        _message.value = null
    }
}

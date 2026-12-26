package com.adnan.personallifetracker.feature.deepfocus.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppEntry
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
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

/**
 * Backs both app pickers (blocked list and always-allowed whitelist). Selections write
 * straight through to the Deep Focus configuration; an active session keeps its start-time
 * snapshot until it ends.
 */
@HiltViewModel
class DeepFocusPickerViewModel @Inject constructor(
    private val repository: DeepFocusRepository,
    private val appCatalog: DeepFocusAppCatalog,
) : ViewModel() {

    enum class Mode { BLOCKED, ALLOWED }

    data class DeepFocusPickerUiState(
        val mode: Mode? = null,
        val apps: List<DeepFocusAppEntry> = emptyList(),
        val selected: Set<String> = emptySet(),
        /** Packages currently in the opposite list (shown so the move is understandable). */
        val otherSelected: Set<String> = emptySet(),
        val isLoading: Boolean = true,
        val error: String? = null,
    )

    private val modeFlow = MutableStateFlow<Mode?>(null)
    private val appsFlow = MutableStateFlow<List<DeepFocusAppEntry>>(emptyList())
    private val _error = MutableStateFlow<String?>(null)

    val state: StateFlow<DeepFocusPickerUiState> = combine(
        modeFlow,
        repository.observeConfig(),
        appsFlow,
        _error,
    ) { mode, config, apps, error ->
        val selected = when (mode) {
            Mode.BLOCKED -> config.blockedPackages
            Mode.ALLOWED -> config.allowedPackages
            null -> emptySet()
        }
        // The blocked/allowed lists are mutually exclusive (enforced atomically by the
        // repository); surface the opposite list so selecting an app here visibly moves it.
        val otherSelected = when (mode) {
            Mode.BLOCKED -> config.allowedPackages
            Mode.ALLOWED -> config.blockedPackages
            null -> emptySet()
        }
        DeepFocusPickerUiState(
            mode = mode,
            apps = apps,
            selected = selected,
            otherSelected = otherSelected,
            isLoading = mode == null,
            error = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeepFocusPickerUiState(),
    )

    /** Loads the app list once per picker instance. */
    fun load(mode: Mode) {
        if (modeFlow.value == mode) return
        modeFlow.value = mode
        viewModelScope.launch {
            runCatching { pruneUninstalledSelections() }
                .onFailure { _error.value = it.message }
            val apps = withContext(Dispatchers.IO) {
                runCatching { appCatalog.launchableApps() }.getOrDefault(emptyList())
            }
            appsFlow.value = apps
        }
    }

    fun toggle(packageName: String) {
        viewModelScope.launch {
            runCatching {
                // Atomic repository toggle (single DataStore transaction): rapid taps can
                // no longer overwrite each other through a read-then-write race.
                when (modeFlow.value) {
                    Mode.BLOCKED -> repository.toggleBlockedPackage(packageName)
                    Mode.ALLOWED -> repository.toggleAllowedPackage(packageName)
                    null -> Unit
                }
            }.onFailure { _error.value = it.message }
        }
    }

    /**
     * Drops stored selections for apps that are no longer installed (uninstalled since they
     * were picked). Persisted once on load so stale packages never satisfy "at least one
     * blocked app" and never show as ghost selections.
     */
    private suspend fun pruneUninstalledSelections() {
        // PackageManager lookups are IPC: keep them off the main thread.
        withContext(Dispatchers.IO) {
            val config = repository.getConfig()
            val blocked = config.blockedPackages
            val allowed = config.allowedPackages
            val keptBlocked = blocked.filter { appCatalog.isInstalled(it) }.toSet()
            val keptAllowed = allowed.filter { appCatalog.isInstalled(it) }.toSet()
            if (keptBlocked != blocked) repository.setBlockedPackages(keptBlocked)
            if (keptAllowed != allowed) repository.setAllowedPackages(keptAllowed)
        }
    }

    fun clearError() {
        _error.value = null
    }
}

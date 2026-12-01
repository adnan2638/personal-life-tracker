package com.adnan.personallifetracker.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.settings.domain.BackupDocumentGateway
import com.adnan.personallifetracker.feature.settings.domain.BackupPayload
import com.adnan.personallifetracker.feature.settings.domain.BackupRecordCounts
import com.adnan.personallifetracker.feature.settings.domain.ConfirmBackupRestoreUseCase
import com.adnan.personallifetracker.feature.settings.domain.DataSafetyRepository
import com.adnan.personallifetracker.feature.settings.domain.ExecuteRestoreOutcome
import com.adnan.personallifetracker.feature.settings.domain.ExportBackupOutcome
import com.adnan.personallifetracker.feature.settings.domain.ExportBackupToDocumentUseCase
import com.adnan.personallifetracker.feature.settings.domain.GetLocalDataSummaryUseCase
import com.adnan.personallifetracker.feature.settings.domain.PrepareBackupRestoreUseCase
import com.adnan.personallifetracker.feature.settings.domain.PrepareRestoreOutcome
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.whatsnew.domain.InstalledAppVersionProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PendingRestoreConfirmation(
    val payload: BackupPayload,
    val incomingCounts: BackupRecordCounts,
    val existingCounts: BackupRecordCounts,
)

data class DataSafetyUiState(
    val appVersionName: String = "",
    val appVersionCode: Long = 0L,
    val localCounts: BackupRecordCounts = BackupRecordCounts(),
    val isLoadingCounts: Boolean = true,
    val isBusy: Boolean = false,
    val pendingRestore: PendingRestoreConfirmation? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false,
)

@HiltViewModel
class DataSafetyViewModel @Inject constructor(
    repository: DataSafetyRepository,
    documentGateway: BackupDocumentGateway,
    private val versionProvider: InstalledAppVersionProvider,
    private val reconcileReminders: ReconcileRemindersUseCase,
) : ViewModel() {

    private val getSummary = GetLocalDataSummaryUseCase(repository)
    private val exportBackup = ExportBackupToDocumentUseCase(repository, documentGateway)
    private val prepareRestore = PrepareBackupRestoreUseCase(repository, documentGateway)
    private val confirmRestore = ConfirmBackupRestoreUseCase(repository)

    private val _state = MutableStateFlow(
        DataSafetyUiState(
            appVersionName = versionProvider.versionName,
            appVersionCode = versionProvider.versionCode,
        ),
    )
    val state: StateFlow<DataSafetyUiState> = _state.asStateFlow()

    init {
        refreshSummary()
    }

    fun refreshSummary() {
        viewModelScope.launch {
            val counts = runCatching { getSummary() }.getOrDefault(BackupRecordCounts())
            _state.value = _state.value.copy(
                localCounts = counts,
                isLoadingCounts = false,
            )
        }
    }

    fun exportToUri(documentUri: String) {
        if (_state.value.isBusy) return
        _state.value = _state.value.copy(isBusy = true, statusMessage = null, isError = false)
        viewModelScope.launch {
            val outcome = exportBackup(
                documentUri = documentUri,
                appVersionName = versionProvider.versionName,
            )
            when (outcome) {
                is ExportBackupOutcome.Success -> {
                    _state.value = _state.value.copy(
                        isBusy = false,
                        localCounts = outcome.counts,
                        statusMessage = "Backup exported (${outcome.counts.totalRecords} records).",
                        isError = false,
                    )
                }
                is ExportBackupOutcome.Failure -> {
                    _state.value = _state.value.copy(
                        isBusy = false,
                        statusMessage = outcome.message,
                        isError = true,
                    )
                }
            }
        }
    }

    fun prepareRestoreFromUri(documentUri: String) {
        if (_state.value.isBusy) return
        _state.value = _state.value.copy(isBusy = true, statusMessage = null, isError = false)
        viewModelScope.launch {
            when (val outcome = prepareRestore(documentUri)) {
                is PrepareRestoreOutcome.ReadyForConfirmation -> {
                    _state.value = _state.value.copy(
                        isBusy = false,
                        pendingRestore = PendingRestoreConfirmation(
                            payload = outcome.payload,
                            incomingCounts = outcome.incomingCounts,
                            existingCounts = outcome.existingCounts,
                        ),
                    )
                }
                is PrepareRestoreOutcome.InvalidOrUnreadable -> {
                    _state.value = _state.value.copy(
                        isBusy = false,
                        pendingRestore = null,
                        statusMessage = outcome.message,
                        isError = true,
                    )
                }
            }
        }
    }

    fun cancelPendingRestore() {
        _state.value = _state.value.copy(pendingRestore = null)
    }

    fun confirmPendingRestore() {
        val pending = _state.value.pendingRestore ?: return
        if (_state.value.isBusy) return
        _state.value = _state.value.copy(
            isBusy = true,
            pendingRestore = null,
            statusMessage = null,
            isError = false,
        )
        viewModelScope.launch {
            when (val outcome = confirmRestore(pending.payload)) {
                is ExecuteRestoreOutcome.Success -> {
                    // Reminder alarms are rebuilt from the restored rows so a restore can never
                    // leave stale alarms pointing at pre-restore task/habit ids.
                    runCatching { reconcileReminders() }
                    val refreshed = runCatching { getSummary() }.getOrDefault(outcome.restoredCounts)
                    _state.value = _state.value.copy(
                        isBusy = false,
                        localCounts = refreshed,
                        statusMessage = "Backup restored (${outcome.restoredCounts.totalRecords} records).",
                        isError = false,
                    )
                }
                is ExecuteRestoreOutcome.Failure -> {
                    val refreshed = runCatching { getSummary() }.getOrDefault(_state.value.localCounts)
                    _state.value = _state.value.copy(
                        isBusy = false,
                        localCounts = refreshed,
                        statusMessage = outcome.message,
                        isError = true,
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(statusMessage = null, isError = false)
    }
}

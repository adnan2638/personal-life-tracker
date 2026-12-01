package com.adnan.personallifetracker.feature.settings.domain

sealed interface ExportBackupOutcome {
    data class Success(val counts: BackupRecordCounts) : ExportBackupOutcome
    data class Failure(val message: String) : ExportBackupOutcome
}

sealed interface PrepareRestoreOutcome {
    data class ReadyForConfirmation(
        val payload: BackupPayload,
        val incomingCounts: BackupRecordCounts,
        val existingCounts: BackupRecordCounts,
    ) : PrepareRestoreOutcome

    data class InvalidOrUnreadable(val message: String) : PrepareRestoreOutcome
}

sealed interface ExecuteRestoreOutcome {
    data class Success(val restoredCounts: BackupRecordCounts) : ExecuteRestoreOutcome
    data class Failure(val message: String) : ExecuteRestoreOutcome
}

/** Reads current local record counts for the Data Safety summary card. */
class GetLocalDataSummaryUseCase(
    private val repository: DataSafetyRepository,
) {
    suspend operator fun invoke(): BackupRecordCounts = repository.getLocalRecordCounts()
}

/**
 * Exports a consistent Room snapshot to a user-chosen local document URI.
 * Never uploads data over the network and never logs user content.
 */
class ExportBackupToDocumentUseCase(
    private val repository: DataSafetyRepository,
    private val documentGateway: BackupDocumentGateway,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        documentUri: String,
        appVersionName: String,
    ): ExportBackupOutcome {
        return try {
            val payload = repository.exportSnapshot(
                appVersionName = appVersionName,
                exportedAtEpochMillis = now(),
            )
            val json = BackupJsonCodec.encode(payload)
            documentGateway.writeUtf8Text(documentUri, json)
            ExportBackupOutcome.Success(payload.summary)
        } catch (_: SecurityException) {
            ExportBackupOutcome.Failure("Permission denied while writing to the selected location.")
        } catch (_: Exception) {
            ExportBackupOutcome.Failure("Could not write backup file. Check available storage and try again.")
        }
    }
}

/**
 * Step 1 of restore: reads, parses, and validates a user-selected backup file WITHOUT
 * modifying any existing database rows. Returns [PrepareRestoreOutcome.ReadyForConfirmation]
 * so the UI can require explicit user confirmation before overwriting local data.
 */
class PrepareBackupRestoreUseCase(
    private val repository: DataSafetyRepository,
    private val documentGateway: BackupDocumentGateway,
) {
    suspend operator fun invoke(documentUri: String): PrepareRestoreOutcome {
        val rawJson = try {
            documentGateway.readUtf8TextBounded(documentUri)
        } catch (_: IllegalArgumentException) {
            return PrepareRestoreOutcome.InvalidOrUnreadable(
                "Selected file exceeds the maximum supported backup size (16 MB).",
            )
        } catch (_: SecurityException) {
            return PrepareRestoreOutcome.InvalidOrUnreadable(
                "Permission denied while reading the selected file.",
            )
        } catch (_: Exception) {
            return PrepareRestoreOutcome.InvalidOrUnreadable(
                "Could not read the selected backup file.",
            )
        }

        return when (val decoded = BackupJsonCodec.decodeAndValidate(rawJson)) {
            is BackupCodecResult.Failure -> PrepareRestoreOutcome.InvalidOrUnreadable(decoded.reason)
            is BackupCodecResult.Success -> {
                val existingCounts = runCatching { repository.getLocalRecordCounts() }
                    .getOrDefault(BackupRecordCounts())
                PrepareRestoreOutcome.ReadyForConfirmation(
                    payload = decoded.payload,
                    incomingCounts = decoded.payload.summary,
                    existingCounts = existingCounts,
                )
            }
        }
    }
}

/**
 * Step 2 of restore: executes only after explicit user confirmation.
 * Re-validates the payload defensively and runs the atomic transactional replacement.
 */
class ConfirmBackupRestoreUseCase(
    private val repository: DataSafetyRepository,
) {
    suspend operator fun invoke(payload: BackupPayload): ExecuteRestoreOutcome {
        val validated = when (val res = BackupValidator.validate(payload)) {
            is BackupValidationResult.Invalid -> return ExecuteRestoreOutcome.Failure(res.reason)
            is BackupValidationResult.Valid -> res.payload
        }
        return try {
            repository.restoreSnapshotAtomically(validated)
            ExecuteRestoreOutcome.Success(validated.summary)
        } catch (_: Exception) {
            ExecuteRestoreOutcome.Failure(
                "Restore failed and was rolled back. Your existing local data was preserved.",
            )
        }
    }
}

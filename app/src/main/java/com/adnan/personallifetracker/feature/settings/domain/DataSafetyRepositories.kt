package com.adnan.personallifetracker.feature.settings.domain

/**
 * Persistence and file-access boundaries for local Data Safety operations.
 *
 * UI and ViewModels never access Room DAOs or `ContentResolver` streams directly;
 * all storage operations pass through these contracts.
 */
interface DataSafetyRepository {
    /** Counts all stored rows across all persistent Room tables (including soft-archived rows). */
    suspend fun getLocalRecordCounts(): BackupRecordCounts

    /** Exports a consistent point-in-time snapshot of all persistent Room tables. */
    suspend fun exportSnapshot(appVersionName: String, exportedAtEpochMillis: Long): BackupPayload

    /**
     * Atomically replaces all persistent Room tables with [validatedPayload] inside a single
     * database transaction. If any constraint or write fails, SQLite rolls back the entire
     * transaction and preserves existing user data untouched.
     */
    suspend fun restoreSnapshotAtomically(validatedPayload: BackupPayload)
}

/** Reads and writes user-selected document URIs (represented as opaque string tokens in domain). */
interface BackupDocumentGateway {
    suspend fun writeUtf8Text(documentUri: String, content: String)
    suspend fun readUtf8TextBounded(documentUri: String, maxBytes: Int = BackupJsonCodec.MAX_BACKUP_BYTES): String
}

package com.adnan.personallifetracker.feature.settings.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryDataSafetyRepository(
    initialPayload: BackupPayload = BackupPayload(
        appVersionName = "0.2.0",
        exportedAtEpochMillis = 1_000L,
        categories = emptyList(),
        tasks = emptyList(),
        habits = emptyList(),
        habitCompletions = emptyList(),
        goals = emptyList(),
    ),
) : DataSafetyRepository {

    var current: BackupPayload = initialPayload
    var failNextRestore: Boolean = false

    override suspend fun getLocalRecordCounts(): BackupRecordCounts = current.summary

    override suspend fun exportSnapshot(
        appVersionName: String,
        exportedAtEpochMillis: Long,
    ): BackupPayload = current.copy(
        appVersionName = appVersionName,
        exportedAtEpochMillis = exportedAtEpochMillis,
    )

    override suspend fun restoreSnapshotAtomically(validatedPayload: BackupPayload) {
        if (failNextRestore) {
            failNextRestore = false
            throw IllegalStateException("Simulated SQLite constraint failure")
        }
        // Atomic swap: only replaces `current` if no exception was thrown
        current = validatedPayload
    }
}

private class InMemoryBackupDocumentGateway : BackupDocumentGateway {
    val files = mutableMapOf<String, String>()
    var failReads = false
    var failWrites = false

    override suspend fun writeUtf8Text(documentUri: String, content: String) {
        if (failWrites) throw IllegalStateException("Disk full")
        files[documentUri] = content
    }

    override suspend fun readUtf8TextBounded(documentUri: String, maxBytes: Int): String {
        if (failReads) throw IllegalStateException("Cannot open URI")
        val content = files[documentUri] ?: throw IllegalStateException("Missing file")
        if (content.toByteArray(Charsets.UTF_8).size > maxBytes) {
            throw IllegalArgumentException("Exceeds max size")
        }
        return content
    }
}

class DataSafetyBackupTest {

    private fun sampleValidPayload(): BackupPayload = BackupPayload(
        appVersionName = "0.2.0",
        exportedAtEpochMillis = 1_764_547_200_000L,
        categories = listOf(
            BackupCategoryRecord(
                id = "cat-1",
                name = "Academic",
                activeName = "academic",
                createdAt = 100L,
                updatedAt = 100L,
                archivedAt = null,
            ),
            BackupCategoryRecord(
                id = "cat-archived",
                name = "Academic",
                activeName = null,
                createdAt = 50L,
                updatedAt = 80L,
                archivedAt = 80L,
            ),
        ),
        tasks = listOf(
            BackupTaskRecord(
                id = "task-1",
                title = "Revise linear algebra\nChapter \"3\"",
                notes = "Focus on eigenvalues\tand proofs",
                categoryId = "cat-1",
                date = "2026-12-01",
                startAt = 1_000L,
                deadlineAt = 2_000L,
                priority = "HIGH",
                estimatedDurationMinutes = 60,
                status = "COMPLETED",
                completionTiming = "ON_TIME",
                completedAt = 1_800L,
                createdAt = 900L,
                updatedAt = 1_800L,
                deletedAt = null,
            ),
        ),
        habits = listOf(
            BackupHabitRecord(
                id = "habit-1",
                name = "Daily Reading",
                notes = null,
                frequency = "DAILY",
                targetPerWeek = 7,
                expectedTime = "21:00",
                reminderEnabled = false,
                createdAt = 500L,
                updatedAt = 500L,
                archivedAt = null,
            ),
        ),
        habitCompletions = listOf(
            BackupHabitCompletionRecord(
                habitId = "habit-1",
                date = "2026-12-01",
                completedAt = 2_500L,
            ),
        ),
        reminders = listOf(
            BackupReminderRecord(
                id = "task:task-1",
                targetType = "TASK",
                targetId = "task-1",
                enabled = true,
                scheduledDate = "2026-12-02",
                scheduledTime = "09:30",
                repeatRule = "ONCE",
                createdAt = 1_000L,
                updatedAt = 1_000L,
                lastFiredAt = null,
            ),
            BackupReminderRecord(
                id = "habit:habit-1",
                targetType = "HABIT",
                targetId = "habit-1",
                enabled = true,
                scheduledDate = "2026-12-01",
                scheduledTime = "21:00",
                repeatRule = "DAILY",
                createdAt = 500L,
                updatedAt = 600L,
                lastFiredAt = 900L,
            ),
        ),
        goals = listOf(
            BackupGoalRecord(
                id = "goal-1",
                title = "Finish semester project",
                notes = "Keep steady weekly progress",
                progress = 65,
                status = "ACTIVE",
                targetDate = "2027-01-15",
                createdAt = 600L,
                updatedAt = 700L,
                completedAt = null,
                archivedAt = null,
            ),
        ),
    )

    @Test
    fun json_codec_round_trips_all_tables_including_escaped_strings_and_archived_rows() {
        val original = sampleValidPayload()
        val encoded = BackupJsonCodec.encode(original)
        val decoded = BackupJsonCodec.decodeAndValidate(encoded)

        assertTrue(decoded is BackupCodecResult.Success)
        val restored = (decoded as BackupCodecResult.Success).payload
        assertEquals(original, restored)
    }

    @Test
    fun validator_rejects_wrong_format_id_and_unsupported_versions() {
        val base = sampleValidPayload()

        val wrongFormat = BackupValidator.validate(base.copy(formatId = "com.other.app"))
        assertTrue(wrongFormat is BackupValidationResult.Invalid)

        val newerFormatVersion = BackupValidator.validate(base.copy(backupFormatVersion = 99))
        assertTrue(newerFormatVersion is BackupValidationResult.Invalid)

        val futureRoomSchema = BackupValidator.validate(base.copy(roomSchemaVersion = 6))
        assertTrue(futureRoomSchema is BackupValidationResult.Invalid)
    }

    @Test
    fun validator_enforces_foreign_key_and_uniqueness_constraints() {
        val base = sampleValidPayload()

        // Orphaned task.categoryId -> rejected before touching Room
        val orphanTask = base.tasks.first().copy(categoryId = "non-existent-category")
        val fkViolation = BackupValidator.validate(base.copy(tasks = listOf(orphanTask)))
        assertTrue(fkViolation is BackupValidationResult.Invalid)

        // Orphaned habit_completion.habitId -> rejected
        val orphanCompletion = BackupHabitCompletionRecord(
            habitId = "missing-habit",
            date = "2026-12-01",
            completedAt = 1L,
        )
        val habitFkViolation = BackupValidator.validate(
            base.copy(habitCompletions = listOf(orphanCompletion)),
        )
        assertTrue(habitFkViolation is BackupValidationResult.Invalid)

        // Duplicate active category names (case-insensitive) -> rejected
        val dupCategory = BackupCategoryRecord(
            id = "cat-2",
            name = " ACADEMIC ",
            activeName = "academic",
            createdAt = 120L,
            updatedAt = 120L,
            archivedAt = null,
        )
        val uniqueViolation = BackupValidator.validate(
            base.copy(categories = base.categories + dupCategory),
        )
        assertTrue(uniqueViolation is BackupValidationResult.Invalid)
    }

    @Test
    fun validator_rejects_inconsistent_goal_and_task_domain_invariants() {
        val base = sampleValidPayload()

        // Completed goal with progress < 100 -> rejected
        val brokenGoal = base.goals.first().copy(
            status = "COMPLETED",
            progress = 80,
            completedAt = 900L,
        )
        assertTrue(
            BackupValidator.validate(base.copy(goals = listOf(brokenGoal)))
                is BackupValidationResult.Invalid,
        )

        // Planned task with non-null completionTiming -> rejected
        val brokenTask = base.tasks.first().copy(
            status = "PLANNED",
            completionTiming = "ON_TIME",
        )
        assertTrue(
            BackupValidator.validate(base.copy(tasks = listOf(brokenTask)))
                is BackupValidationResult.Invalid,
        )
    }

    @Test
    fun codec_rejects_malformed_json_without_crashing() {
        assertTrue(BackupJsonCodec.decodeAndValidate("") is BackupCodecResult.Failure)
        assertTrue(BackupJsonCodec.decodeAndValidate("{not valid json") is BackupCodecResult.Failure)
        assertTrue(BackupJsonCodec.decodeAndValidate("[]") is BackupCodecResult.Failure)
        assertTrue(BackupJsonCodec.decodeAndValidate("{\"formatId\":123}") is BackupCodecResult.Failure)
    }

    @Test
    fun prepare_restore_does_not_overwrite_existing_data_until_explicit_confirmation() = runTest {
        val existingData = sampleValidPayload()
        val incomingData = sampleValidPayload().copy(
            goals = emptyList(),
            tasks = emptyList(),
            reminders = existingData.reminders.filterNot { it.targetType == "TASK" },
        )

        val repo = InMemoryDataSafetyRepository(initialPayload = existingData)
        val gateway = InMemoryBackupDocumentGateway()
        val exportUseCase = ExportBackupToDocumentUseCase(
            repository = InMemoryDataSafetyRepository(initialPayload = incomingData),
            documentGateway = gateway,
            now = { 5_000L },
        )
        exportUseCase("content://backups/incoming.json", "0.2.0")

        val prepareUseCase = PrepareBackupRestoreUseCase(repo, gateway)
        val confirmUseCase = ConfirmBackupRestoreUseCase(repo)

        // Prepare validates the file and returns ReadyForConfirmation WITHOUT mutating repo
        val prepared = prepareUseCase("content://backups/incoming.json")
        assertTrue(prepared is PrepareRestoreOutcome.ReadyForConfirmation)
        assertEquals(existingData.tasks.size, repo.current.tasks.size)
        assertEquals(existingData.goals.size, repo.current.goals.size)

        // Explicit confirmation applies the restore
        val confirmed = confirmUseCase((prepared as PrepareRestoreOutcome.ReadyForConfirmation).payload)
        assertTrue(confirmed is ExecuteRestoreOutcome.Success)
        assertEquals(0, repo.current.tasks.size)
        assertEquals(0, repo.current.goals.size)
    }

    @Test
    fun failed_restore_rolls_back_and_preserves_existing_records() = runTest {
        val existingData = sampleValidPayload()
        val incomingData = sampleValidPayload().copy(
            tasks = emptyList(),
            reminders = existingData.reminders.filterNot { it.targetType == "TASK" },
        )

        val repo = InMemoryDataSafetyRepository(initialPayload = existingData).apply {
            failNextRestore = true
        }
        val confirmUseCase = ConfirmBackupRestoreUseCase(repo)

        val result = confirmUseCase(incomingData)
        assertTrue(result is ExecuteRestoreOutcome.Failure)
        // Existing user data remains untouched
        assertEquals(existingData, repo.current)
    }

    // ── Batch 8: reminder persistence in backups ───────────────────────────

    @Test
    fun reminders_round_trip_through_json() {
        val payload = sampleValidPayload()
        val json = BackupJsonCodec.encode(payload)
        val decoded = BackupJsonCodec.decodeAndValidate(json)

        assertTrue(decoded is BackupCodecResult.Success)
        val restored = (decoded as BackupCodecResult.Success).payload
        assertEquals(payload.reminders, restored.reminders)
        assertEquals(2, restored.summary.remindersCount)
    }

    @Test
    fun backups_without_a_reminders_section_stay_readable() {
        val json = BackupJsonCodec.encode(sampleValidPayload())
        // Simulate a Batch 7B-era file written before the reminder table existed.
        val legacyJson = json
            .replace(",\n  \"reminders\": [", ",\n  \"legacyReminders\": [")
        val decoded = BackupJsonCodec.decodeAndValidate(legacyJson)

        assertTrue(decoded is BackupCodecResult.Success)
        assertEquals(0, (decoded as BackupCodecResult.Success).payload.reminders.size)
    }

    @Test
    fun reminder_for_missing_target_is_rejected() {
        val payload = sampleValidPayload().copy(
            reminders = listOf(
                BackupReminderRecord(
                    id = "task:missing",
                    targetType = "TASK",
                    targetId = "missing",
                    enabled = true,
                    scheduledDate = "2026-12-02",
                    scheduledTime = "09:30",
                    repeatRule = "ONCE",
                    createdAt = 1L,
                    updatedAt = 1L,
                    lastFiredAt = null,
                ),
            ),
        )
        assertTrue(BackupValidator.validate(payload) is BackupValidationResult.Invalid)
    }

    @Test
    fun duplicate_or_malformed_reminders_are_rejected() {
        val base = sampleValidPayload()
        val duplicate = base.reminders.first()
        assertTrue(
            BackupValidator.validate(base.copy(reminders = base.reminders + duplicate)) is
                BackupValidationResult.Invalid,
        )
        assertTrue(
            BackupValidator.validate(
                base.copy(reminders = listOf(duplicate.copy(scheduledTime = "25:99"))),
            ) is BackupValidationResult.Invalid,
        )
        assertTrue(
            BackupValidator.validate(
                base.copy(reminders = listOf(duplicate.copy(repeatRule = "WEEKLY"))),
            ) is BackupValidationResult.Invalid,
        )
        // Reminder id must be derived from target type + id (`task:<id>` / `habit:<id>`).
        assertTrue(
            BackupValidator.validate(
                base.copy(reminders = listOf(duplicate.copy(id = "habit:task-1"))),
            ) is BackupValidationResult.Invalid,
        )
    }
}

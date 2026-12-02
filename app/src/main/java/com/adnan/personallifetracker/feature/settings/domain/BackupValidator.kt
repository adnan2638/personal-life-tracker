package com.adnan.personallifetracker.feature.settings.domain

import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.tasks.domain.model.CompletionTiming
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskPriority
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.LocalDate
import java.time.LocalTime

sealed interface BackupValidationResult {
    data class Valid(val payload: BackupPayload) : BackupValidationResult
    data class Invalid(val reason: String) : BackupValidationResult
}

/**
 * Exhaustive pre-restore validation for [BackupPayload].
 *
 * Verifies format identifier, backup format version, Room schema version compatibility,
 * primary-key uniqueness, unique active category names, `task.categoryId -> task_category.id`
 * foreign-key integrity, `habit_completion.habitId -> habit.id` integrity, enum values,
 * ISO dates/times, and domain invariants before a single database row is touched.
 */
object BackupValidator {

    val SUPPORTED_FORMAT_VERSIONS: Set<Int> = setOf(BackupPayload.CURRENT_FORMAT_VERSION)
    const val MIN_SUPPORTED_SCHEMA_VERSION: Int = 1
    const val MAX_SUPPORTED_SCHEMA_VERSION: Int = BackupPayload.CURRENT_ROOM_SCHEMA_VERSION

    fun validate(payload: BackupPayload): BackupValidationResult {
        if (payload.formatId != BackupPayload.FORMAT_ID) {
            return BackupValidationResult.Invalid(
                "Unrecognized backup file format.",
            )
        }
        if (payload.backupFormatVersion !in SUPPORTED_FORMAT_VERSIONS) {
            return BackupValidationResult.Invalid(
                "Unsupported backup format version (${payload.backupFormatVersion}). " +
                    "Supported version: ${BackupPayload.CURRENT_FORMAT_VERSION}.",
            )
        }
        if (payload.roomSchemaVersion !in MIN_SUPPORTED_SCHEMA_VERSION..MAX_SUPPORTED_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid(
                "Backup requires database schema v${payload.roomSchemaVersion}, " +
                    "which is newer than or incompatible with this app (schema v$MAX_SUPPORTED_SCHEMA_VERSION).",
            )
        }
        if (payload.exportedAtEpochMillis < 0L) {
            return BackupValidationResult.Invalid("Backup export timestamp is invalid.")
        }

        // ── 1. Task Categories ──────────────────────────────────────────────
        val categoryIds = HashSet<String>(payload.categories.size)
        val activeCategoryNames = HashSet<String>(payload.categories.size)
        for (cat in payload.categories) {
            if (cat.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a category with an empty ID.")
            }
            if (!categoryIds.add(cat.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate category IDs.")
            }
            if (cat.name.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a category with a blank name.")
            }
            if (cat.archivedAt != null && cat.activeName != null) {
                return BackupValidationResult.Invalid(
                    "Backup contains an archived category with a non-null active uniqueness key.",
                )
            }
            if (cat.archivedAt == null) {
                val expectedActive = cat.name.trim().lowercase()
                val actualActive = cat.activeName ?: expectedActive
                if (actualActive != expectedActive) {
                    return BackupValidationResult.Invalid(
                        "Backup contains an active category with an inconsistent uniqueness key.",
                    )
                }
                if (!activeCategoryNames.add(actualActive)) {
                    return BackupValidationResult.Invalid(
                        "Backup contains duplicate active category names.",
                    )
                }
            }
        }

        // ── 2. Tasks (including FK to task_category) ────────────────────────
        val taskIds = HashSet<String>(payload.tasks.size)
        for (task in payload.tasks) {
            if (task.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a task with an empty ID.")
            }
            if (!taskIds.add(task.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate task IDs.")
            }
            if (task.title.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a task with a blank title.")
            }
            if (task.categoryId != null && task.categoryId !in categoryIds) {
                return BackupValidationResult.Invalid(
                    "Backup contains a task referencing a missing category (foreign-key violation).",
                )
            }
            if (!isValidIsoDate(task.date)) {
                return BackupValidationResult.Invalid("Backup contains a task with an invalid date.")
            }
            if (task.startAt != null && task.deadlineAt != null && task.startAt > task.deadlineAt) {
                return BackupValidationResult.Invalid(
                    "Backup contains a task whose start time is after its deadline.",
                )
            }
            if (task.estimatedDurationMinutes != null && task.estimatedDurationMinutes <= 0) {
                return BackupValidationResult.Invalid(
                    "Backup contains a task with a non-positive estimated duration.",
                )
            }
            val priority = runCatching { TaskPriority.valueOf(task.priority) }.getOrNull()
                ?: return BackupValidationResult.Invalid("Backup contains an invalid task priority.")
            val status = runCatching { TaskStatus.valueOf(task.status) }.getOrNull()
                ?: return BackupValidationResult.Invalid("Backup contains an invalid task status.")
            val timing = if (task.completionTiming == null) {
                null
            } else {
                runCatching { CompletionTiming.valueOf(task.completionTiming) }.getOrNull()
                    ?: return BackupValidationResult.Invalid(
                        "Backup contains an invalid task completion timing.",
                    )
            }
            // Enforce completion timing consistency
            if (status != TaskStatus.COMPLETED && timing != null) {
                return BackupValidationResult.Invalid(
                    "Backup contains a non-completed task with a completion timing value.",
                )
            }
            @Suppress("UNUSED_VARIABLE")
            val unusedPriorityCheck = priority
        }

        // ── 3. Habits ───────────────────────────────────────────────────────
        val habitIds = HashSet<String>(payload.habits.size)
        for (habit in payload.habits) {
            if (habit.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a habit with an empty ID.")
            }
            if (!habitIds.add(habit.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate habit IDs.")
            }
            if (habit.name.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a habit with a blank name.")
            }
            runCatching { HabitFrequency.valueOf(habit.frequency) }.getOrNull()
                ?: return BackupValidationResult.Invalid("Backup contains an invalid habit frequency.")
            if (habit.targetPerWeek !in 1..7) {
                return BackupValidationResult.Invalid(
                    "Backup contains a habit with targetPerWeek outside 1..7.",
                )
            }
            if (habit.expectedTime != null && !isValidLocalTime(habit.expectedTime)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a habit with an invalid expected time.",
                )
            }
        }

        // ── 4. Habit Completions ────────────────────────────────────────────
        val completionKeys = HashSet<Pair<String, String>>(payload.habitCompletions.size)
        for (comp in payload.habitCompletions) {
            if (comp.habitId.isBlank() || comp.habitId !in habitIds) {
                return BackupValidationResult.Invalid(
                    "Backup contains a habit completion referencing a missing habit.",
                )
            }
            if (!isValidIsoDate(comp.date)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a habit completion with an invalid date.",
                )
            }
            if (!completionKeys.add(comp.habitId to comp.date)) {
                return BackupValidationResult.Invalid(
                    "Backup contains duplicate habit completion entries for the same date.",
                )
            }
        }

        // ── 5. Goals ────────────────────────────────────────────────────────
        val goalIds = HashSet<String>(payload.goals.size)
        for (goal in payload.goals) {
            if (goal.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a goal with an empty ID.")
            }
            if (!goalIds.add(goal.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate goal IDs.")
            }
            if (goal.title.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a goal with a blank title.")
            }
            if (goal.progress !in 0..100) {
                return BackupValidationResult.Invalid(
                    "Backup contains a goal with progress outside 0..100.",
                )
            }
            val status = runCatching { GoalStatus.valueOf(goal.status) }.getOrNull()
                ?: return BackupValidationResult.Invalid("Backup contains an invalid goal status.")
            if (status == GoalStatus.COMPLETED && (goal.progress != 100 || goal.completedAt == null)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a completed goal with inconsistent progress or missing completion timestamp.",
                )
            }
            if (status == GoalStatus.ARCHIVED && goal.archivedAt == null) {
                return BackupValidationResult.Invalid(
                    "Backup contains an archived goal without an archive timestamp.",
                )
            }
            if (goal.targetDate != null && !isValidIsoDate(goal.targetDate)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a goal with an invalid target date.",
                )
            }
        }

        // ── 6. Reminders (Batch 8, optional section) ────────────────────────
        val reminderTargetKeys = HashSet<Pair<String, String>>(payload.reminders.size)
        val reminderIds = HashSet<String>(payload.reminders.size)
        for (reminder in payload.reminders) {
            if (reminder.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a reminder with an empty ID.")
            }
            if (!reminderIds.add(reminder.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate reminder IDs.")
            }
            val targetType = runCatching { ReminderTargetType.valueOf(reminder.targetType) }.getOrNull()
                ?: return BackupValidationResult.Invalid(
                    "Backup contains a reminder with an unknown target type.",
                )
            val targetExists = when (targetType) {
                ReminderTargetType.TASK -> reminder.targetId in taskIds
                ReminderTargetType.HABIT -> reminder.targetId in habitIds
            }
            if (!targetExists) {
                return BackupValidationResult.Invalid(
                    "Backup contains a reminder referencing a missing item (foreign-key violation).",
                )
            }
            if (!reminderTargetKeys.add(reminder.targetType to reminder.targetId)) {
                return BackupValidationResult.Invalid(
                    "Backup contains two reminders for the same item.",
                )
            }
            if (reminder.id != Reminder.idFor(targetType, reminder.targetId)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a reminder with an inconsistent identifier.",
                )
            }
            if (!isValidIsoDate(reminder.scheduledDate)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a reminder with an invalid date.",
                )
            }
            if (!isValidLocalTime(reminder.scheduledTime)) {
                return BackupValidationResult.Invalid(
                    "Backup contains a reminder with an invalid time.",
                )
            }
            runCatching { ReminderRepeat.valueOf(reminder.repeatRule) }.getOrNull()
                ?: return BackupValidationResult.Invalid(
                    "Backup contains a reminder with an unknown repeat rule.",
                )
        }

        // Normalize activeName on active categories in case activeName was omitted/null
        val normalizedCategories = payload.categories.map { cat ->
            if (cat.archivedAt == null) {
                cat.copy(activeName = cat.name.trim().lowercase())
            } else {
                cat.copy(activeName = null)
            }
        }
        return BackupValidationResult.Valid(payload.copy(categories = normalizedCategories))
    }

    private fun isValidIsoDate(value: String): Boolean =
        runCatching { LocalDate.parse(value) }.isSuccess

    private fun isValidLocalTime(value: String): Boolean =
        runCatching { LocalTime.parse(value) }.isSuccess
}

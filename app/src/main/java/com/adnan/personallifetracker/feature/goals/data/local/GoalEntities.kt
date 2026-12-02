package com.adnan.personallifetracker.feature.goals.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Persisted goal record.
 *
 * [status] is stored as `TEXT` (the enum name) to match the existing convention used by
 * `HabitEntity.frequency`, keeping this table free of new type converters.
 */
@Entity(tableName = "goal", indices = [Index("status"), Index("archivedAt")])
data class GoalEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String?,
    val progress: Int,
    val status: String,
    /** Optional ISO-8601 local date (`YYYY-MM-DD`). */
    val targetDate: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val archivedAt: Long?,
)

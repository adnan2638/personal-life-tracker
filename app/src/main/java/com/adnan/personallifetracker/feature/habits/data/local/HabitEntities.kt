package com.adnan.personallifetracker.feature.habits.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "habit", indices = [Index("archivedAt")])
data class HabitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val notes: String?,
    val frequency: String,
    val targetPerWeek: Int,
    val expectedTime: String?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?
)

@Entity(
    tableName = "habit_completion",
    primaryKeys = ["habitId", "date"],
    indices = [Index("habitId")]
)
data class HabitCompletionEntity(
    val habitId: String,
    val date: String,
    val completedAt: Long
)

data class HabitWithCompletions(
    @Embedded val habit: HabitEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "habitId"
    )
    val completions: List<HabitCompletionEntity>
)


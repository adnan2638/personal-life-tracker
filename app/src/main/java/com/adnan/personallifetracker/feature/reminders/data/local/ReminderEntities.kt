package com.adnan.personallifetracker.feature.reminders.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Reminder row (Room schema v5).
 *
 * One row per reminder; `index_reminder_target` is unique on (`targetType`, `targetId`) so a
 * Task or Habit can never accumulate duplicate schedules. The table stores *only* reminder
 * configuration — it never stores task/habit business state, and it is never written by a
 * notification delivery (delivery updates `lastFiredAt` only).
 *
 * `targetArchived` / `targetCompleted` are denormalized eligibility snapshots retained for
 * backup compatibility. Live eligibility is always derived from the task/habit tables during
 * reconciliation, so these columns are never allowed to become a second source of truth.
 */
@Entity(
    tableName = "reminder",
    indices = [
        Index(value = ["targetType", "targetId"], unique = true, name = "index_reminder_target"),
        Index(value = ["enabled"], name = "index_reminder_enabled"),
    ],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val targetType: String,
    val targetId: String,
    val enabled: Boolean,
    /** ISO-8601 local date `YYYY-MM-DD`. */
    val scheduledDate: String,
    /** 24-hour local time `HH:mm`. */
    val scheduledTime: String,
    /** `ONCE` or `DAILY`. */
    val repeatRule: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastFiredAt: Long?,
    val targetArchived: Boolean,
    val targetCompleted: Boolean,
)

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminder ORDER BY scheduledDate ASC, scheduledTime ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminder WHERE targetType = :targetType AND targetId = :targetId LIMIT 1")
    suspend fun findByTarget(targetType: String, targetId: String): ReminderEntity?

    @Query("SELECT * FROM reminder WHERE id = :id")
    suspend fun findById(id: String): ReminderEntity?

    @Query("SELECT * FROM reminder WHERE enabled = 1")
    suspend fun getAllEnabled(): List<ReminderEntity>

    @Query("SELECT * FROM reminder")
    suspend fun getAllForBackup(): List<ReminderEntity>

    @Query("SELECT COUNT(*) FROM reminder")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reminders: List<ReminderEntity>)

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminder WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reminder WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun deleteByTarget(targetType: String, targetId: String)

    @Query("DELETE FROM reminder")
    suspend fun deleteAll()
}

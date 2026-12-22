package com.adnan.personallifetracker.feature.routines.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "routine_item",
    indices = [Index("dayOfWeek"), Index("archivedAt")],
)
data class RoutineItemEntity(
    @PrimaryKey val id: String,
    val dayOfWeek: Int,
    val category: String,
    val name: String,
    val sets: Int?,
    val reps: Int?,
    val weightKg: Double?,
    val sortOrder: Int,
    val createdAt: Long,
    val archivedAt: Long?,
)

@Entity(
    tableName = "routine_completion",
    primaryKeys = ["date", "itemId"],
    indices = [Index("date")],
)
data class RoutineCompletionEntity(
    val date: String,
    val itemId: String,
    val completedAt: Long,
)

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine_item WHERE archivedAt IS NULL ORDER BY dayOfWeek ASC, sortOrder ASC, createdAt ASC")
    fun observeActiveItems(): Flow<List<RoutineItemEntity>>

    @Query("SELECT * FROM routine_item WHERE id = :id LIMIT 1")
    suspend fun getItem(id: String): RoutineItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(entity: RoutineItemEntity)

    @Query("UPDATE routine_item SET archivedAt = :archivedAt WHERE id = :id")
    suspend fun archiveItem(id: String, archivedAt: Long)

    @Query("SELECT * FROM routine_completion ORDER BY date DESC")
    fun observeAllCompletions(): Flow<List<RoutineCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(entity: RoutineCompletionEntity)

    @Query("DELETE FROM routine_completion WHERE date = :date AND itemId = :itemId")
    suspend fun deleteCompletion(date: String, itemId: String)
}

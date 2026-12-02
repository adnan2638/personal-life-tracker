package com.adnan.personallifetracker.feature.goals.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    /** Non-archived goals only: archived records are preserved but never surfaced. */
    @Query("SELECT * FROM goal WHERE archivedAt IS NULL ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal ORDER BY createdAt ASC, id ASC")
    suspend fun getAllForBackup(): List<GoalEntity>

    @Query("SELECT COUNT(*) FROM goal")
    suspend fun countAll(): Int

    @Query("SELECT * FROM goal WHERE id = :id")
    suspend fun findById(id: String): GoalEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(goals: List<GoalEntity>)

    @Update
    suspend fun update(goal: GoalEntity)

    @Query(
        "UPDATE goal SET archivedAt = :archivedAt, updatedAt = :archivedAt, status = 'ARCHIVED' " +
            "WHERE id = :id AND archivedAt IS NULL"
    )
    suspend fun archive(id: String, archivedAt: Long)

    @Query("DELETE FROM goal")
    suspend fun deleteAll()
}

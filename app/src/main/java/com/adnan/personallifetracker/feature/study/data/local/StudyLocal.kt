package com.adnan.personallifetracker.feature.study.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "study_subject",
    indices = [Index("archivedAt")],
)
data class StudySubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val archivedAt: Long?,
)

@Entity(tableName = "study_timer_state")
data class StudyTimerStateEntity(
    @PrimaryKey val id: String,
    val subjectId: String?,
    val subjectName: String,
    val status: String,
    val startedAtMillis: Long?,
    val accumulatedMillis: Long,
    val lastResumedAtMillis: Long?,
    val deepFocusLinked: Boolean,
    val updatedAt: Long,
)

@Entity(
    tableName = "study_session",
    indices = [Index("date"), Index("subjectId")],
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val subjectId: String?,
    val subjectName: String,
    val durationMinutes: Int,
    val startedAt: Long,
    val completedAt: Long,
    val deepFocusLinked: Boolean,
)

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_subject WHERE archivedAt IS NULL ORDER BY name ASC")
    fun observeActiveSubjects(): Flow<List<StudySubjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(entity: StudySubjectEntity)

    @Query("UPDATE study_subject SET archivedAt = :archivedAt WHERE id = :id")
    suspend fun archiveSubject(id: String, archivedAt: Long)

    @Query("SELECT * FROM study_timer_state WHERE id = 'current' LIMIT 1")
    fun observeTimerState(): Flow<StudyTimerStateEntity?>

    @Query("SELECT * FROM study_timer_state WHERE id = 'current' LIMIT 1")
    suspend fun getTimerState(): StudyTimerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimerState(entity: StudyTimerStateEntity)

    @Query("SELECT * FROM study_session ORDER BY completedAt DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_session WHERE date >= :startDate AND date <= :endDate ORDER BY completedAt DESC")
    fun observeSessionsInRange(startDate: String, endDate: String): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(entity: StudySessionEntity)
}

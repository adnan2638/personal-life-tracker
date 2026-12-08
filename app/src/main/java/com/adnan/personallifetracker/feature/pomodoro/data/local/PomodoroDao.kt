package com.adnan.personallifetracker.feature.pomodoro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PomodoroDao {
    @Query("SELECT * FROM pomodoro_timer_state WHERE id = :id LIMIT 1")
    fun observeTimerState(id: String = "current"): Flow<PomodoroTimerStateEntity?>

    @Query("SELECT * FROM pomodoro_timer_state WHERE id = :id LIMIT 1")
    suspend fun getTimerState(id: String = "current"): PomodoroTimerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimerState(entity: PomodoroTimerStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(entity: PomodoroSessionEntity)

    @Query("SELECT * FROM pomodoro_session WHERE date = :date ORDER BY completedAt DESC")
    fun observeSessionsForDate(date: String): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_session WHERE date >= :startDate AND date <= :endDate ORDER BY completedAt DESC")
    fun observeSessionsInRange(startDate: String, endDate: String): Flow<List<PomodoroSessionEntity>>
}

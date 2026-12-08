package com.adnan.personallifetracker.feature.pomodoro.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "pomodoro_timer_state")
data class PomodoroTimerStateEntity(
    @PrimaryKey val id: String,
    val sessionType: String,
    val status: String,
    val endAtMillis: Long?,
    val remainingMillis: Long,
    val completedFocusInCycle: Int,
    val linkedTaskId: String?,
    val updatedAt: Long,
)

@Entity(
    tableName = "pomodoro_session",
    indices = [Index("date"), Index("linkedTaskId")],
)
data class PomodoroSessionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val sessionType: String,
    val durationMinutes: Int,
    val linkedTaskId: String?,
    val completedAt: Long,
)

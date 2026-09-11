package com.adnan.personallifetracker.feature.habits.domain

import kotlinx.coroutines.flow.Flow

interface HabitRepository {
    fun observe(): Flow<List<Habit>>
    suspend fun find(id: String): Habit?
    suspend fun save(habit: Habit)
    suspend fun create(habit: Habit)
    suspend fun update(habit: Habit)
    suspend fun archive(id: String, archivedAt: Long)
    suspend fun complete(id: String, date: String, completedAt: Long): Boolean
    suspend fun undo(id: String, date: String)
}


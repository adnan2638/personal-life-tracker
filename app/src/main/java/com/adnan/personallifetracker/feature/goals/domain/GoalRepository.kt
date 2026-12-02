package com.adnan.personallifetracker.feature.goals.domain

import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import kotlinx.coroutines.flow.Flow

/**
 * Persistence boundary for goals.
 *
 * [observe] never emits archived goals; archived records remain readable only in the data
 * layer so that history is preserved without leaking into the active/completed lists.
 */
interface GoalRepository {
    fun observe(): Flow<List<Goal>>
    suspend fun find(id: String): Goal?
    suspend fun save(goal: Goal)
    suspend fun archive(id: String, archivedAt: Long)
}

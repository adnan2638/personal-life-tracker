package com.adnan.personallifetracker.feature.goals.data

import com.adnan.personallifetracker.feature.goals.data.local.GoalDao
import com.adnan.personallifetracker.feature.goals.domain.GoalRepository
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomGoalRepository(private val dao: GoalDao) : GoalRepository {

    override fun observe(): Flow<List<Goal>> =
        dao.observeActive().map { entities -> entities.map { it.toDomain() } }

    override suspend fun find(id: String): Goal? = dao.findById(id)?.toDomain()

    override suspend fun save(goal: Goal) {
        require(goal.title.isNotBlank()) { "Goal title is required." }
        val existing = dao.findById(goal.id)
        if (existing == null) {
            dao.insert(goal.toEntity())
        } else {
            dao.update(goal.toEntity())
        }
    }

    override suspend fun archive(id: String, archivedAt: Long) = dao.archive(id, archivedAt)
}

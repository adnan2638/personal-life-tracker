package com.adnan.personallifetracker.feature.habits.data
import com.adnan.personallifetracker.feature.habits.data.local.HabitCompletionEntity
import com.adnan.personallifetracker.feature.habits.data.local.HabitDao
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomHabitRepository(private val dao: HabitDao) : HabitRepository {
    override fun observe(): Flow<List<Habit>> =
        dao.observeActiveWithCompletions().map { list -> list.map { it.toDomain() } }

    override suspend fun find(id: String): Habit? =
        dao.findByIdWithCompletions(id)?.toDomain()

    override suspend fun create(habit: Habit) {
        require(habit.name.isNotBlank()) { "Habit name is required." }
        dao.insert(habit.toEntity())
    }

    override suspend fun update(habit: Habit) {
        require(habit.name.isNotBlank()) { "Habit name is required." }
        dao.update(habit.toEntity())
    }

    override suspend fun save(habit: Habit) {
        require(habit.name.isNotBlank()) { "Habit name is required." }
        val existing = dao.findById(habit.id)
        if (existing == null) {
            dao.insert(habit.toEntity())
        } else {
            dao.update(habit.toEntity())
        }
    }

    override suspend fun archive(id: String, archivedAt: Long) =
        dao.archive(id, archivedAt)

    override suspend fun complete(id: String, date: String, completedAt: Long): Boolean {
        val existing = dao.findById(id)
        requireNotNull(existing) { "Habit is archived or missing." }
        require(existing.archivedAt == null) { "Cannot complete an archived habit." }
        return dao.complete(HabitCompletionEntity(id, date, completedAt)) != -1L
    }

    override suspend fun undo(id: String, date: String) {
        dao.undo(id, date)
    }
}


package com.adnan.personallifetracker.feature.routines.data

import com.adnan.personallifetracker.feature.routines.data.local.RoutineCompletionEntity
import com.adnan.personallifetracker.feature.routines.data.local.RoutineDao
import com.adnan.personallifetracker.feature.routines.data.local.RoutineItemEntity
import com.adnan.personallifetracker.feature.routines.domain.RoutineCategory
import com.adnan.personallifetracker.feature.routines.domain.RoutineCompletion
import com.adnan.personallifetracker.feature.routines.domain.RoutineItem
import com.adnan.personallifetracker.feature.routines.domain.RoutineRepository
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class RoutineRepositoryImpl @Inject constructor(
    private val dao: RoutineDao,
) : RoutineRepository {

    override fun observeActiveItems(): Flow<List<RoutineItem>> =
        dao.observeActiveItems().map { list -> list.map { it.toDomain() } }

    override fun observeAllCompletions(): Flow<List<RoutineCompletion>> =
        dao.observeAllCompletions().map { list ->
            list.map { RoutineCompletion(it.date, it.itemId, it.completedAt) }
        }

    override suspend fun saveItem(item: RoutineItem) {
        require(item.name.isNotBlank()) { "Routine item name cannot be blank." }
        dao.upsertItem(item.toEntity())
    }

    override suspend fun archiveItem(id: String) {
        dao.archiveItem(id, System.currentTimeMillis())
    }

    override suspend fun setCompleted(date: LocalDate, itemId: String, completed: Boolean) {
        val dateStr = date.toString()
        if (completed) {
            dao.insertCompletion(
                RoutineCompletionEntity(
                    date = dateStr,
                    itemId = itemId,
                    completedAt = System.currentTimeMillis(),
                ),
            )
        } else {
            dao.deleteCompletion(dateStr, itemId)
        }
    }
}

private fun RoutineItemEntity.toDomain(): RoutineItem =
    RoutineItem(
        id = id,
        dayOfWeek = DayOfWeek.of(dayOfWeek.coerceIn(1, 7)),
        category = runCatching { RoutineCategory.valueOf(category) }.getOrDefault(RoutineCategory.WORKOUT),
        name = name,
        sets = sets,
        reps = reps,
        weightKg = weightKg,
        sortOrder = sortOrder,
        createdAt = createdAt,
    )

private fun RoutineItem.toEntity(): RoutineItemEntity =
    RoutineItemEntity(
        id = id,
        dayOfWeek = dayOfWeek.value,
        category = category.name,
        name = name.trim(),
        sets = sets,
        reps = reps,
        weightKg = weightKg,
        sortOrder = sortOrder,
        createdAt = createdAt,
        archivedAt = null,
    )

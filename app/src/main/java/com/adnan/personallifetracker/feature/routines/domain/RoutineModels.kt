package com.adnan.personallifetracker.feature.routines.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class RoutineCategory(val label: String) {
    WORKOUT("Workout"),
    ROUTINE("Routine"),
}

data class RoutineItem(
    val id: String,
    val dayOfWeek: DayOfWeek,
    val category: RoutineCategory,
    val name: String,
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
)

data class RoutineCompletion(
    val date: String,
    val itemId: String,
    val completedAt: Long,
)

data class RoutineHistoryDay(
    val date: LocalDate,
    val completedNames: List<String>,
)

interface RoutineRepository {
    fun observeActiveItems(): Flow<List<RoutineItem>>
    fun observeAllCompletions(): Flow<List<RoutineCompletion>>
    suspend fun saveItem(item: RoutineItem)
    suspend fun archiveItem(id: String)
    suspend fun setCompleted(date: LocalDate, itemId: String, completed: Boolean)
}

object RoutineScheduleHelper {
    fun itemsForDay(items: List<RoutineItem>, dayOfWeek: DayOfWeek): List<RoutineItem> =
        items.filter { it.dayOfWeek == dayOfWeek }
            .sortedWith(compareBy<RoutineItem> { it.sortOrder }.thenBy { it.createdAt })

    fun formatMetrics(item: RoutineItem): String? {
        val parts = buildList {
            if (item.sets != null && item.reps != null) {
                add("${item.sets} × ${item.reps}")
            } else if (item.sets != null) {
                add("${item.sets} sets")
            } else if (item.reps != null) {
                add("${item.reps} reps")
            }
            item.weightKg?.let { w ->
                val clean = if (w % 1.0 == 0.0) w.toInt().toString() else w.toString()
                add("${clean} kg")
            }
        }
        return if (parts.isEmpty()) null else parts.joinToString(" · ")
    }
}

package com.adnan.personallifetracker.feature.today.domain

import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Wraps [TaskRepository.observeActiveTasks] and filters the emission to tasks
 * whose [Task.date] matches today's local date.
 *
 * The date string format used by the Task domain is ISO-8601 local date
 * ("YYYY-MM-DD"), matching [LocalDate.toString].
 *
 * @param repository The task repository (injected; never accessed from UI).
 * @param today      Injectable clock for the current date. Defaults to
 *                   [LocalDate.now]; override in tests for determinism.
 */
class ObserveTodayTasksUseCase(
    private val repository: TaskRepository,
    private val today: () -> LocalDate = LocalDate::now,
) {
    operator fun invoke(): Flow<List<Task>> =
        repository.observeActiveTasks().map { tasks ->
            val todayStr = today().toString()
            tasks.filter { it.date == todayStr }
        }
}

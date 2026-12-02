package com.adnan.personallifetracker.core.domain.schedule

import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Observes Room-backed active tasks and habits and derives a deterministic
 * [DailyScheduleSnapshot] for the target date.
 */
class ObserveDailyScheduleUseCase(
    private val taskRepository: TaskRepository,
    private val habitRepository: HabitRepository,
    private val today: () -> LocalDate = LocalDate::now,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    operator fun invoke(): Flow<DailyScheduleSnapshot> = combine(
        taskRepository.observeActiveTasks(),
        habitRepository.observe(),
    ) { tasks, habits ->
        ScheduleEvaluator.buildDailySchedule(
            tasks = tasks,
            habits = habits,
            date = today(),
            nowMillis = nowMillis(),
            zoneId = zoneId,
        )
    }
}

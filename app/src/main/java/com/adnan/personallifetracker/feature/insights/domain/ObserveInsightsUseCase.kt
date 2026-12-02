package com.adnan.personallifetracker.feature.insights.domain

import com.adnan.personallifetracker.feature.habits.domain.HabitRepository
import com.adnan.personallifetracker.feature.tasks.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Recomputes insights whenever stored tasks, stored habits, or the selected date change.
 */
class ObserveInsightsUseCase(
    private val taskRepository: TaskRepository,
    private val habitRepository: HabitRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    operator fun invoke(selectedDate: Flow<LocalDate>): Flow<InsightsReport> = combine(
        taskRepository.observeActiveTasks(),
        habitRepository.observe(),
        selectedDate,
    ) { tasks, habits, date ->
        InsightsAnalytics.build(
            tasks = tasks,
            habits = habits,
            date = date,
            nowMillis = nowMillis(),
            zoneId = zoneId,
        )
    }
}

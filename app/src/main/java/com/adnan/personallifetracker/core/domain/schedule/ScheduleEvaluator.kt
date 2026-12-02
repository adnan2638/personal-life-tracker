package com.adnan.personallifetracker.core.domain.schedule

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure, deterministic evaluator for deriving schedule states, overdue/due-soon flags,
 * and daily completion summaries from persisted [Task] and [Habit] records.
 */
object ScheduleEvaluator {

    const val DEFAULT_DUE_SOON_WINDOW_MILLIS: Long = 60 * 60 * 1000L

    fun isTaskOverdue(task: Task, nowMillis: Long): Boolean =
        task.deadlineAt != null &&
            task.deadlineAt < nowMillis &&
            task.status != TaskStatus.COMPLETED &&
            task.status != TaskStatus.MISSED

    fun isTaskDueSoon(
        task: Task,
        nowMillis: Long,
        windowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): Boolean =
        task.deadlineAt != null &&
            task.deadlineAt >= nowMillis &&
            (task.deadlineAt - nowMillis) <= windowMillis &&
            task.status != TaskStatus.COMPLETED &&
            task.status != TaskStatus.MISSED

    fun deriveTaskState(
        task: Task,
        nowMillis: Long,
        dueSoonWindowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): DerivedItemState = when {
        task.status == TaskStatus.COMPLETED -> DerivedItemState.COMPLETED
        task.status == TaskStatus.MISSED -> DerivedItemState.MISSED
        task.status == TaskStatus.PARTIAL -> DerivedItemState.PARTIAL
        isTaskOverdue(task, nowMillis) -> DerivedItemState.OVERDUE
        isTaskDueSoon(task, nowMillis, dueSoonWindowMillis) -> DerivedItemState.DUE_SOON
        task.status == TaskStatus.IN_PROGRESS -> DerivedItemState.IN_PROGRESS
        else -> DerivedItemState.UPCOMING
    }

    fun resolveHabitExpectedMillis(
        habit: Habit,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val raw = habit.expectedTime?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val localTime = LocalTime.parse(raw)
            LocalDateTime.of(date, localTime).atZone(zoneId).toInstant().toEpochMilli()
        }.getOrNull()
    }

    fun deriveHabitState(
        habit: Habit,
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        dueSoonWindowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): DerivedItemState {
        if (habit.isCompletedOn(date)) {
            return DerivedItemState.COMPLETED
        }
        val expectedMillis = resolveHabitExpectedMillis(habit, date, zoneId)
        if (expectedMillis != null &&
            expectedMillis >= nowMillis &&
            (expectedMillis - nowMillis) <= dueSoonWindowMillis
        ) {
            return DerivedItemState.DUE_SOON
        }
        return DerivedItemState.UPCOMING
    }

    fun evaluateTask(
        task: Task,
        nowMillis: Long,
        dueSoonWindowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): DerivedScheduleItem {
        val state = deriveTaskState(task, nowMillis, dueSoonWindowMillis)
        return DerivedScheduleItem(
            id = task.id,
            kind = ScheduleItemKind.TASK,
            title = task.title,
            date = task.date,
            scheduledAtMillis = task.startAt ?: task.deadlineAt,
            deadlineAtMillis = task.deadlineAt,
            derivedState = state,
            isCompleted = state == DerivedItemState.COMPLETED,
            isOverdue = state == DerivedItemState.OVERDUE,
            isDueSoon = state == DerivedItemState.DUE_SOON,
            completionTiming = task.completionTiming,
            streakCount = null,
        )
    }

    fun evaluateHabit(
        habit: Habit,
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        dueSoonWindowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): DerivedScheduleItem {
        val expectedMillis = resolveHabitExpectedMillis(habit, date, zoneId)
        val state = deriveHabitState(habit, date, nowMillis, zoneId, dueSoonWindowMillis)
        return DerivedScheduleItem(
            id = habit.id,
            kind = ScheduleItemKind.HABIT,
            title = habit.name,
            date = date.toString(),
            scheduledAtMillis = expectedMillis,
            deadlineAtMillis = null,
            derivedState = state,
            isCompleted = state == DerivedItemState.COMPLETED,
            isOverdue = false,
            isDueSoon = state == DerivedItemState.DUE_SOON,
            completionTiming = null,
            streakCount = habit.calculateStreak(date),
        )
    }

    fun buildDailySchedule(
        tasks: List<Task>,
        habits: List<Habit>,
        date: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        dueSoonWindowMillis: Long = DEFAULT_DUE_SOON_WINDOW_MILLIS,
    ): DailyScheduleSnapshot {
        val dateStr = date.toString()
        val activeTasksForDate = tasks.filter { it.deletedAt == null && it.date == dateStr }
        val activeHabits = habits.filter { it.archivedAt == null }

        val taskItems = activeTasksForDate.map { evaluateTask(it, nowMillis, dueSoonWindowMillis) }
        val habitItems = activeHabits.map { evaluateHabit(it, date, nowMillis, zoneId, dueSoonWindowMillis) }

        val sortedItems = (taskItems + habitItems).sortedWith(
            compareBy<DerivedScheduleItem, Long?>(nullsLast()) { it.scheduledAtMillis }
                .thenBy { it.kind }
                .thenBy { it.title },
        )

        val totalTasks = taskItems.size
        val completedTasks = taskItems.count { it.isCompleted }
        val partialTasks = taskItems.count { it.derivedState == DerivedItemState.PARTIAL }
        val overdueTasks = taskItems.count { it.isOverdue }
        val dueSoonTasks = taskItems.count { it.isDueSoon }

        val totalHabits = habitItems.size
        val completedHabits = habitItems.count { it.isCompleted }

        val totalItems = totalTasks + totalHabits
        val completedItems = completedTasks + completedHabits
        val completionFraction = if (totalItems == 0) 0f else completedItems.toFloat() / totalItems.toFloat()

        return DailyScheduleSnapshot(
            date = dateStr,
            items = sortedItems,
            summary = DailyScheduleSummary(
                date = dateStr,
                totalTasks = totalTasks,
                completedTasks = completedTasks,
                partialTasks = partialTasks,
                overdueTasks = overdueTasks,
                dueSoonTasks = dueSoonTasks,
                totalHabits = totalHabits,
                completedHabits = completedHabits,
                totalItems = totalItems,
                completedItems = completedItems,
                completionFraction = completionFraction,
            ),
        )
    }
}

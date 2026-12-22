package com.adnan.personallifetracker.feature.performance.domain

import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingLog
import com.adnan.personallifetracker.feature.routines.domain.RoutineCompletion
import com.adnan.personallifetracker.feature.routines.domain.RoutineItem
import com.adnan.personallifetracker.feature.salah.domain.SalahDayStatus
import com.adnan.personallifetracker.feature.salah.domain.SalahPrayer
import com.adnan.personallifetracker.feature.study.domain.StudySession
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import java.time.LocalDate
import kotlin.math.roundToInt

data class DailyPerformanceSnapshot(
    val date: LocalDate,
    val score: Int,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val taskCompletionRate: Float?,
    val salahCompleted: Int,
    val studyMinutes: Int,
    val quranAyahs: Int,
    val habitsCompleted: Int,
    val routinesCompleted: Int,
    val hasRecordedActivity: Boolean,
)

data class PerformanceReport(
    val today: DailyPerformanceSnapshot,
    val yesterday: DailyPerformanceSnapshot,
    val deltaFromYesterday: Int,
    val weeklyHistory: List<DailyPerformanceSnapshot>,
    val bestDay: DailyPerformanceSnapshot?,
)

/**
 * Pure, deterministic personal performance calculator comparing today against previous days
 * using only real persisted records.
 */
object PerformanceCalculator {

    fun scoreDay(
        date: LocalDate,
        tasks: List<Task>,
        habits: List<Habit>,
        salahForDay: SalahDayStatus?,
        studySessions: List<StudySession>,
        studyTargetMinutes: Int,
        quranLogs: List<QuranReadingLog>,
        routineItems: List<RoutineItem>,
        routineCompletions: List<RoutineCompletion>,
    ): DailyPerformanceSnapshot {
        val dateStr = date.toString()
        val dayTasks = tasks.filter { it.deletedAt == null && it.date == dateStr }
        val tasksTotal = dayTasks.size
        val tasksCompleted = dayTasks.count { it.status == TaskStatus.COMPLETED }
        val taskRate = if (tasksTotal == 0) null else tasksCompleted.toFloat() / tasksTotal.toFloat()

        val habitsCompleted = habits.count { it.archivedAt == null && it.isCompletedOn(date) }
        val activeHabits = habits.count { it.archivedAt == null }
        val habitRate = if (activeHabits == 0) null else habitsCompleted.toFloat() / activeHabits.toFloat()

        val salahDone = salahForDay?.completedCount ?: 0
        val salahRate = if (salahDone == 0 && salahForDay == null) null else salahDone.toFloat() / SalahPrayer.entries.size.toFloat()

        val studyMins = studySessions.filter { it.date == dateStr }.sumOf { it.durationMinutes }
        val studyRate = if (studyMins == 0) null else (studyMins.toFloat() / studyTargetMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

        val quranAyahs = quranLogs.filter { it.date == dateStr }.sumOf { it.ayahCount }
        val quranRate = if (quranAyahs > 0) 1f else null

        val dayRoutines = routineItems.filter { it.dayOfWeek == date.dayOfWeek }
        val dayRoutineCompletions = routineCompletions.filter { it.date == dateStr }.map { it.itemId }.toSet()
        val routinesDone = dayRoutines.count { it.id in dayRoutineCompletions }
        val routineRate = if (dayRoutines.isEmpty()) null else routinesDone.toFloat() / dayRoutines.size.toFloat()

        val contributing = listOfNotNull(taskRate, habitRate, salahRate, studyRate, quranRate, routineRate)
        val score = if (contributing.isEmpty()) {
            0
        } else {
            ((contributing.sum() / contributing.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        }

        val hasActivity = tasksTotal > 0 || habitsCompleted > 0 || salahDone > 0 ||
            studyMins > 0 || quranAyahs > 0 || routinesDone > 0

        return DailyPerformanceSnapshot(
            date = date,
            score = score,
            tasksCompleted = tasksCompleted,
            tasksTotal = tasksTotal,
            taskCompletionRate = taskRate,
            salahCompleted = salahDone,
            studyMinutes = studyMins,
            quranAyahs = quranAyahs,
            habitsCompleted = habitsCompleted,
            routinesCompleted = routinesDone,
            hasRecordedActivity = hasActivity,
        )
    }

    fun buildReport(
        referenceDate: LocalDate,
        tasks: List<Task>,
        habits: List<Habit>,
        salahDays: List<SalahDayStatus>,
        studySessions: List<StudySession>,
        studyTargetMinutes: Int,
        quranLogs: List<QuranReadingLog>,
        routineItems: List<RoutineItem>,
        routineCompletions: List<RoutineCompletion>,
    ): PerformanceReport {
        val salahByDate = salahDays.associateBy { it.date }
        val days = (6L downTo 0L).map { offset ->
            val day = referenceDate.minusDays(offset)
            scoreDay(
                date = day,
                tasks = tasks,
                habits = habits,
                salahForDay = salahByDate[day],
                studySessions = studySessions,
                studyTargetMinutes = studyTargetMinutes,
                quranLogs = quranLogs,
                routineItems = routineItems,
                routineCompletions = routineCompletions,
            )
        }
        val today = days.last()
        val yesterday = days[days.size - 2]
        val bestDay = days.filter { it.hasRecordedActivity }.maxByOrNull { it.score }

        return PerformanceReport(
            today = today,
            yesterday = yesterday,
            deltaFromYesterday = today.score - yesterday.score,
            weeklyHistory = days.reversed(),
            bestDay = bestDay,
        )
    }
}

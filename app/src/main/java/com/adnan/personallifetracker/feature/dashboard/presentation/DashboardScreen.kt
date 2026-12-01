package com.adnan.personallifetracker.feature.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.presentation.HabitViewModel
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.presentation.TasksViewModel
import java.time.LocalDate

@Composable
fun DashboardRoute(
    onToday: () -> Unit,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
    tasksViewModel: TasksViewModel = hiltViewModel(),
    habitViewModel: HabitViewModel = hiltViewModel(),
) {
    val tasksState by tasksViewModel.state.collectAsState()
    val habitsState by habitViewModel.state.collectAsState()

    DashboardScreen(
        onToday = onToday,
        onTasks = onTasks,
        onHabits = onHabits,
        tasks = tasksState.tasks,
        habits = habitsState.habits,
        today = LocalDate.now().toString(),
        now = System.currentTimeMillis(),
    )
}

@Composable
private fun DashboardScreen(
    onToday: () -> Unit,
    onTasks: () -> Unit,
    onHabits: () -> Unit,
    tasks: List<Task>,
    habits: List<Habit>,
    today: String,
    now: Long,
) {
    val todayTasks = tasks.filter { it.date == today }
    val completed = todayTasks.count { it.status == TaskStatus.COMPLETED }
    val unresolved = todayTasks.count { it.status != TaskStatus.COMPLETED }
    val overdue = tasks.count {
        it.deadlineAt != null && it.deadlineAt < now && it.status != TaskStatus.COMPLETED && it.status != TaskStatus.MISSED
    }
    val highPriority = todayTasks.count { it.priority.name == "HIGH" && it.status != TaskStatus.COMPLETED }
    val nextDeadline = tasks
        .filter { it.status != TaskStatus.COMPLETED && it.deadlineAt != null && it.deadlineAt >= now }
        .minByOrNull { it.deadlineAt!! }

    val completedHabits = habits.count { it.completions.contains(today) }
    val totalHabits = habits.size
    val bestStreak = habits.maxOfOrNull { it.currentStreak } ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Dashboard", style = MaterialTheme.typography.headlineMedium)
        Text("Your day at a glance", style = MaterialTheme.typography.bodyMedium)

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onToday,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Open Today")
        }

        Spacer(Modifier.height(16.dp))

        Text("Today's Tasks", style = MaterialTheme.typography.titleMedium)
        Text("$completed completed · $unresolved unresolved")
        if (overdue > 0) {
            Text("$overdue overdue", color = MaterialTheme.colorScheme.error)
        }
        if (highPriority > 0) {
            Text("$highPriority high-priority task(s) remaining")
        }
        nextDeadline?.deadlineAt?.let {
            Text(
                "Next deadline: ${
                    java.time.Instant.ofEpochMilli(it)
                        .atZone(java.time.ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, HH:mm"))
                }",
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(onClick = onTasks) {
            Text("Open Tasks")
        }

        Spacer(Modifier.height(16.dp))

        Text("Habits", style = MaterialTheme.typography.titleMedium)
        if (totalHabits == 0) {
            Text("No active habits yet")
        } else {
            Text("$completedHabits / $totalHabits completed today", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            val todayDate = runCatching { LocalDate.parse(today) }.getOrDefault(LocalDate.now())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                habits.take(4).forEach { habit ->
                    val doneToday = habit.completions.contains(today)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${habit.weeklyCompletions(todayDate)} / ${habit.targetPerWeek} this week" + if (doneToday) " ✓" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (doneToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Button(onClick = onHabits) {
            Text("Open Habits")
        }
    }
}


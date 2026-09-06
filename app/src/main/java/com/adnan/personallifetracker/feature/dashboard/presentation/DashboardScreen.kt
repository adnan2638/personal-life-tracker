package com.adnan.personallifetracker.feature.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.feature.tasks.domain.model.TaskStatus
import com.adnan.personallifetracker.feature.tasks.domain.model.Task
import com.adnan.personallifetracker.feature.tasks.presentation.TasksViewModel
import java.time.LocalDate

@Composable fun DashboardRoute(onTasks: () -> Unit, viewModel: TasksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    DashboardScreen(onTasks, state.tasks, LocalDate.now().toString(), System.currentTimeMillis())
}

@Composable
private fun DashboardScreen(onTasks: () -> Unit, tasks: List<Task>, today: String, now: Long) {
    val todayTasks = tasks.filter { it.date == today }
    val completed = todayTasks.count { it.status == TaskStatus.COMPLETED }
    val unresolved = todayTasks.count { it.status != TaskStatus.COMPLETED }
    val overdue = tasks.count { it.deadlineAt != null && it.deadlineAt < now && it.status != TaskStatus.COMPLETED && it.status != TaskStatus.MISSED }
    val highPriority = todayTasks.count { it.priority.name == "HIGH" && it.status != TaskStatus.COMPLETED }
    val nextDeadline = tasks.filter { it.status != TaskStatus.COMPLETED && it.deadlineAt != null && it.deadlineAt >= now }.minByOrNull { it.deadlineAt!! }
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("Dashboard", style = MaterialTheme.typography.headlineMedium)
        Text("Your day at a glance")
        Spacer(Modifier.padding(8.dp))
        Text("Today's Tasks", style = MaterialTheme.typography.titleMedium)
        Text("$completed completed · $unresolved unresolved")
        if (overdue > 0) Text("$overdue overdue", color = MaterialTheme.colorScheme.error)
        if (highPriority > 0) Text("$highPriority high-priority task(s) remaining")
        nextDeadline?.deadlineAt?.let { Text("Next deadline: ${java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("MMM d, HH:mm"))}") }
        Button(onClick = onTasks) { Text("Open Tasks") }
    }
}

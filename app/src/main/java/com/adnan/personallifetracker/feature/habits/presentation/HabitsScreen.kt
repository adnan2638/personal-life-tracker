package com.adnan.personallifetracker.feature.habits.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.feature.habits.domain.CreateHabitCommand
import com.adnan.personallifetracker.feature.habits.domain.Habit
import com.adnan.personallifetracker.feature.habits.domain.HabitFrequency
import com.adnan.personallifetracker.feature.habits.domain.UpdateHabitCommand
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsRoute(
    onAdd: () -> Unit,
    onHabit: (String) -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val today = LocalDate.now().toString()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habits") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Text("+")
            }
        },
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            state.habits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No habits yet. Add a habit to get started.")
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text("TODAY", style = MaterialTheme.typography.titleMedium)
                    }

                    items(state.habits, key = { it.id }) { habit ->
                        val isComplete = habit.completions.contains(today)
                        HabitCard(
                            habit = habit,
                            isCompletedToday = isComplete,
                            onClick = { onHabit(habit.id) },
                            onComplete = { viewModel.complete(habit.id) },
                            onUndo = { viewModel.undo(habit.id) },
                            onEdit = { onEdit(habit.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitCard(
    habit: Habit,
    isCompletedToday: Boolean,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onUndo: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = if (isCompletedToday) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isCompletedToday) "✓" else "○",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isCompletedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                    Column {
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        habit.formattedExpectedTime()?.let { time ->
                            Text(
                                text = "Expected $time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }

                Text(
                    text = "Streak: ${habit.streakDescription()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            habit.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = habit.weeklyProgressDescription(),
                style = MaterialTheme.typography.bodySmall,
                color = if (habit.isTargetAchieved()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isCompletedToday) "Completed today" else "Not completed today",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCompletedToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onEdit) {
                        Text("Edit")
                    }
                    if (isCompletedToday) {
                        OutlinedButton(onClick = onUndo) {
                            Text("Undo")
                        }
                    } else {
                        Button(onClick = onComplete) {
                            Text("Complete")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailsRoute(
    habitId: String,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val habit = state.habits.firstOrNull { it.id == habitId }
    val today = LocalDate.now().toString()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habit details") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
            )
        },
    ) { padding ->
        if (habit == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Habit not found")
            }
        } else {
            val isComplete = habit.completions.contains(today)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(habit.name, style = MaterialTheme.typography.headlineMedium)
                        habit.notes?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Routine Configuration", style = MaterialTheme.typography.titleMedium)
                            Text("Frequency: ${habit.frequency.name}")
                            Text("Weekly Target: ${habit.targetPerWeek} time(s) per week")
                            Text("Expected Time: ${habit.formattedExpectedTime() ?: "Not scheduled"}")
                            Text("Reminder: ${if (habit.reminderEnabled) "Enabled" else "Disabled"}")
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Progress & Streak", style = MaterialTheme.typography.titleMedium)
                            Text("Weekly Progress: ${habit.weeklyProgressDescription()}")
                            Text("Current Streak: ${habit.streakDescription()}")
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isComplete) "Today: Completed" else "Today: Not completed",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (isComplete) {
                                    OutlinedButton(onClick = { viewModel.undo(habit.id) }) {
                                        Text("Undo")
                                    }
                                } else {
                                    Button(onClick = { viewModel.complete(habit.id) }) {
                                        Text("Complete")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Completion History (${habit.completions.size})", style = MaterialTheme.typography.titleMedium)
                }

                if (habit.completions.isEmpty()) {
                    item {
                        Text("No completions recorded yet.", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    items(habit.completions) { dateStr ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(dateStr, style = MaterialTheme.typography.bodyMedium)
                                Text("Completed", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onEdit(habit.id) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Edit")
                        }
                        TextButton(
                            onClick = { viewModel.archive(habit.id, onBack) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Archive", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitFormRoute(
    habitId: String?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: HabitViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val existing = state.habits.firstOrNull { it.id == habitId }

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var frequency by remember(existing) { mutableStateOf(existing?.frequency ?: HabitFrequency.WEEKLY) }
    var targetPerWeek by remember(existing) { mutableIntStateOf(existing?.targetPerWeek ?: 7) }
    var expectedTime by remember(existing) { mutableStateOf(existing?.expectedTime.orEmpty()) }
    var reminderEnabled by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (habitId == null) "Add Habit" else "Edit Habit") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    placeholder = { Text("e.g. Workout, ML Learning, Qur'an") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error?.contains("name", ignoreCase = true) == true,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Frequency", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HabitFrequency.entries.forEach { f ->
                            FilterChip(
                                selected = frequency == f,
                                onClick = {
                                    frequency = f
                                    if (f == HabitFrequency.DAILY) targetPerWeek = 7
                                },
                                label = { Text(f.name) },
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Weekly Target: $targetPerWeek time(s) / week", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..7).forEach { num ->
                            FilterChip(
                                selected = targetPerWeek == num,
                                onClick = { targetPerWeek = num },
                                label = { Text("$num") },
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = expectedTime,
                    onValueChange = { expectedTime = it },
                    label = { Text("Expected time (optional)") },
                    placeholder = { Text("18:00") },
                    supportingText = { Text("24-hour time, e.g. 18:00 for 6:00 PM, 07:00 for 7:00 AM") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error?.contains("time", ignoreCase = true) == true,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reminder", style = MaterialTheme.typography.bodyLarge)
                        Text("Notify at expected time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it },
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }

            state.error?.let { error ->
                item {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }

            item {
                Button(
                    onClick = {
                        val trimmedTime = expectedTime.trim().ifBlank { null }
                        if (habitId == null) {
                            viewModel.create(
                                CreateHabitCommand(
                                    name = name,
                                    notes = notes.ifBlank { null },
                                    frequency = frequency,
                                    targetPerWeek = targetPerWeek,
                                    expectedTime = trimmedTime,
                                    reminderEnabled = reminderEnabled,
                                ),
                                onDone = onDone,
                            )
                        } else {
                            viewModel.update(
                                UpdateHabitCommand(
                                    id = habitId,
                                    name = name,
                                    notes = notes.ifBlank { null },
                                    frequency = frequency,
                                    targetPerWeek = targetPerWeek,
                                    expectedTime = trimmedTime,
                                    reminderEnabled = reminderEnabled,
                                ),
                                onDone = onDone,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (habitId == null) "Save habit" else "Update habit")
                }
            }

            if (habitId != null) {
                item {
                    OutlinedButton(
                        onClick = {
                            viewModel.archive(habitId, onDone)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Archive habit", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}



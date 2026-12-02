package com.adnan.personallifetracker.feature.goals.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.goals.domain.GoalRules
import com.adnan.personallifetracker.feature.goals.domain.model.CreateGoalCommand
import com.adnan.personallifetracker.feature.goals.domain.model.UpdateGoalCommand
import kotlin.math.roundToInt

/**
 * Create/edit form for a goal.
 *
 * Progress is editable only when creating, because the use case contract keeps progress
 * mutations in a single place (the details slider). Editing descriptive fields never
 * changes progress or completion state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalFormRoute(
    goalId: String?,
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var title by remember(goalId) { mutableStateOf("") }
    var notes by remember(goalId) { mutableStateOf("") }
    var targetDate by remember(goalId) { mutableStateOf("") }
    var progress by remember(goalId) { mutableStateOf(0f) }
    var loaded by remember(goalId) { mutableStateOf(goalId == null) }

    LaunchedEffect(goalId) {
        if (goalId != null) {
            val existing = viewModel.findGoal(goalId)
            if (existing != null) {
                title = existing.title
                notes = existing.notes.orEmpty()
                targetDate = existing.targetDate.orEmpty()
                progress = existing.progress.toFloat()
            }
            loaded = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event is GoalsEvent.Saved) onDone()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (goalId == null) "New goal" else "Edit goal") },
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
            contentPadding = PaddingValues(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Goal title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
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
            item {
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target date (optional)") },
                    supportingText = { Text("YYYY-MM-DD, leave empty for none") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            if (goalId == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Text(
                            text = "Starting progress: ${progress.roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Slider(
                            value = progress,
                            onValueChange = { progress = it },
                            valueRange = GoalRules.MIN_PROGRESS.toFloat()..GoalRules.MAX_PROGRESS.toFloat(),
                            steps = 19,
                        )
                    }
                }
            }
            state.error?.let { error ->
                item {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item {
                Button(
                    onClick = {
                        val cleanedDate = targetDate.trim().ifBlank { null }
                        val cleanedNotes = notes.trim().ifBlank { null }
                        val cleanedTitle = title.trim()
                        if (goalId == null) {
                            viewModel.create(
                                CreateGoalCommand(
                                    title = cleanedTitle,
                                    notes = cleanedNotes,
                                    targetDate = cleanedDate,
                                    progress = progress.roundToInt(),
                                ),
                            )
                        } else {
                            viewModel.update(
                                UpdateGoalCommand(
                                    id = goalId,
                                    title = cleanedTitle,
                                    notes = cleanedNotes,
                                    targetDate = cleanedDate,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = loaded,
                ) { Text(if (goalId == null) "Create goal" else "Save changes") }
            }
        }
    }
}

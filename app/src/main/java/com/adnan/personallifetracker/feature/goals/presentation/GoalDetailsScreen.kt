package com.adnan.personallifetracker.feature.goals.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.goals.domain.GoalRules
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Goal details: read the record, update progress, complete (with confirmation) or archive.
 *
 * Progress is persisted on slider release. Hitting 100 does not complete the goal by itself —
 * it opens a confirmation dialog, because completion is an explicit user decision.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalDetailsRoute(
    goalId: String,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var goal by remember { mutableStateOf<Goal?>(null) }
    var showCompleteDialog by remember { mutableStateOf(false) }
    var showArchiveDialog by remember { mutableStateOf(false) }

    // GAP-033: surface repository/validation failures (progress, complete, archive) as a
    // snackbar, matching GoalsRoute and GoalFormRoute.
    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    // Reload the record whenever the observable goal lists change, so the details view
    // reflects progress/completion updates without owning a second copy of the state.
    LaunchedEffect(goalId, state.activeGoals, state.completedGoals) {
        goal = viewModel.findGoal(goalId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event is GoalsEvent.Archived) onBack()
        }
    }

    val current = goal

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Goal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    if (current != null && current.status != GoalStatus.ARCHIVED) {
                        TextButton(onClick = { onEdit(current.id) }) { Text("Edit") }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            current == null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(AppSpacing.lg),
                contentAlignment = Alignment.Center,
            ) { Text("Goal not found") }

            else -> GoalDetailsContent(
                goal = current,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onProgressCommit = { progress ->
                    val wasCompleted = current.status == GoalStatus.COMPLETED
                    viewModel.setProgress(current.id, progress)
                    when {
                        // Reaching 100 on an active goal never completes it by itself — ask first.
                        progress >= GoalRules.MAX_PROGRESS && current.status == GoalStatus.ACTIVE -> {
                            showCompleteDialog = true
                        }
                        // GAP-033: dropping a completed goal below 100 reopens it in the domain
                        // (GoalRules.applyProgress clears COMPLETED + completedAt); confirm the
                        // transition with a snackbar so the state change is never silent.
                        wasCompleted && progress < GoalRules.MAX_PROGRESS -> scope.launch {
                            snackbarHostState.showSnackbar("Goal reopened — it moved back to Active.")
                        }
                    }
                },
                onComplete = { showCompleteDialog = true },
                onArchive = { showArchiveDialog = true },
            )
        }
    }

    if (showCompleteDialog && current != null) {
        AlertDialog(
            onDismissRequest = { showCompleteDialog = false },
            title = { Text("Mark goal as complete?") },
            text = { Text("“${current.title}” will move to the Completed section.") },
            confirmButton = {
                Button(onClick = {
                    showCompleteDialog = false
                    viewModel.complete(current.id)
                }) { Text("Mark complete") }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteDialog = false }) { Text("Not yet") }
            },
        )
    }

    if (showArchiveDialog && current != null) {
        AlertDialog(
            onDismissRequest = { showArchiveDialog = false },
            title = { Text("Archive goal?") },
            text = {
                Text("“${current.title}” will be hidden from your goals. Its progress and history are kept.")
            },
            confirmButton = {
                Button(onClick = {
                    showArchiveDialog = false
                    viewModel.archive(current.id)
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun GoalDetailsContent(
    goal: Goal,
    modifier: Modifier = Modifier,
    onProgressCommit: (Int) -> Unit,
    onComplete: () -> Unit,
    onArchive: () -> Unit,
) {
    // Slider holds a local value while dragging; it resets to the stored value on reload.
    var sliderValue by remember(goal.id, goal.progress) { mutableStateOf(goal.progress.toFloat()) }
    val overdue = GoalRules.isOverdue(goal, LocalDate.now())
    // GAP-033: a COMPLETED goal keeps its slider unlocked so dragging below 100% is the explicit
    // reopen control; only archived goals stay locked.
    val editable = goal.status != GoalStatus.ARCHIVED

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            Text(text = goal.title, style = MaterialTheme.typography.headlineMedium)
            when (goal.status) {
                GoalStatus.COMPLETED -> Text(
                    text = "Completed",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                GoalStatus.ARCHIVED -> Text(
                    text = "Archived",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GoalStatus.ACTIVE -> Unit
            }
            GoalRules.targetDateLabel(goal)?.let { label ->
                Text(
                    text = if (overdue) "$label · Past target date" else label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        goal.notes?.let { notes ->
            Text(text = notes, style = MaterialTheme.typography.bodyLarge)
        }

        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Progress", style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (goal.isCompleted) 1f else sliderValue / 100f },
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeWidth = 5.dp,
                        )
                        Text(
                            text = "${sliderValue.roundToInt()}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Text(text = "%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onProgressCommit(sliderValue.roundToInt()) },
                valueRange = GoalRules.MIN_PROGRESS.toFloat()..GoalRules.MAX_PROGRESS.toFloat(),
                steps = 19,
                enabled = editable,
            )
            Text(
                text = when (goal.status) {
                    GoalStatus.ACTIVE -> "Drag to update. Completion is confirmed separately."
                    GoalStatus.COMPLETED -> "Lower the progress below 100% to reopen this goal."
                    GoalStatus.ARCHIVED -> "Progress is locked for archived goals."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (goal.status == GoalStatus.ACTIVE) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Button(onClick = onComplete, modifier = Modifier.fillMaxWidth()) {
                    Text("Mark complete")
                }
                OutlinedButton(onClick = onArchive, modifier = Modifier.fillMaxWidth()) {
                    Text("Archive")
                }
            }
        }
    }
}

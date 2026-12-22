package com.adnan.personallifetracker.feature.study.presentation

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.study.domain.StudySubject
import com.adnan.personallifetracker.feature.study.domain.StudyTimerStatus
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyRoute(
    onBack: () -> Unit,
    viewModel: StudyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedSubject by remember { mutableStateOf<StudySubject?>(null) }
    var subjectMenuOpen by remember { mutableStateOf(false) }
    var linkDeepFocus by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.timer.status) {
        if (state.timer.status == StudyTimerStatus.RUNNING) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        } else {
            nowMillis = System.currentTimeMillis()
        }
    }

    if (showAddSubjectDialog) {
        var subjectName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSubjectDialog = false },
            title = { Text("Add Subject") },
            text = {
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text("Subject name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (subjectName.isNotBlank()) {
                            viewModel.addSubject(subjectName)
                            showAddSubjectDialog = false
                        }
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubjectDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showTargetDialog) {
        var targetText by remember(state.summary.dailyTargetMinutes) {
            mutableStateOf(state.summary.dailyTargetMinutes.toString())
        }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Daily Study Target") },
            text = {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit) },
                    label = { Text("Minutes per day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = targetText.toIntOrNull() ?: 120
                        viewModel.setDailyTarget(mins)
                        showTargetDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showTargetDialog = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study Time") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showTargetDialog = true }) { Text("Target") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val elapsedSec = (state.timer.elapsedMillis(nowMillis) / 1000L).coerceAtLeast(0L)
        val formattedElapsed = "%02d:%02d:%02d".format(elapsedSec / 3600L, (elapsedSec % 3600L) / 60L, elapsedSec % 60L)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(AppSpacing.lg),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = if (state.timer.status == StudyTimerStatus.IDLE) {
                                (selectedSubject?.name ?: "General Study").uppercase()
                            } else {
                                state.timer.subjectName.uppercase()
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = formattedElapsed,
                            style = TextStyle(fontSize = 44.sp, fontFeatureSettings = "tnum"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            when (state.timer.status) {
                                StudyTimerStatus.IDLE -> {
                                    Button(onClick = { viewModel.startSession(selectedSubject, linkDeepFocus) }) {
                                        Text("Start Study")
                                    }
                                }
                                StudyTimerStatus.RUNNING -> {
                                    OutlinedButton(onClick = viewModel::pause) { Text("Pause") }
                                    Button(onClick = viewModel::finishSession) { Text("Finish") }
                                }
                                StudyTimerStatus.PAUSED -> {
                                    Button(onClick = viewModel::resume) { Text("Resume") }
                                    OutlinedButton(onClick = viewModel::finishSession) { Text("Finish") }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.lg))
            }

            if (state.timer.status == StudyTimerStatus.IDLE) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { subjectMenuOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Subject: ${selectedSubject?.name ?: "General Study"}")
                            }
                            DropdownMenu(expanded = subjectMenuOpen, onDismissRequest = { subjectMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("General Study") },
                                    onClick = {
                                        selectedSubject = null
                                        subjectMenuOpen = false
                                    },
                                )
                                state.subjects.forEach { subject ->
                                    DropdownMenuItem(
                                        text = { Text(subject.name) },
                                        onClick = {
                                            selectedSubject = subject
                                            subjectMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedButton(onClick = { showAddSubjectDialog = true }) {
                            Text("+ Subject")
                        }
                    }
                    if (state.deepFocusAvailable && state.canStartDeepFocus) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = linkDeepFocus, onCheckedChange = { linkDeepFocus = it })
                            Text("Start 30m Deep Focus alongside study", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(AppSpacing.lg))
                }
            }

            item {
                Text(
                    text = "STUDY TOTALS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Today / Target", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${state.summary.todayMinutes} / ${state.summary.dailyTargetMinutes} min",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Last 7 days", style = MaterialTheme.typography.bodyLarge)
                    Text("${state.summary.weeklyMinutes} min", style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Last 30 days", style = MaterialTheme.typography.bodyLarge)
                    Text("${state.summary.monthlyMinutes} min", style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(AppSpacing.xl))
            }

            item {
                Text(
                    text = "STUDY HISTORY (${state.sessions.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
            }

            if (state.sessions.isEmpty()) {
                item {
                    Text(
                        text = "No study sessions recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(state.sessions.take(20), key = { _, s -> s.id }) { index, session ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.subjectName, style = MaterialTheme.typography.titleMedium)
                            val meta = buildString {
                                append(session.date)
                                if (session.deepFocusLinked) append(" · Deep Focus")
                            }
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${session.durationMinutes} min", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    if (index < minOf(state.sessions.lastIndex, 19)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

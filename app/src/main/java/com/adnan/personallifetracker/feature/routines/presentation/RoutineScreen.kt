package com.adnan.personallifetracker.feature.routines.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.routines.domain.RoutineCategory
import com.adnan.personallifetracker.feature.routines.domain.RoutineItem
import com.adnan.personallifetracker.feature.routines.domain.RoutineScheduleHelper
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineRoute(
    onBack: () -> Unit,
    viewModel: RoutineViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var editingItem by remember { mutableStateOf<RoutineItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    if (showEditor) {
        RoutineItemEditorDialog(
            initial = editingItem,
            dayOfWeek = state.selectedDayOfWeek,
            onDismiss = {
                showEditor = false
                editingItem = null
            },
            onSave = { name, category, sets, reps, weight ->
                viewModel.saveItem(editingItem?.id, name, category, sets, reps, weight)
                showEditor = false
                editingItem = null
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Routines & Workouts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add activity")
            }
        },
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

        val isViewingToday = state.selectedDayOfWeek == state.today.dayOfWeek
        val semanticColors = LocalSemanticColors.current

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = AppSpacing.lg,
                end = AppSpacing.lg,
                top = AppSpacing.sm,
                bottom = 88.dp,
            ),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day == state.selectedDayOfWeek,
                            onClick = { viewModel.selectDay(day) },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.md))
            }

            item {
                val dayTitle = state.selectedDayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                Text(
                    text = if (isViewingToday) "$dayTitle (Today)" else dayTitle,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(AppSpacing.xs))
            }

            if (state.itemsForSelectedDay.isEmpty()) {
                item {
                    Text(
                        text = "No exercises or routine activities configured for this day. Tap + to add one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = AppSpacing.md),
                    )
                }
            } else {
                itemsIndexed(
                    items = state.itemsForSelectedDay,
                    key = { _, item -> item.id },
                ) { index, item ->
                    val doneToday = item.id in state.completedTodayIds
                    val metrics = RoutineScheduleHelper.formatMetrics(item)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingItem = item
                                showEditor = true
                            }
                            .padding(vertical = AppSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                    ) {
                        if (isViewingToday) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable(role = Role.Checkbox) {
                                        viewModel.toggleCompletedToday(item.id)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (doneToday) Modifier.background(semanticColors.success)
                                            else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (doneToday) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            val sub = listOfNotNull(item.category.label, metrics).joinToString(" · ")
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        IconButton(onClick = { viewModel.removeItem(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove ${item.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (index < state.itemsForSelectedDay.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            if (state.historyDays.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(AppSpacing.xl))
                    Text(
                        text = "COMPLETED HISTORY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }
                itemsIndexed(state.historyDays) { index, day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(day.date.toString(), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${day.completedNames.size} completed",
                            style = MaterialTheme.typography.labelLarge,
                            color = semanticColors.success,
                        )
                    }
                    if (index < state.historyDays.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineItemEditorDialog(
    initial: RoutineItem?,
    dayOfWeek: DayOfWeek,
    onDismiss: () -> Unit,
    onSave: (name: String, category: RoutineCategory, sets: Int?, reps: Int?, weightKg: Double?) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: RoutineCategory.WORKOUT) }
    var setsText by remember { mutableStateOf(initial?.sets?.toString().orEmpty()) }
    var repsText by remember { mutableStateOf(initial?.reps?.toString().orEmpty()) }
    var weightText by remember { mutableStateOf(initial?.weightKg?.toString().orEmpty()) }

    val dayName = dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add to $dayName" else "Edit Activity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    RoutineCategory.entries.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Activity / Exercise name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { setsText = it.filter(Char::isDigit) },
                        label = { Text("Sets") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it.filter(Char::isDigit) },
                        label = { Text("Reps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Weight (kg, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(
                            trimmed,
                            category,
                            setsText.toIntOrNull(),
                            repsText.toIntOrNull(),
                            weightText.toDoubleOrNull(),
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

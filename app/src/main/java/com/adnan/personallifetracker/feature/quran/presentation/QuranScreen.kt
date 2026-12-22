package com.adnan.personallifetracker.feature.quran.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.quran.domain.DailySurahEntry
import com.adnan.personallifetracker.feature.quran.domain.QuranProgressionEngine
import com.adnan.personallifetracker.feature.quran.domain.SurahCatalog
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranRoute(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    viewModel: QuranViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showConfigDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    if (showConfigDialog) {
        QuranConfigDialog(
            initialSurah = state.readingState.startSurah,
            initialAyah = state.readingState.startAyah,
            initialTarget = state.readingState.dailyAyahTarget,
            onDismiss = { showConfigDialog = false },
            onSave = { surah, ayah, target, resetNow ->
                viewModel.updateReadingConfiguration(surah, ayah, target, resetNow)
                showConfigDialog = false
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Reading Position?") },
            text = {
                val startInfo = SurahCatalog.byNumber(state.readingState.startSurah)
                Text("Your current reading position will return to ${startInfo.englishName}, Ayah ${state.readingState.startAyah}. Past reading logs remain preserved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetProgression()
                        showResetConfirm = false
                    },
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quran Reading & Tilawat") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showConfigDialog = true }) {
                        Text("Configure")
                    }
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

        val currentSurah = SurahCatalog.byNumber(state.readingState.currentSurah)
        val (targetEndAyah, _, _) = QuranProgressionEngine.advanceWithinOrNextSurah(
            surahNumber = state.readingState.currentSurah,
            startAyah = state.readingState.currentAyah,
            ayahsToRead = state.readingState.dailyAyahTarget,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(AppSpacing.lg),
        ) {
            // ── Ayah-Level Reading Tracker Hero ───────────────────────────────
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    ) {
                        Text(
                            text = "CONTINUE READING",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${currentSurah.number}. ${currentSurah.englishName} (${currentSurah.arabicName})",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Ayah ${state.readingState.currentAyah} – $targetEndAyah (target ${state.readingState.dailyAyahTarget}/day · ${currentSurah.ayahCount} total in Surah)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.logReadingSession(state.readingState.dailyAyahTarget)
                                },
                            ) {
                                Text("Complete Target")
                            }
                            OutlinedButton(onClick = { showResetConfirm = true }) {
                                Text("Reset Position")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.lg))
            }

            // ── Weekly & Monthly Reading Stats ────────────────────────────────
            item {
                Text(
                    text = "READING STATISTICS",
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
                    Text("Today", style = MaterialTheme.typography.bodyLarge)
                    Text("${state.readingStats.todayAyahs} Ayahs", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Last 7 days", style = MaterialTheme.typography.bodyLarge)
                    Text("${state.readingStats.weeklyAyahs} Ayahs", style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Last 30 days", style = MaterialTheme.typography.bodyLarge)
                    Text("${state.readingStats.monthlyAyahs} Ayahs", style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(AppSpacing.xl))
            }

            // ── Daily 3 Surah Rolling Sequence (When Enabled) ─────────────────
            val overview = state.overview
            if (state.isEnabled && overview != null) {
                item {
                    val todayLabel = overview.todayPlan.date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
                    Text(
                        text = "DAILY 3 SURAH · $todayLabel".uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }

                itemsIndexed(
                    items = overview.todayPlan.entries,
                    key = { _, entry -> "today_${entry.date}_${entry.surah.number}" },
                ) { index, entry ->
                    SurahPlanRow(
                        entry = entry,
                        interactive = true,
                        onToggle = {
                            viewModel.toggleCompletion(
                                date = entry.date,
                                surahNumber = entry.surah.number,
                                completed = !entry.isCompleted,
                            )
                        },
                    )
                    if (index < overview.todayPlan.entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                item { Spacer(Modifier.height(AppSpacing.xl)) }
            }

            // ── Reading History ───────────────────────────────────────────────
            if (state.readingLogs.isNotEmpty()) {
                item {
                    Text(
                        text = "READING HISTORY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }
                itemsIndexed(
                    items = state.readingLogs.take(20),
                    key = { _, log -> log.id },
                ) { index, log ->
                    val surah = SurahCatalog.byNumber(log.surahNumber)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${surah.englishName} · Ayah ${log.startAyah}–${log.endAyah}", style = MaterialTheme.typography.titleMedium)
                            Text(log.date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${log.ayahCount} Ayahs", style = MaterialTheme.typography.labelLarge, color = LocalSemanticColors.current.success)
                    }
                    if (index < minOf(state.readingLogs.lastIndex, 19)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuranConfigDialog(
    initialSurah: Int,
    initialAyah: Int,
    initialTarget: Int,
    onDismiss: () -> Unit,
    onSave: (surah: Int, ayah: Int, target: Int, resetPositionToStart: Boolean) -> Unit,
) {
    var selectedSurah by remember { mutableIntStateOf(initialSurah) }
    var ayahText by remember { mutableStateOf(initialAyah.toString()) }
    var targetText by remember { mutableStateOf(initialTarget.toString()) }
    var surahMenuOpen by remember { mutableStateOf(false) }

    val surahInfo = SurahCatalog.byNumber(selectedSurah)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Quran Reading") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Box {
                    OutlinedButton(
                        onClick = { surahMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Start Surah: ${surahInfo.number}. ${surahInfo.englishName}")
                    }
                    DropdownMenu(
                        expanded = surahMenuOpen,
                        onDismissRequest = { surahMenuOpen = false },
                    ) {
                        SurahCatalog.all.forEach { info ->
                            DropdownMenuItem(
                                text = { Text("${info.number}. ${info.englishName} (${info.ayahCount})") },
                                onClick = {
                                    selectedSurah = info.number
                                    ayahText = "1"
                                    surahMenuOpen = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = ayahText,
                    onValueChange = { ayahText = it.filter(Char::isDigit) },
                    label = { Text("Starting Ayah (1–${surahInfo.ayahCount})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter(Char::isDigit) },
                    label = { Text("Daily Ayah target") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ayah = ayahText.toIntOrNull() ?: 1
                    val target = targetText.toIntOrNull() ?: 10
                    onSave(selectedSurah, ayah, target, true)
                },
            ) { Text("Save & Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SurahPlanRow(
    entry: DailySurahEntry,
    interactive: Boolean,
    onToggle: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current
    val dateStr = entry.date.toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (interactive) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(vertical = AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        if (interactive) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = if (entry.isCompleted) {
                            "Undo Surah ${entry.surah.englishName}"
                        } else {
                            "Complete Surah ${entry.surah.englishName}"
                        }
                    }
                    .clickable(role = Role.Checkbox, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .then(
                            if (entry.isCompleted) {
                                Modifier.background(semanticColors.success)
                            } else {
                                Modifier.border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (entry.isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Surah ${entry.surah.number} · ${entry.surah.englishName}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = if (entry.isCompleted) "Completed · $dateStr" else "Pending · $dateStr",
                style = MaterialTheme.typography.bodyMedium,
                color = if (entry.isCompleted) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = entry.surah.arabicName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

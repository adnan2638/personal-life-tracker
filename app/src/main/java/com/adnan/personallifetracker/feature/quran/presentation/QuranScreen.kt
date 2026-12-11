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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.quran.domain.DailySurahEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranRoute(
    onBack: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    viewModel: QuranViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quran Tilawat") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (!state.isLoading && !state.isEnabled) {
            // Toggle is OFF: the rolling sequence is not produced and history is untouched.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(AppSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    Text(
                        text = "Daily 3 Surah is turned off",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "The daily sequence is paused and no reminders are scheduled. " +
                            "Your reading history is kept on this device — enable the feature " +
                            "in Settings to resume.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onOpenSettings != null) {
                        Button(onClick = onOpenSettings) {
                            Text("Open Settings")
                        }
                    }
                }
            }
            return@Scaffold
        }

        val overview = state.overview
        if (state.isLoading || overview == null) {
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

        val todayLabel = remember(overview.todayPlan.date) {
            overview.todayPlan.date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
        }
        val tomorrowLabel = remember(overview.tomorrowPlan.date) {
            overview.tomorrowPlan.date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(AppSpacing.lg),
        ) {
            // ── Today's Summary Hero ──────────────────────────────────────────
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    ) {
                        Text(
                            text = "TODAY'S TILAWAT · $todayLabel".uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${overview.todayPlan.completedCount} / ${overview.todayPlan.totalCount} Surahs completed",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Rolling 3-Surah sequence starting from Surah 31 (Luqman).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.xl))
            }

            // ── Today's Reading Plan ──────────────────────────────────────────
            item {
                Text(
                    text = "TODAY'S READING",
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

            // ── Tomorrow's Reading Plan ───────────────────────────────────────
            item {
                Spacer(Modifier.height(AppSpacing.xl))
                Text(
                    text = "TOMORROW · $tomorrowLabel".uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
            }

            itemsIndexed(
                items = overview.tomorrowPlan.entries,
                key = { _, entry -> "tomorrow_${entry.date}_${entry.surah.number}" },
            ) { index, entry ->
                SurahPlanRow(
                    entry = entry,
                    interactive = false,
                    onToggle = {},
                )
                if (index < overview.tomorrowPlan.entries.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            // ── Recent Historical Progress ────────────────────────────────────
            if (overview.recentHistory.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(AppSpacing.xl))
                    Text(
                        text = "RECENT HISTORY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(AppSpacing.xs))
                }

                itemsIndexed(
                    items = overview.recentHistory,
                    key = { _, plan -> "hist_${plan.date}" },
                ) { index, plan ->
                    val dateText = plan.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                    val surahNums = plan.entries.joinToString(", ") { "${it.surah.number}. ${it.surah.englishName}" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(dateText, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = surahNums,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${plan.completedCount}/${plan.totalCount}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (plan.isFullyCompleted) {
                                LocalSemanticColors.current.success
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (index < overview.recentHistory.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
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
        } else {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${entry.surah.number}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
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
                text = if (interactive) {
                    if (entry.isCompleted) "Completed · $dateStr" else "Pending · $dateStr"
                } else {
                    "Scheduled · $dateStr"
                },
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

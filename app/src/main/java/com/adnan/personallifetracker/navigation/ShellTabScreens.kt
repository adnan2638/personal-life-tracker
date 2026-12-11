package com.adnan.personallifetracker.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.habits.domain.HabitAnalytics
import com.adnan.personallifetracker.feature.habits.presentation.HabitViewModel
import com.adnan.personallifetracker.feature.pomodoro.presentation.PomodoroViewModel
import com.adnan.personallifetracker.feature.quran.presentation.QuranViewModel
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Track hub tab: clean editorial index listing currently implemented tracking modules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackRoute(
    onOpenHabits: () -> Unit,
    onOpenPomodoro: () -> Unit = {},
    onOpenWellbeing: () -> Unit = {},
    onOpenQuran: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    habitViewModel: HabitViewModel = hiltViewModel(),
    pomodoroViewModel: PomodoroViewModel = hiltViewModel(),
    quranViewModel: QuranViewModel = hiltViewModel(),
) {
    val habitState by habitViewModel.state.collectAsState()
    val pomodoroState by pomodoroViewModel.state.collectAsState()
    val quranState by quranViewModel.state.collectAsState()

    val today = LocalDate.now()
    val summary = HabitAnalytics.weeklyConsistency(habitState.habits, today)
    val weeklyPct = (summary.consistencyFraction * 100f).roundToInt()

    val habitSubtitle = when {
        habitState.isLoading -> "Loading habits…"
        summary.activeCount == 0 -> "No active habits yet"
        else -> "${summary.completedTodayCount} of ${summary.activeCount} today · $weeklyPct% this week"
    }

    val pomodoroSubtitle = if (pomodoroState.isLoading) {
        "Loading focus timer…"
    } else {
        "${pomodoroState.summary.completedFocusSessions} sessions · ${pomodoroState.summary.totalFocusMinutes} min today"
    }

    val quranSubtitle = quranState.overview?.let { overview ->
        "${overview.todayPlan.completedCount} of ${overview.todayPlan.totalCount} Surahs completed today"
    } ?: "Daily rolling Tilawat"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Track") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = AppSpacing.sm),
        ) {
            item {
                Text(
                    text = "CONSISTENCY & ROUTINES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = AppSpacing.lg,
                        vertical = AppSpacing.xs,
                    ),
                )
            }

            item {
                TrackModuleRow(
                    title = "Habits",
                    subtitle = habitSubtitle,
                    onClick = onOpenHabits,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }

            item {
                TrackModuleRow(
                    title = "Pomodoro Focus",
                    subtitle = pomodoroSubtitle,
                    onClick = onOpenPomodoro,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }

            // Hidden entirely while the Daily 3 Surah toggle is OFF (or still undecided):
            // the sequence and its entry points stop with the setting.
            if (!quranState.isLoading && quranState.isEnabled) {
                item {
                    TrackModuleRow(
                        title = "Quran Tilawat",
                        subtitle = quranSubtitle,
                        onClick = onOpenQuran,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }

            item {
                TrackModuleRow(
                    title = "Digital Wellbeing",
                    subtitle = "Daily device & foreground app usage",
                    onClick = onOpenWellbeing,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun TrackModuleRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

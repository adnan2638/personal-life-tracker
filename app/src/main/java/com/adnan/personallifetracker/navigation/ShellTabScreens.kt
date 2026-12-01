package com.adnan.personallifetracker.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Track hub tab: clean editorial index listing only currently implemented tracking modules.
 * Unbuilt modules are intentionally omitted per Blueprint Section 5.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackRoute(
    onOpenHabits: () -> Unit,
    habitViewModel: HabitViewModel = hiltViewModel(),
) {
    val habitState by habitViewModel.state.collectAsState()
    val today = LocalDate.now()
    val summary = HabitAnalytics.weeklyConsistency(habitState.habits, today)
    val weeklyPct = (summary.consistencyFraction * 100f).roundToInt()

    val habitSubtitle = when {
        habitState.isLoading -> "Loading habits…"
        summary.activeCount == 0 -> "No active habits yet"
        else -> "${summary.completedTodayCount} of ${summary.activeCount} today · $weeklyPct% this week"
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Track") }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Text(
                text = "CONSISTENCY & ROUTINES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    start = AppSpacing.lg,
                    end = AppSpacing.lg,
                    top = AppSpacing.sm,
                    bottom = AppSpacing.xs,
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenHabits)
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    Text(
                        text = "Habits",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = habitSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Habits",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsRoute() {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Goals") }) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(AppSpacing.lg),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Text(
                    text = "No goals yet",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Long-term goals and milestones will appear here once added.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

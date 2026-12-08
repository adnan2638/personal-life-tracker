package com.adnan.personallifetracker.feature.wellbeing.presentation

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.wellbeing.domain.AppUsageItem
import com.adnan.personallifetracker.feature.wellbeing.domain.DailyUsageSummary
import com.adnan.personallifetracker.feature.wellbeing.domain.UsagePermissionStatus
import com.adnan.personallifetracker.feature.wellbeing.domain.WellbeingAnalytics
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellbeingRoute(
    onBack: () -> Unit,
    viewModel: WellbeingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Digital Wellbeing") },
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
    ) { padding ->
        val snapshot = state.snapshot
        when {
            state.isLoading || snapshot == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            snapshot.permissionStatus == UsagePermissionStatus.DENIED -> {
                UsagePermissionRequiredContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        }
                    },
                )
            }
            else -> {
                val daySummary = state.selectedDaySummary ?: snapshot.todaySummary
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(AppSpacing.lg),
                ) {
                    // ── Hero: Tracked Foreground App Usage ────────────────────
                    item {
                        UsageHeroCard(
                            summary = daySummary,
                            isToday = daySummary.date == LocalDate.now(),
                        )
                        Spacer(Modifier.height(AppSpacing.xl))
                    }

                    // ── 7-Day Historical & Weekly Overview ────────────────────
                    item {
                        Text(
                            text = "LAST 7 DAYS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(AppSpacing.xs))
                        Text(
                            text = "Weekly total: ${WellbeingAnalytics.formatDuration(snapshot.weeklyOverview.totalTrackedForegroundMillis)} · ${snapshot.weeklyOverview.activeDaysCount} active day(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(AppSpacing.sm))
                    }

                    val days = snapshot.weeklyOverview.dailySummaries.reversed()
                    itemsIndexed(days) { index, day ->
                        val isSelected = day.date == state.selectedDate
                        val dayLabel = day.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable { viewModel.selectDate(day.date) }
                                .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = if (day.hasRecords) {
                                    WellbeingAnalytics.formatDuration(day.totalTrackedForegroundMillis)
                                } else {
                                    "No records"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (day.hasRecords) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (index < days.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    // ── Individual App Usage Breakdown ────────────────────────
                    item {
                        Spacer(Modifier.height(AppSpacing.xl))
                        Text(
                            text = "APPS (${daySummary.apps.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(AppSpacing.xs))
                    }

                    if (!daySummary.hasRecords) {
                        item {
                            Text(
                                text = "No tracked foreground app usage recorded for this date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = AppSpacing.md),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = daySummary.apps,
                            key = { _, item -> item.packageName },
                        ) { index, item ->
                            val icon = remember(item.packageName) {
                                viewModel.loadAppIcon(item.packageName)
                            }
                            AppUsageRow(item = item, iconDrawable = icon)
                            if (index < daySummary.apps.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsagePermissionRequiredContent(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = modifier.padding(AppSpacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "Usage Access Required",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Digital Wellbeing uses Android's UsageStatsManager to show your daily foreground app usage on this device.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "All usage data remains strictly local on your phone and is never uploaded or shared.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onOpenSettings) {
                Text("Grant Usage Access")
            }
        }
    }
}

@Composable
private fun UsageHeroCard(
    summary: DailyUsageSummary,
    isToday: Boolean,
) {
    val dateTitle = if (isToday) {
        "Today's tracked app usage"
    } else {
        summary.date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
    }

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
                text = dateTitle.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = WellbeingAnalytics.formatDuration(summary.totalTrackedForegroundMillis),
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text = "Total tracked foreground app usage (distinct from independently verified device screen-on time).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppUsageRow(
    item: AppUsageItem,
    iconDrawable: Drawable?,
) {
    val bitmap = remember(iconDrawable) {
        iconDrawable?.let { drawableToBitmap(it) }
    }
    val pct = item.contributionPercent.roundToInt()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.appName,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${WellbeingAnalytics.formatDuration(item.foregroundTimeMillis)} · $pct%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LinearProgressIndicator(
                progress = { (item.contributionPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.coerceAtLeast(1)
    val height = drawable.intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

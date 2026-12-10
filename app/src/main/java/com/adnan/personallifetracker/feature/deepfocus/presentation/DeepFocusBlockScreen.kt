package com.adnan.personallifetracker.feature.deepfocus.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Content of the full-screen block screen shown over a blocked app while a session runs.
 * Deliberately minimal: no metrics, no decoration — what is blocked, until when, and the two
 * safe exits (end session / open settings).
 */
@Composable
fun DeepFocusBlockContent(
    blockedLabel: String,
    remainingMillis: Long,
    onEndSession: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "DEEP FOCUS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(AppSpacing.sm))
            Text(
                text = blockedLabel,
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(AppSpacing.xs))
            Text(
                text = if (remainingMillis > 0L) {
                    "Blocked for another ${formatRemaining(remainingMillis)}"
                } else {
                    "This app is on your blocked list"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AppSpacing.xl))
            Button(
                onClick = onEndSession,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("End session now")
            }
            Spacer(Modifier.height(AppSpacing.sm))
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Deep Focus settings")
            }
            Spacer(Modifier.height(AppSpacing.xl))
            Text(
                text = "Emergency calls, the notification shade, Home, and system settings " +
                    "always stay available. The session also ends automatically at its " +
                    "scheduled time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatRemaining(remainingMillis: Long): String {
    val totalMinutes = (remainingMillis / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "${minutes}m"
    }
}

/** Formats the session end time as a short local clock label (e.g. "4:32 PM"). */
fun formatSessionEnd(endAtEpochMillis: Long): String = runCatching {
    Instant.ofEpochMilli(endAtEpochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
}.getOrDefault("")

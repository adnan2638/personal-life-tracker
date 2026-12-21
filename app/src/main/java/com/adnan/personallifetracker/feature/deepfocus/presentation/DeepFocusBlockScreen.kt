package com.adnan.personallifetracker.feature.deepfocus.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
 *
 * Deliberately minimal and deliberately WITHOUT any settings/management exit (Bug A): the
 * previous "Deep Focus settings" button finished this activity and launched the main app,
 * which exposed the blocked app underneath and let the user change session settings from
 * inside a block. The only exits from here are the system Home gesture/button (provided as
 * an explicit "Go to Home" button, and also used for the Back key) and the session ending
 * on schedule. Returning to the blocked app via Recents re-triggers the accessibility
 * service, which shows this screen again while the session is active.
 */
@Composable
fun DeepFocusBlockContent(
    blockedLabel: String,
    remainingMillis: Long,
    sessionEndAtMillis: Long,
    onGoHome: () -> Unit,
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
                text = "This app is blocked during Deep Focus",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AppSpacing.md))
            Text(
                text = if (remainingMillis > 0L) {
                    "Blocked for another ${formatRemaining(remainingMillis)}" +
                        if (sessionEndAtMillis > 0L) {
                            " · ends ${formatSessionEnd(sessionEndAtMillis)}"
                        } else {
                            ""
                        }
                } else {
                    "This app is on your blocked list"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AppSpacing.xl))
            Button(
                onClick = onGoHome,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Go to Home")
            }
            Spacer(Modifier.height(AppSpacing.xl))
            Text(
                text = "Emergency calls, the notification shade, Home, and system settings " +
                    "always stay available. This screen cannot change Deep Focus settings; " +
                    "open Personal Life Tracker from Home to manage a session. It also ends " +
                    "automatically at its scheduled time.",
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

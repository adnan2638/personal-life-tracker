package com.adnan.personallifetracker.feature.appupdate.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.appupdate.domain.AvailableRelease
import com.adnan.personallifetracker.feature.appupdate.domain.UpdateCheckResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Settings → Check for updates.
 *
 * The check is strictly manual here: nothing happens until the button is pressed, the current
 * published release is fetched from GitHub's public Releases API, and the outcome (including
 * every failure) is stated plainly. Only public release metadata is fetched — no account, no
 * identifiers, and no local records ever leave the device.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateRoute(
    onBack: () -> Unit,
    viewModel: AppUpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Update") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
        ) {
            // ── 1. Installed build ──────────────────────────────────────────
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                ) {
                    Text(
                        text = "INSTALLED BUILD",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Version ${state.installedVersionName.ifBlank { "unknown" }}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Releases are published on GitHub. Checking compares this build with the newest published release.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ── 2. Manual check action ──────────────────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Button(
                    onClick = viewModel::checkForUpdates,
                    enabled = !state.isChecking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isChecking) "Checking GitHub…" else "Check for updates")
                }
                Text(
                    text = buildString {
                        append("Checks contact GitHub only when you tap the button above.")
                        state.lastCheckedAtMillis?.let { millis ->
                            append(" Last checked ")
                            append(formatTimestamp(millis))
                            append(".")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ── 3. Outcome ──────────────────────────────────────────────────
            when (val result = state.result) {
                is UpdateCheckResult.UpToDate -> StatusCard(
                    title = "You're on the latest release",
                    body = if (result.latestVersionName != null) {
                        "GitHub's newest published release is ${result.latestVersionName}; this build is ${result.installedVersionName}."
                    } else {
                        "This build is the newest published release."
                    },
                    accent = MaterialTheme.colorScheme.primary,
                )

                is UpdateCheckResult.UpdateAvailable -> UpdateAvailableCard(
                    result = result,
                    onDownload = { viewModel.openDownloadFor(result) },
                )

                is UpdateCheckResult.Failed -> StatusCard(
                    title = "Couldn't check for updates",
                    body = result.reason.toUserMessage(),
                    accent = MaterialTheme.colorScheme.error,
                )

                null -> Unit
            }

            if (state.downloadFailed) {
                Text(
                    text = "No app on this device could open the download link. The release is available at ${state.availableRelease?.releaseUrl ?: "GitHub Releases"}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // ── 4. Honest privacy footnote ─────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "The update check is the only part of the app that uses the internet. It downloads public release metadata from GitHub and sends nothing about you, your tasks, habits, goals, or reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableCard(
    result: UpdateCheckResult.UpdateAvailable,
    onDownload: () -> Unit,
) {
    val release = result.release
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            Text(
                text = "UPDATE AVAILABLE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = release.releaseName?.takeIf { it.isNotBlank() } ?: "Version ${release.versionName}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Published release ${release.versionName} is newer than the installed ${result.installedVersionName}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            release.notes?.let { notes ->
                Spacer(Modifier.height(AppSpacing.xs))
                Text(
                    text = notes.take(MAX_NOTES_CHARS).let {
                        if (notes.length > MAX_NOTES_CHARS) "$it…" else it
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            release.publishedAt?.let { published ->
                Text(
                    text = "Published ${published.take(10)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(AppSpacing.xs))

            Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (release.isDirectApkAsset) "Download the new APK"
                    else "Open the release page",
                )
            }
            Text(
                text = "The download opens in your browser. Android may ask you to allow installs from this source before updating.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusCard(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                )
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * One-time launch prompt shown for any newer stable release, and only after the user has not
 * already been offered that release. Dismissal is remembered per release version.
 */
@Composable
fun AppUpdateLaunchDialog(
    release: AvailableRelease,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update available") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = "Version ${release.versionName} has been published on GitHub and is newer than the build installed on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Updating is optional. Your tasks, habits, goals, and reminders stay on this device, and you can export a backup from Settings first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDownload) { Text("Download") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        },
    )
}

private const val MAX_NOTES_CHARS = 600

private fun formatTimestamp(epochMillis: Long): String = runCatching {
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()))
}.getOrDefault("earlier")

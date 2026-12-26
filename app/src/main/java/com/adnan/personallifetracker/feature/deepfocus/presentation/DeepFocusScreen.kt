package com.adnan.personallifetracker.feature.deepfocus.presentation

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusDuration
import kotlinx.coroutines.delay

/**
 * Deep Focus main screen (personal experimental build only).
 *
 * Flat divided Calm Precision layout: status + duration, permission instructions shown BEFORE
 * any jump into Android Settings, blocked/allowed app pickers, and explicit safety notes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepFocusRoute(
    onBack: () -> Unit,
    onOpenBlockedApps: () -> Unit,
    onOpenAllowedApps: () -> Unit,
    viewModel: DeepFocusViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccessibilityConsent by remember { mutableStateOf(false) }
    // Duration choice survives rotation/process recreation (stored by enum name).
    var selectedDurationName by rememberSaveable {
        mutableStateOf(DeepFocusDuration.MINUTES_30.name)
    }
    val selectedDuration = DeepFocusDuration.entries
        .firstOrNull { it.name == selectedDurationName } ?: DeepFocusDuration.MINUTES_30

    // Local 1 Hz clock for the session countdown (the state holds only the end timestamp).
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // When the clock reaches the scheduled end while this screen is open, clear the stored
    // session even if neither the service nor the block screen is running to notice first.
    val sessionEndAt = state.sessionEndAt
    LaunchedEffect(nowMillis, sessionEndAt) {
        if (sessionEndAt != null && nowMillis >= sessionEndAt) {
            viewModel.revalidateExpiredSession()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    LaunchedEffect(state.error) {
        state.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (showAccessibilityConsent) {
        AlertDialog(
            onDismissRequest = { showAccessibilityConsent = false },
            title = { Text("Enable the Deep Focus service?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = "Deep Focus needs Android's accessibility service to know which " +
                            "app is in the foreground while a session runs, so it can show the " +
                            "block screen for the apps you selected.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "It only ever sees the name of the app in front. It cannot read " +
                            "screen content, text you type, passwords, or notifications, and " +
                            "nothing it sees is sent anywhere — everything stays on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Next: Android Settings → Accessibility → Personal Life Tracker → " +
                            "turn it on. You can turn it off there anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityConsent = false
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        }
                    },
                ) {
                    Text("Open settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityConsent = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Deep Focus") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.isLoading) {
                Spacer(Modifier.height(AppSpacing.xl))
                Text(
                    text = "Loading Deep Focus…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                )
                return@Column
            }

            // ── Status ────────────────────────────────────────────────────────
            SectionHeader("STATUS")
            val endAt = state.sessionEndAt
            val activeSession = endAt != null && endAt > nowMillis

            ToggleRow(
                title = "Deep Focus",
                subtitle = when {
                    state.isEnabled -> "On · blocking arms when a session runs"
                    activeSession -> "Off for new sessions · current session continues until scheduled end"
                    else -> "Off · new sessions disabled"
                },
                checked = state.isEnabled,
                onCheckedChange = viewModel::setEnabled,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            InfoRow(
                title = "Session",
                // Honest status (Bug C): a running session whose accessibility service is
                // off is NOT blocking anything — say so instead of claiming "Active".
                value = if (endAt != null) {
                    val remaining = (endAt - nowMillis).coerceAtLeast(0L)
                    when {
                        remaining <= 0L -> "Ending…"
                        !state.accessibilityEnabled ->
                            "Running · service OFF — not blocking (ends ${formatSessionEnd(endAt)})"
                        else ->
                            "Active · ends ${formatSessionEnd(endAt)} " +
                                "(${formatRemainingShort(remaining)} left)"
                    }
                } else {
                    "Not running"
                },
                valueColor = if (
                    endAt != null && endAt > nowMillis && !state.accessibilityEnabled
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (endAt == null && state.isEnabled) {
                SectionHeader("SESSION LENGTH")
                DeepFocusDuration.entries.forEach { duration ->
                    DurationRow(
                        label = duration.label,
                        selected = selectedDuration == duration,
                        onSelect = { selectedDurationName = duration.name },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = AppSpacing.lg),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Spacer(Modifier.height(AppSpacing.lg))
                Button(
                    onClick = { viewModel.startSession(selectedDuration) },
                    enabled = state.canStartSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.lg),
                ) {
                    Text("Start focus session")
                }
                when {
                    !state.accessibilityEnabled -> HintText(
                        "Enable the accessibility service below before starting a session.",
                    )
                    state.blockedPackages.isEmpty() -> HintText(
                        "Add at least one blocked app first.",
                    )
                }
            }
            // A running session has no manual early-end control.
            Spacer(Modifier.height(AppSpacing.lg))

            // ── Permissions ───────────────────────────────────────────────────
            SectionHeader("PERMISSIONS")
            InfoRow(
                title = "Accessibility service",
                value = if (state.accessibilityEnabled) "Enabled" else "Not enabled",
                valueColor = if (state.accessibilityEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(
                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = "Why it is needed",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Android only tells an accessibility service which app is in the " +
                        "foreground, so Deep Focus can show the block screen the moment you open " +
                        "a blocked app. It monitors only the foreground package name — never " +
                        "screen content, text, passwords, or notifications — and the data never " +
                        "leaves your device. Calls, the notification shade, Home, and system " +
                        "settings are never blocked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (state.accessibilityEnabled) {
                        "To turn it off: Android Settings → Accessibility → Personal Life Tracker."
                    } else {
                        "To enable: tap the button below, then Android Settings → Accessibility → " +
                            "Personal Life Tracker → turn it on."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!state.accessibilityEnabled) {
                Spacer(Modifier.height(AppSpacing.sm))
                Button(
                    onClick = { showAccessibilityConsent = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.lg),
                ) {
                    Text("Review & enable service")
                }
                Spacer(Modifier.height(AppSpacing.sm))
            }

            Spacer(Modifier.height(AppSpacing.lg))

            // ── App selection ─────────────────────────────────────────────────
            SectionHeader("APPS")
            NavigationRow(
                title = "Blocked apps",
                subtitle = if (state.blockedPackages.isEmpty()) {
                    "None selected"
                } else {
                    state.blockedPackages.joinToString(", ") {
                        state.blockedLabels[it] ?: it
                    }
                },
                onClick = onOpenBlockedApps,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            NavigationRow(
                title = "Always allowed",
                subtitle = if (state.allowedPackages.isEmpty()) {
                    "None selected — an app cannot be in both lists"
                } else {
                    state.allowedPackages.joinToString(", ") {
                        state.allowedLabels[it] ?: it
                    }
                },
                onClick = onOpenAllowedApps,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // ── Safety ────────────────────────────────────────────────────────
            Spacer(Modifier.height(AppSpacing.lg))
            SectionHeader("SAFETY")
            Column(
                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                SafetyBullet("A session runs its full length and ends automatically at its scheduled time — there is no manual early-end option in the app or notification.")
                SafetyBullet("Sessions can never exceed 4 hours.")
                SafetyBullet("Restarting the app or rebooting the phone never extends a session: a running session keeps only its remaining time and still ends on schedule.")
                SafetyBullet("After a reboot, blocking resumes only while the accessibility service is running — Android does not let apps start it themselves, and some battery optimizers delay its restart.")
                SafetyBullet("Incoming calls, emergency dialing, the notification shade, Home, and system settings are always accessible.")
                SafetyBullet("Deep Focus is independent of the Pomodoro timer and never changes your focus sessions or reminders.")
            }
            Spacer(Modifier.height(AppSpacing.xl))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = AppSpacing.lg,
            end = AppSpacing.lg,
            top = AppSpacing.sm,
            bottom = AppSpacing.xs,
        ),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.padding(start = AppSpacing.md),
        )
    }
}

@Composable
private fun InfoRow(
    title: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
        )
    }
}

@Composable
private fun DurationRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = AppSpacing.sm),
        )
    }
}

@Composable
private fun NavigationRow(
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
            Text(title, style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.xs),
    )
}

@Composable
private fun SafetyBullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatRemainingShort(remainingMillis: Long): String {
    val totalMinutes = (remainingMillis / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "${minutes}m"
    }
}

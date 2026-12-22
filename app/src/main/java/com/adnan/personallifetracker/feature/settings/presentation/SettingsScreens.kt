package com.adnan.personallifetracker.feature.settings.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.profile.presentation.ProfileViewModel
import com.adnan.personallifetracker.feature.quran.presentation.DailySurahSettingsViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Focused Calm Precision Settings index giving access to the Daily 3 Surah toggle, Reminders,
 * Local Data & Safety, What's New, the manual GitHub Releases update check, and — in the
 * personal experimental build only — Deep Focus.
 *
 * [onOpenDeepFocus] is non-null only when the personal build flag is on; the stable
 * configuration never shows any Deep Focus surface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onOpenDataSafety: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenAppUpdate: () -> Unit,
    onBack: () -> Unit,
    onOpenPermissionSetup: () -> Unit = {},
    onOpenDeepFocus: (() -> Unit)? = null,
    viewModel: DataSafetyViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    dailySurahViewModel: DailySurahSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val profileState by profileViewModel.state.collectAsState()
    val dailySurahState by dailySurahViewModel.state.collectAsState()
    var showEditNameDialog by remember { mutableStateOf(false) }

    if (showEditNameDialog) {
        var draftName by remember(profileState.profile.name) {
            mutableStateOf(profileState.profile.name.orEmpty())
        }
        var localError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Profile Name") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = {
                        draftName = it
                        localError = null
                    },
                    label = { Text("Your name") },
                    singleLine = true,
                    isError = localError != null,
                    supportingText = localError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = draftName.trim()
                        if (trimmed.isEmpty()) {
                            localError = "Name cannot be blank"
                        } else {
                            profileViewModel.saveName(trimmed) { showEditNameDialog = false }
                        }
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .verticalScroll(rememberScrollState()),
        ) {
            SettingsSectionHeader("PROFILE")
            SettingsActionRow(
                title = "Display Name",
                subtitle = profileState.profile.name ?: "Not set — tap to personalize greetings",
                onClick = { showEditNameDialog = true },
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            SettingsSectionHeader("DAILY 3 SURAH")
            SettingsToggleRow(
                title = "Daily 3 Surah (Quran Tilawat)",
                subtitle = if (dailySurahState.isEnabled) {
                    "On · rolling 3-Surah sequence each day from Surah 31"
                } else {
                    "Off · the daily sequence is paused; reading history is kept"
                },
                checked = dailySurahState.isEnabled,
                onCheckedChange = dailySurahViewModel::setEnabled,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            SettingsSectionHeader("REMINDERS")
            SettingsActionRow(
                title = "Reminders & Notifications",
                subtitle = "Review every task and habit reminder, delivery permissions, and re-arm scheduling",
                onClick = onOpenReminders,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            SettingsSectionHeader("PERMISSIONS")
            SettingsActionRow(
                title = "Permission Setup Manager",
                subtitle = "Review and enable Notifications, Usage Access, Exact Alarms, and Battery settings",
                onClick = onOpenPermissionSetup,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            SettingsSectionHeader("DATA & PRIVACY")
            SettingsActionRow(
                title = "Data Safety & Local Backup",
                subtitle = "On-device storage guarantees, manual JSON backup, and validated restore",
                onClick = onOpenDataSafety,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(Modifier.height(AppSpacing.lg))

            // Personal experimental build only — onOpenDeepFocus is null in the stable build.
            if (onOpenDeepFocus != null) {
                SettingsSectionHeader("DEEP FOCUS · PERSONAL BUILD")
                SettingsActionRow(
                    title = "Deep Focus",
                    subtitle = "Restrict distracting apps during a focus session",
                    onClick = onOpenDeepFocus,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = AppSpacing.lg),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                Spacer(Modifier.height(AppSpacing.lg))
            }

            SettingsSectionHeader("ABOUT THIS RELEASE")
            SettingsActionRow(
                title = "What's New",
                subtitle = if (state.appVersionName.isNotBlank()) {
                    "Version ${state.appVersionName} release notes"
                } else {
                    "Release notes and recent updates"
                },
                onClick = onOpenWhatsNew,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            SettingsActionRow(
                title = "Check for updates",
                subtitle = if (state.appVersionName.isNotBlank()) {
                    "Compare version ${state.appVersionName} with the newest GitHub release"
                } else {
                    "Compare this build with the newest GitHub release"
                },
                onClick = onOpenAppUpdate,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = AppSpacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Column(
                modifier = Modifier.padding(
                    horizontal = AppSpacing.lg,
                    vertical = AppSpacing.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Text(
                    text = "Offline-first by design",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Personal Life Tracker has no account system, no cloud sync, and no analytics servers. Your tasks, habits, and goals stay on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Local Data & Safety screen: explains local storage clearly, shows stored record counts,
 * and provides manual SAF JSON export and validated, explicitly confirmed atomic restore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSafetyRoute(
    onBack: () -> Unit,
    viewModel: DataSafetyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(uri.toString())
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.prepareRestoreFromUri(uri.toString())
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data Safety") },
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
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
        ) {
            // ── 1. Local Storage Overview Card ──────────────────────────────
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
                        text = "STORED ON THIS DEVICE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "100% Local & Offline-First",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "All tasks, categories, habits, completion history, and goals are stored in a private local database on your device. Nothing is uploaded to any server, and Android cloud auto-backup is disabled.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ── 2. Current On-Device Record Counts ──────────────────────────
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
                        text = "Current Local Records",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.isLoadingCounts) {
                        Text(
                            text = "Checking local database…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val counts = state.localCounts
                        CountLine("Tasks (including archived)", counts.tasksCount)
                        CountLine("Task categories", counts.categoriesCount)
                        CountLine("Habits (including archived)", counts.habitsCount)
                        CountLine("Habit completion entries", counts.habitCompletionsCount)
                        CountLine("Goals (including archived)", counts.goalsCount)
                        CountLine("Reminders", counts.remindersCount)
                    }
                }
            }

            // ── 3. Manual Backup & Restore Actions ──────────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = "Manual Backup & Restore",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Uninstalling the app or resetting your device permanently erases local app storage unless you export a backup file first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(AppSpacing.xs))

                Button(
                    onClick = {
                        val today = LocalDate.now().toString()
                        createBackupLauncher.launch("personal-life-tracker-backup-$today.json")
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isBusy) "Working…" else "Export backup (.json)")
                }

                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(
                            arrayOf("application/json", "text/plain", "*/*"),
                        )
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Restore from backup file")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // ── 4. Guarantees & Important Limitations ───────────────────────
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = "Safety Notes",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SafetyBullet("Backups are plain UTF-8 JSON files containing your tasks, habits, goals, and reminder settings. Store exported files somewhere you trust.")
                SafetyBullet("Before restoring, the app validates the backup format, schema version, and category/habit relationships without touching your current data.")
                SafetyBullet("Restoring replaces your current database in a single atomic transaction after your confirmation. If anything fails, your existing records remain intact.")
            }
        }
    }

    val pending = state.pendingRestore
    if (pending != null) {
        val exportedDateLabel = remember(pending.payload.exportedAtEpochMillis) {
            runCatching {
                Instant.ofEpochMilli(pending.payload.exportedAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()))
            }.getOrDefault("Unknown date")
        }

        AlertDialog(
            onDismissRequest = viewModel::cancelPendingRestore,
            title = { Text("Replace local data with backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = "Backup exported $exportedDateLabel (app v${pending.payload.appVersionName}, schema v${pending.payload.roomSchemaVersion}).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Incoming backup: ${pending.incomingCounts.tasksCount} tasks, " +
                            "${pending.incomingCounts.categoriesCount} categories, " +
                            "${pending.incomingCounts.habitsCount} habits " +
                            "(${pending.incomingCounts.habitCompletionsCount} completions), " +
                            "${pending.incomingCounts.goalsCount} goals, " +
                            "${pending.incomingCounts.remindersCount} reminders.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "This will overwrite the ${pending.existingCounts.totalRecords} record(s) currently on this device. Export a backup first if you want to keep your current state.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmPendingRestore) {
                    Text("Replace & restore")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelPendingRestore) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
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
private fun SettingsActionRow(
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

/** Flat divided ON/OFF row with a trailing Switch (Calm Precision control style). */
@Composable
private fun SettingsToggleRow(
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.padding(start = AppSpacing.md),
        )
    }
}

@Composable
private fun CountLine(label: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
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

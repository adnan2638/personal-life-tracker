package com.adnan.personallifetracker.feature.permissions.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.permissions.domain.PermissionItemStatus
import com.adnan.personallifetracker.feature.permissions.domain.PermissionKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSetupRoute(
    onBack: () -> Unit,
    viewModel: PermissionSetupViewModel = hiltViewModel(),
) {
    val summary by viewModel.state.collectAsState()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refresh()
        if (!granted) {
            openNotificationSettings(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Permission Setup") },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(AppSpacing.lg),
        ) {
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
                            text = if (summary.isComplete) "SETUP COMPLETE" else "PERMISSIONS STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${summary.grantedCount} of ${summary.totalCount} permissions enabled",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Only permissions required by active features are listed. Status refreshes automatically when you return from Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.xl))
            }

            itemsIndexed(summary.items) { index, item ->
                PermissionSetupRow(
                    item = item,
                    onAction = {
                        when (item.kind) {
                            PermissionKind.NOTIFICATIONS -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !item.isGranted) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openNotificationSettings(context)
                                }
                            }
                            PermissionKind.USAGE_ACCESS -> openSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            PermissionKind.EXACT_ALARMS -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val uri = Uri.parse("package:${context.packageName}")
                                    openSettings(context, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri)
                                } else {
                                    openNotificationSettings(context)
                                }
                            }
                            PermissionKind.BATTERY_OPTIMIZATION -> {
                                val uri = Uri.parse("package:${context.packageName}")
                                openSettings(
                                    context,
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    uri,
                                    fallbackAction = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                                )
                            }
                            PermissionKind.ACCESSIBILITY_DEEP_FOCUS -> {
                                openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            }
                        }
                    },
                )
                if (index < summary.items.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun PermissionSetupRow(
    item: PermissionItemStatus,
    onAction: () -> Unit,
) {
    val semanticColors = LocalSemanticColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = item.featureLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (item.isGranted) "Granted" else "Missing",
                style = MaterialTheme.typography.labelLarge,
                color = if (item.isGranted) semanticColors.success else MaterialTheme.colorScheme.error,
            )
        }

        Text(
            text = item.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!item.isGranted) {
            OutlinedButton(onClick = onAction) {
                Text(if (item.requiresSystemSettings) "Open Settings" else "Enable")
            }
        }
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openSettings(
    context: Context,
    action: String,
    data: Uri? = null,
    fallbackAction: String? = null,
) {
    val intent = Intent(action, data).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { context.startActivity(intent) }.isSuccess
    if (!launched && fallbackAction != null) {
        runCatching {
            context.startActivity(
                Intent(fallbackAction).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            )
        }
    }
}

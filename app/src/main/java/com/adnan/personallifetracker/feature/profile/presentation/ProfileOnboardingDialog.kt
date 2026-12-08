package com.adnan.personallifetracker.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing

/**
 * Shown once on first launch (or first launch after update) when no user name is stored.
 */
@Composable
fun ProfileOnboardingDialog(
    error: String?,
    onSaveName: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { /* Require explicit name entry on initial onboarding */ },
        title = {
            Text(
                text = "Welcome to Personal Life Tracker",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = "What should we call you? Your name stays on this device and personalizes your daily greeting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        localError = null
                    },
                    label = { Text("Your name") },
                    singleLine = true,
                    isError = localError != null || error != null,
                    supportingText = (localError ?: error)?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        localError = "Please enter your name"
                    } else {
                        onSaveName(trimmed)
                    }
                },
            ) {
                Text("Continue")
            }
        },
    )
}

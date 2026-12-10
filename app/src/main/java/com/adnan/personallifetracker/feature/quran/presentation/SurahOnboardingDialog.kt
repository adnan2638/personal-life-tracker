package com.adnan.personallifetracker.feature.quran.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing

/**
 * One-time Enable / Skip choice shown to brand-new users during first-run onboarding, right
 * after the profile-name dialog. The choice is persisted immediately (Enable or Skip), so it
 * survives restarts; existing users never see this dialog and keep the default-enabled
 * behavior.
 */
@Composable
fun SurahOnboardingDialog(
    onEnable: () -> Unit,
    onSkip: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { /* An explicit Enable or Skip choice is required. */ },
        title = {
            Text(
                text = "Daily 3 Surah",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = "Follow a rolling daily Tilawat sequence of 3 Surahs, starting from " +
                        "Surah 31 and wrapping around all 114. You can turn this off anytime in " +
                        "Settings, and your reading history always stays on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Prefer to skip? You can enable it later from Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onEnable) {
                Text("Enable")
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text("Skip for now")
            }
        },
    )
}

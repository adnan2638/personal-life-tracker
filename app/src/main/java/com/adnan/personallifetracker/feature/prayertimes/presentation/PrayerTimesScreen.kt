package com.adnan.personallifetracker.feature.prayertimes.presentation

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.feature.prayertimes.domain.AsrMadhhab
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCalculationMethod
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCityPresets
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerLocation
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerTimeCalculator
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerTimesRoute(
    onBack: () -> Unit,
    viewModel: PrayerTimesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var showCityDialog by remember { mutableStateOf(false) }
    var methodMenuOpen by remember { mutableStateOf(false) }
    var madhhabMenuOpen by remember { mutableStateOf(false) }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000L)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.detectDeviceLocation()
    }

    if (showCityDialog) {
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("Select City") },
            text = {
                Column {
                    PrayerCityPresets.all.forEach { preset ->
                        TextButton(
                            onClick = {
                                viewModel.setLocation(
                                    PrayerLocation(preset.name, preset.latitude, preset.longitude, false),
                                )
                                showCityDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(preset.name, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) { Text("Close") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Prayer Times") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val times = state.todayTimes
        if (state.isLoading || times == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val liveNext = remember(now.minute, now.second, state.settings) {
            PrayerTimeCalculator.nextPrayer(now, state.settings)
        }
        val remSec = (liveNext.remainingMillis / 1000L).coerceAtLeast(0L)
        val countdown = "%02d:%02d:%02d".format(remSec / 3600L, (remSec % 3600L) / 60L, remSec % 60L)
        val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }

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
                            text = "NEXT PRAYER · ${state.settings.location.cityName}".uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${liveNext.prayer.displayName} · ${liveNext.time.format(timeFmt)}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "in $countdown" + if (liveNext.isTomorrow) " (tomorrow)" else "",
                            style = TextStyle(fontSize = 24.sp, fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.lg))
            }

            val rows = listOf(
                "Fajr" to times.fajr,
                "Sunrise" to times.sunrise,
                "Dhuhr" to times.dhuhr,
                "Asr" to times.asr,
                "Maghrib" to times.maghrib,
                "Sunset" to times.sunset,
                "Isha" to times.isha,
            )

            items(rows.size) { index ->
                val (name, time) = rows[index]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = time.format(timeFmt),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            item {
                Spacer(Modifier.height(AppSpacing.xl))
                Text(
                    text = "CALCULATION & LOCATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedButton(
                        onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Auto Location")
                    }
                    OutlinedButton(
                        onClick = { showCityDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Select City")
                    }
                }
                Spacer(Modifier.height(AppSpacing.sm))
                Box {
                    OutlinedButton(
                        onClick = { methodMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Method: ${state.settings.method.displayName}")
                    }
                    DropdownMenu(expanded = methodMenuOpen, onDismissRequest = { methodMenuOpen = false }) {
                        PrayerCalculationMethod.entries.forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method.displayName) },
                                onClick = {
                                    viewModel.setMethod(method)
                                    methodMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.sm))
                Box {
                    OutlinedButton(
                        onClick = { madhhabMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Asr: ${state.settings.asrMadhhab.displayName}")
                    }
                    DropdownMenu(expanded = madhhabMenuOpen, onDismissRequest = { madhhabMenuOpen = false }) {
                        AsrMadhhab.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.displayName) },
                                onClick = {
                                    viewModel.setAsrMadhhab(m)
                                    madhhabMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

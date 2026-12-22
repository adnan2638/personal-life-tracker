package com.adnan.personallifetracker.feature.tafsir.presentation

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import com.adnan.personallifetracker.core.designsystem.theme.AppSpacing
import com.adnan.personallifetracker.core.designsystem.theme.LocalSemanticColors
import com.adnan.personallifetracker.feature.quran.domain.SurahCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TafsirRoute(
    onBack: () -> Unit,
    viewModel: TafsirViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    var selectedSurah by remember(state.position) { mutableIntStateOf(state.position.lastSurah) }
    var startAyahText by remember(state.position) {
        val nextAyah = (state.position.lastAyah + 1).coerceAtMost(SurahCatalog.byNumber(state.position.lastSurah).ayahCount)
        mutableStateOf(if (state.position.updatedAt == 0L) "1" else nextAyah.toString())
    }
    var endAyahText by remember(state.position) {
        val maxA = SurahCatalog.byNumber(state.position.lastSurah).ayahCount
        val nextAyah = (state.position.lastAyah + 1).coerceAtMost(maxA)
        mutableStateOf(if (state.position.updatedAt == 0L) "5" else (nextAyah + 4).coerceAtMost(maxA).toString())
    }
    var notes by remember { mutableStateOf("") }
    var surahMenuOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tafsir Tracker") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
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

        val lastSurahInfo = SurahCatalog.byNumber(state.position.lastSurah)
        val currentSurahInfo = SurahCatalog.byNumber(selectedSurah)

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
                            text = "LAST STUDIED POSITION",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (state.position.updatedAt == 0L) {
                                "No Tafsir recorded yet"
                            } else {
                                "${lastSurahInfo.number}. ${lastSurahInfo.englishName} · Ayah ${state.position.lastAyah}"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Tracked independently from Quran reading progress.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(AppSpacing.lg))
            }

            item {
                Text(
                    text = "LOG TAFSIR STUDY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.sm))
                Box {
                    OutlinedButton(
                        onClick = { surahMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Surah: ${currentSurahInfo.number}. ${currentSurahInfo.englishName} (${currentSurahInfo.ayahCount} Ayahs)")
                    }
                    DropdownMenu(expanded = surahMenuOpen, onDismissRequest = { surahMenuOpen = false }) {
                        SurahCatalog.all.forEach { info ->
                            DropdownMenuItem(
                                text = { Text("${info.number}. ${info.englishName}") },
                                onClick = {
                                    selectedSurah = info.number
                                    startAyahText = "1"
                                    endAyahText = 5.coerceAtMost(info.ayahCount).toString()
                                    surahMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedTextField(
                        value = startAyahText,
                        onValueChange = { startAyahText = it.filter(Char::isDigit) },
                        label = { Text("From Ayah") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = endAyahText,
                        onValueChange = { endAyahText = it.filter(Char::isDigit) },
                        label = { Text("To Ayah") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(AppSpacing.sm))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Study notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(AppSpacing.sm))
                Button(
                    onClick = {
                        val s = startAyahText.toIntOrNull() ?: 1
                        val e = endAyahText.toIntOrNull() ?: s
                        viewModel.logTafsir(selectedSurah, s, e, notes)
                        notes = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mark Tafsir Completed")
                }
                Spacer(Modifier.height(AppSpacing.xl))
            }

            item {
                Text(
                    text = "STUDY HISTORY (${state.entries.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(AppSpacing.xs))
            }

            if (state.entries.isEmpty()) {
                item {
                    Text(
                        text = "No Tafsir sessions logged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(state.entries, key = { _, e -> e.id }) { index, entry ->
                    val sInfo = SurahCatalog.byNumber(entry.surahNumber)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sInfo.englishName} · Ayah ${entry.startAyah}–${entry.endAyah}", style = MaterialTheme.typography.titleMedium)
                            val meta = listOfNotNull(entry.date, entry.notes).joinToString(" · ")
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Done", style = MaterialTheme.typography.labelLarge, color = LocalSemanticColors.current.success)
                    }
                    if (index < state.entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

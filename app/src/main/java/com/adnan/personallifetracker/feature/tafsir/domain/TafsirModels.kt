package com.adnan.personallifetracker.feature.tafsir.domain

import com.adnan.personallifetracker.feature.quran.domain.SurahCatalog
import kotlinx.coroutines.flow.Flow

data class TafsirPosition(
    val lastSurah: Int = 1,
    val lastAyah: Int = 1,
    val updatedAt: Long = 0L,
)

data class TafsirEntry(
    val id: String,
    val date: String,
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int,
    val notes: String?,
    val completedAt: Long,
)

interface TafsirRepository {
    fun observePosition(): Flow<TafsirPosition>
    fun observeEntries(): Flow<List<TafsirEntry>>
    suspend fun recordCompletion(
        date: String,
        surahNumber: Int,
        startAyah: Int,
        endAyah: Int,
        notes: String?,
        nowMillis: Long,
    )
    suspend fun deleteEntry(id: String)
}

object TafsirValidator {
    fun normalizeRange(surahNumber: Int, startAyah: Int, endAyah: Int): Pair<Int, Int> {
        val maxAyah = SurahCatalog.byNumber(surahNumber).ayahCount
        val s = startAyah.coerceIn(1, maxAyah)
        val e = endAyah.coerceIn(s, maxAyah)
        return s to e
    }
}

package com.adnan.personallifetracker.feature.tafsir.data

import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirDao
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirEntryEntity
import com.adnan.personallifetracker.feature.tafsir.data.local.TafsirPositionEntity
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirEntry
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirPosition
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirRepository
import com.adnan.personallifetracker.feature.tafsir.domain.TafsirValidator
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class TafsirRepositoryImpl @Inject constructor(
    private val dao: TafsirDao,
) : TafsirRepository {

    override fun observePosition(): Flow<TafsirPosition> =
        dao.observePosition().map { entity ->
            if (entity == null) TafsirPosition()
            else TafsirPosition(entity.lastSurah, entity.lastAyah, entity.updatedAt)
        }

    override fun observeEntries(): Flow<List<TafsirEntry>> =
        dao.observeEntries().map { list ->
            list.map {
                TafsirEntry(
                    id = it.id,
                    date = it.date,
                    surahNumber = it.surahNumber,
                    startAyah = it.startAyah,
                    endAyah = it.endAyah,
                    notes = it.notes,
                    completedAt = it.completedAt,
                )
            }
        }

    override suspend fun recordCompletion(
        date: String,
        surahNumber: Int,
        startAyah: Int,
        endAyah: Int,
        notes: String?,
        nowMillis: Long,
    ) {
        val (s, e) = TafsirValidator.normalizeRange(surahNumber, startAyah, endAyah)
        dao.insertEntry(
            TafsirEntryEntity(
                id = UUID.randomUUID().toString(),
                date = date,
                surahNumber = surahNumber,
                startAyah = s,
                endAyah = e,
                notes = notes?.trim()?.ifBlank { null },
                completedAt = nowMillis,
            ),
        )
        dao.upsertPosition(
            TafsirPositionEntity(
                id = "default",
                lastSurah = surahNumber,
                lastAyah = e,
                updatedAt = nowMillis,
            ),
        )
    }

    override suspend fun deleteEntry(id: String) {
        dao.deleteEntry(id)
    }
}

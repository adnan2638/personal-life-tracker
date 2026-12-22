package com.adnan.personallifetracker.feature.quran.data

import com.adnan.personallifetracker.feature.quran.data.local.QuranConfigEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranDailyCompletionEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranDao
import com.adnan.personallifetracker.feature.quran.data.local.QuranReadingLogEntity
import com.adnan.personallifetracker.feature.quran.data.local.QuranReadingStateEntity
import com.adnan.personallifetracker.feature.quran.domain.QuranCompletionRecord
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingLog
import com.adnan.personallifetracker.feature.quran.domain.QuranReadingState
import com.adnan.personallifetracker.feature.quran.domain.QuranRepository
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class QuranRepositoryImpl @Inject constructor(
    private val dao: QuranDao,
) : QuranRepository {

    override suspend fun ensureStartDate(today: LocalDate): LocalDate {
        val existing = dao.getConfig()
        if (existing != null) {
            return runCatching { LocalDate.parse(existing.startDate) }.getOrDefault(today)
        }
        val entity = QuranConfigEntity(
            id = "default",
            startDate = today.toString(),
            createdAt = System.currentTimeMillis(),
        )
        dao.insertConfigIfAbsent(entity)
        val after = dao.getConfig()
        return after?.let { runCatching { LocalDate.parse(it.startDate) }.getOrNull() } ?: today
    }

    override fun observeStartDate(): Flow<LocalDate?> =
        dao.observeConfig().map { cfg ->
            cfg?.let { runCatching { LocalDate.parse(it.startDate) }.getOrNull() }
        }

    override fun observeAllCompletions(): Flow<List<QuranCompletionRecord>> =
        dao.observeAllCompletions().map { list ->
            list.map { entity ->
                QuranCompletionRecord(
                    date = entity.date,
                    surahNumber = entity.surahNumber,
                    completedAt = entity.completedAt,
                )
            }
        }

    override suspend fun markSurahCompleted(date: LocalDate, surahNumber: Int, completedAt: Long) {
        dao.insertCompletion(
            QuranDailyCompletionEntity(
                date = date.toString(),
                surahNumber = surahNumber,
                completedAt = completedAt,
            ),
        )
    }

    override suspend fun undoSurahCompletion(date: LocalDate, surahNumber: Int) {
        dao.deleteCompletion(date = date.toString(), surahNumber = surahNumber)
    }

    override fun observeReadingState(): Flow<QuranReadingState> =
        dao.observeReadingState().map { entity -> entity?.toDomain() ?: QuranReadingState() }

    override suspend fun getReadingState(): QuranReadingState =
        dao.getReadingState()?.toDomain() ?: QuranReadingState()

    override suspend fun saveReadingState(state: QuranReadingState) {
        dao.upsertReadingState(state.toEntity())
    }

    override fun observeReadingLogs(): Flow<List<QuranReadingLog>> =
        dao.observeReadingLogs().map { list -> list.map { it.toDomain() } }

    override suspend fun recordReadingLog(log: QuranReadingLog) {
        dao.insertReadingLog(log.toEntity())
    }
}

private fun QuranReadingStateEntity.toDomain(): QuranReadingState =
    QuranReadingState(
        startSurah = startSurah,
        startAyah = startAyah,
        dailyAyahTarget = dailyAyahTarget,
        currentSurah = currentSurah,
        currentAyah = currentAyah,
        totalAyahsRead = totalAyahsRead,
        updatedAt = updatedAt,
    )

private fun QuranReadingState.toEntity(): QuranReadingStateEntity =
    QuranReadingStateEntity(
        id = "default",
        startSurah = startSurah,
        startAyah = startAyah,
        dailyAyahTarget = dailyAyahTarget,
        currentSurah = currentSurah,
        currentAyah = currentAyah,
        totalAyahsRead = totalAyahsRead,
        updatedAt = updatedAt,
    )

private fun QuranReadingLogEntity.toDomain(): QuranReadingLog =
    QuranReadingLog(
        id = id,
        date = date,
        surahNumber = surahNumber,
        startAyah = startAyah,
        endAyah = endAyah,
        ayahCount = ayahCount,
        completedAt = completedAt,
    )

private fun QuranReadingLog.toEntity(): QuranReadingLogEntity =
    QuranReadingLogEntity(
        id = id,
        date = date,
        surahNumber = surahNumber,
        startAyah = startAyah,
        endAyah = endAyah,
        ayahCount = ayahCount,
        completedAt = completedAt,
    )

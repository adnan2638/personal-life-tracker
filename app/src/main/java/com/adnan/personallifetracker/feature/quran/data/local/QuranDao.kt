package com.adnan.personallifetracker.feature.quran.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
    @Query("SELECT * FROM quran_config WHERE id = 'default' LIMIT 1")
    fun observeConfig(): Flow<QuranConfigEntity?>

    @Query("SELECT * FROM quran_config WHERE id = 'default' LIMIT 1")
    suspend fun getConfig(): QuranConfigEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConfigIfAbsent(entity: QuranConfigEntity)

    @Query("SELECT * FROM quran_daily_completion ORDER BY date DESC, surahNumber ASC")
    fun observeAllCompletions(): Flow<List<QuranDailyCompletionEntity>>

    @Query("SELECT * FROM quran_daily_completion WHERE date = :date ORDER BY surahNumber ASC")
    fun observeCompletionsForDate(date: String): Flow<List<QuranDailyCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(entity: QuranDailyCompletionEntity)

    @Query("DELETE FROM quran_daily_completion WHERE date = :date AND surahNumber = :surahNumber")
    suspend fun deleteCompletion(date: String, surahNumber: Int)

    @Query("SELECT * FROM quran_reading_state WHERE id = 'default' LIMIT 1")
    fun observeReadingState(): Flow<QuranReadingStateEntity?>

    @Query("SELECT * FROM quran_reading_state WHERE id = 'default' LIMIT 1")
    suspend fun getReadingState(): QuranReadingStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingState(entity: QuranReadingStateEntity)

    @Query("SELECT * FROM quran_reading_log ORDER BY completedAt DESC")
    fun observeReadingLogs(): Flow<List<QuranReadingLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingLog(entity: QuranReadingLogEntity)
}

package com.adnan.personallifetracker.feature.quran.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "quran_config")
data class QuranConfigEntity(
    @PrimaryKey val id: String,
    val startDate: String,
    val createdAt: Long,
)

@Entity(
    tableName = "quran_daily_completion",
    primaryKeys = ["date", "surahNumber"],
    indices = [Index("date")],
)
data class QuranDailyCompletionEntity(
    val date: String,
    val surahNumber: Int,
    val completedAt: Long,
)

@Entity(tableName = "quran_reading_state")
data class QuranReadingStateEntity(
    @PrimaryKey val id: String,
    val startSurah: Int,
    val startAyah: Int,
    val dailyAyahTarget: Int,
    val currentSurah: Int,
    val currentAyah: Int,
    val totalAyahsRead: Int,
    val updatedAt: Long,
)

@Entity(
    tableName = "quran_reading_log",
    indices = [Index("date"), Index("surahNumber")],
)
data class QuranReadingLogEntity(
    @PrimaryKey val id: String,
    val date: String,
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int,
    val ayahCount: Int,
    val completedAt: Long,
)

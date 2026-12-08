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

package com.adnan.personallifetracker.feature.salah.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "salah_record",
    primaryKeys = ["date", "prayer"],
    indices = [Index("date")],
)
data class SalahRecordEntity(
    val date: String,
    val prayer: String,
    val completed: Boolean,
    val updatedAt: Long,
)

@Dao
interface SalahDao {
    @Query("SELECT * FROM salah_record WHERE date = :date")
    fun observeForDate(date: String): Flow<List<SalahRecordEntity>>

    @Query("SELECT * FROM salah_record WHERE date >= :startDate AND date <= :endDate ORDER BY date DESC")
    fun observeInRange(startDate: String, endDate: String): Flow<List<SalahRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SalahRecordEntity)
}

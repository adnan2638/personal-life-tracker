package com.adnan.personallifetracker.feature.tafsir.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tafsir_position")
data class TafsirPositionEntity(
    @PrimaryKey val id: String,
    val lastSurah: Int,
    val lastAyah: Int,
    val updatedAt: Long,
)

@Entity(
    tableName = "tafsir_entry",
    indices = [Index("date"), Index("surahNumber")],
)
data class TafsirEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val surahNumber: Int,
    val startAyah: Int,
    val endAyah: Int,
    val notes: String?,
    val completedAt: Long,
)

@Dao
interface TafsirDao {
    @Query("SELECT * FROM tafsir_position WHERE id = 'default' LIMIT 1")
    fun observePosition(): Flow<TafsirPositionEntity?>

    @Query("SELECT * FROM tafsir_position WHERE id = 'default' LIMIT 1")
    suspend fun getPosition(): TafsirPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(entity: TafsirPositionEntity)

    @Query("SELECT * FROM tafsir_entry ORDER BY completedAt DESC")
    fun observeEntries(): Flow<List<TafsirEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entity: TafsirEntryEntity)

    @Query("DELETE FROM tafsir_entry WHERE id = :id")
    suspend fun deleteEntry(id: String)
}

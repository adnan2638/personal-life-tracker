package com.adnan.personallifetracker.feature.habits.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao interface HabitDao {
 @Query("SELECT * FROM habit WHERE archivedAt IS NULL ORDER BY createdAt DESC") fun observeActive(): Flow<List<HabitEntity>>
 @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(habit: HabitEntity)
 @Update suspend fun update(habit: HabitEntity)
 @Query("UPDATE habit SET archivedAt=:at, updatedAt=:at WHERE id=:id") suspend fun archive(id:String,at:Long)
 @Query("SELECT * FROM habit_completion WHERE habitId=:id ORDER BY date DESC") fun observeHistory(id:String):Flow<List<HabitCompletionEntity>>
 @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun complete(value:HabitCompletionEntity):Long
 @Query("DELETE FROM habit_completion WHERE habitId=:id AND date=:date") suspend fun undo(id:String,date:String)
}

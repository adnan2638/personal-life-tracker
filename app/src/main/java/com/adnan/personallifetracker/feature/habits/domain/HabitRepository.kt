package com.adnan.personallifetracker.feature.habits.domain
import kotlinx.coroutines.flow.Flow
interface HabitRepository { fun observe():Flow<List<Habit>>; suspend fun find(id:String):Habit?; suspend fun save(h:Habit); suspend fun archive(id:String,at:Long); suspend fun complete(id:String,date:String,at:Long):Boolean; suspend fun undo(id:String,date:String) }

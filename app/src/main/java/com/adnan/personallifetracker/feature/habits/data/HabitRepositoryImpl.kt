package com.adnan.personallifetracker.feature.habits.data
import com.adnan.personallifetracker.feature.habits.data.local.*
import com.adnan.personallifetracker.feature.habits.domain.*
import kotlinx.coroutines.flow.*
class RoomHabitRepository(private val dao:HabitDao):HabitRepository{
 private fun HabitEntity.d()=Habit(id,name,notes,createdAt,updatedAt,archivedAt)
 override fun observe()=dao.observeActive().map{it.map(HabitEntity::d)}
 override suspend fun find(id:String)=dao.observeActive().first().firstOrNull{it.id==id}?.d()
 override suspend fun save(h:Habit){require(h.name.isNotBlank()){ "Habit name is required."}; val e=HabitEntity(h.id,h.name.trim(),h.notes,h.createdAt,h.updatedAt,h.archivedAt); if(find(h.id)==null) dao.insert(e) else dao.update(e)}
 override suspend fun archive(id:String,at:Long)=dao.archive(id,at)
 override suspend fun complete(id:String,date:String,at:Long):Boolean{requireNotNull(find(id)){"Habit is archived or missing."};return dao.complete(HabitCompletionEntity(id,date,at))!=-1L}
 override suspend fun undo(id:String,date:String)=dao.undo(id,date)
}

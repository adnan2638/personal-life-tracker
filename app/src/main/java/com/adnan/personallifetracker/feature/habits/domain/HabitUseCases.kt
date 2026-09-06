package com.adnan.personallifetracker.feature.habits.domain
import java.util.UUID
import kotlinx.coroutines.flow.Flow
class CreateHabit(private val r:HabitRepository){suspend operator fun invoke(name:String,notes:String?){val n=System.currentTimeMillis();r.save(Habit(UUID.randomUUID().toString(),name,notes,n,n,null))}}
class UpdateHabit(private val r:HabitRepository){suspend operator fun invoke(h:Habit,name:String,notes:String?){require(h.archivedAt==null);r.save(h.copy(name=name,notes=notes,updatedAt=System.currentTimeMillis()))}}
class ArchiveHabit(private val r:HabitRepository){suspend operator fun invoke(id:String)=r.archive(id,System.currentTimeMillis())}
class ObserveActiveHabits(private val r:HabitRepository){operator fun invoke():Flow<List<Habit>> = r.observe()}
class CompleteHabit(private val r:HabitRepository){suspend operator fun invoke(id:String,date:String=java.time.LocalDate.now().toString())=r.complete(id,date,System.currentTimeMillis())}
class UndoHabitCompletion(private val r:HabitRepository){suspend operator fun invoke(id:String,date:String=java.time.LocalDate.now().toString())=r.undo(id,date)}

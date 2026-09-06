package com.adnan.personallifetracker.feature.habits.presentation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.habits.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
data class HabitUiState(val habits:List<Habit> = emptyList(),val loading:Boolean=true,val error:String?=null)
@HiltViewModel class HabitViewModel @Inject constructor(r:HabitRepository):ViewModel(){private val c=CreateHabit(r);private val u=UpdateHabit(r);private val a=ArchiveHabit(r);private val done=CompleteHabit(r);private val undo=UndoHabitCompletion(r);private val e=MutableStateFlow<String?>(null);val state=combine(ObserveActiveHabits(r)(),e){h,x->HabitUiState(h,false,x)}.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),HabitUiState());fun create(n:String,notes:String?)=run{viewModelScope.launch{runCatching{c(n,notes)}.onFailure{e.value=it.message}}};fun complete(id:String)=viewModelScope.launch{runCatching{done(id)}.onFailure{e.value=it.message}};fun undo(id:String)=viewModelScope.launch{runCatching{undo(id)}.onFailure{e.value=it.message}};fun archive(id:String)=viewModelScope.launch{a(id)}}

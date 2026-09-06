package com.adnan.personallifetracker.feature.habits.presentation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.LocalDate
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun HabitsRoute(viewModel:HabitViewModel=hiltViewModel()){
 val state by viewModel.state.collectAsState(); val today=LocalDate.now().toString()
 Scaffold(topBar={TopAppBar(title={Text("Habits")})}){p->when{state.loading->Box(Modifier.fillMaxSize().padding(p),contentAlignment=androidx.compose.ui.Alignment.Center){CircularProgressIndicator()};state.habits.isEmpty()->Box(Modifier.fillMaxSize().padding(p),contentAlignment=androidx.compose.ui.Alignment.Center){Text("No active habits yet.")};else->LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){items(state.habits,key={it.id}){h->val complete=h.completions.contains(today);Card(Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(h.name,style=MaterialTheme.typography.titleMedium);Text("Streak: ${h.currentStreak}")};if(complete)OutlinedButton({viewModel.undo(h.id)}){Text("Undo")}else Button({viewModel.complete(h.id)}){Text("Complete")}}}}}}
 }
}

package com.adnan.personallifetracker.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.adnan.personallifetracker.feature.dashboard.presentation.DashboardRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitDetailsRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitFormRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitsRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TaskDetailsRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TaskFormRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TasksRoute

@Composable
fun PersonalLifeTrackerNavHost() {
    val navController = rememberNavController()
    NavHost(navController, startDestination = AppDestination.Dashboard.route) {
        composable(AppDestination.Dashboard.route) {
            DashboardRoute(
                onTasks = { navController.navigate(AppDestination.Tasks.route) },
                onHabits = { navController.navigate(AppDestination.Habits.route) },
            )
        }
        composable(AppDestination.Tasks.route) {
            TasksRoute(
                onAdd = { navController.navigate(AppDestination.AddTask.route) },
                onTask = { navController.navigate("tasks/$it") },
            )
        }
        composable(AppDestination.AddTask.route) {
            TaskFormRoute(
                taskId = null,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.TaskDetails.route) { entry ->
            val id = requireNotNull(entry.arguments?.getString("taskId"))
            TaskDetailsRoute(
                id = id,
                onEdit = { navController.navigate("tasks/$it/edit") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.EditTask.route) { entry ->
            val id = requireNotNull(entry.arguments?.getString("taskId"))
            TaskFormRoute(
                taskId = id,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.Habits.route) {
            HabitsRoute(
                onAdd = { navController.navigate(AppDestination.AddHabit.route) },
                onHabit = { navController.navigate("habits/$it") },
                onEdit = { navController.navigate("habits/$it/edit") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.HabitDetails.route) { entry ->
            val id = requireNotNull(entry.arguments?.getString("habitId"))
            HabitDetailsRoute(
                habitId = id,
                onEdit = { navController.navigate("habits/$it/edit") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.AddHabit.route) {
            HabitFormRoute(
                habitId = null,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppDestination.EditHabit.route) { entry ->
            val id = requireNotNull(entry.arguments?.getString("habitId"))
            HabitFormRoute(
                habitId = id,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
    }
}


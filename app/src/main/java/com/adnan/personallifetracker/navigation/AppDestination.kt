package com.adnan.personallifetracker.navigation

sealed interface AppDestination {
    val route: String
    data object Dashboard : AppDestination { override val route = "dashboard" }
    data object Tasks : AppDestination { override val route = "tasks" }
    data object AddTask : AppDestination { override val route = "tasks/add" }
    data object TaskDetails : AppDestination { override val route = "tasks/{taskId}" }
    data object EditTask : AppDestination { override val route = "tasks/{taskId}/edit" }
    data object Habits : AppDestination { override val route = "habits" }
    data object AddHabit : AppDestination { override val route = "habits/add" }
    data object HabitDetails : AppDestination { override val route = "habits/{habitId}" }
    data object EditHabit : AppDestination { override val route = "habits/{habitId}/edit" }
}

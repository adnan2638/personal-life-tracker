package com.adnan.personallifetracker.navigation

sealed interface AppDestination {
    val route: String

    // Five-tab shell destinations
    data object Today : AppDestination { override val route = "today" }
    data object Plan : AppDestination {
        override val route = "plan?date={date}"
        fun route(date: String? = null): String = if (date != null) "plan?date=$date" else "plan"
    }
    data object Track : AppDestination { override val route = "track" }
    data object Goals : AppDestination { override val route = "goals" }
    data object AddGoal : AppDestination { override val route = "goals/add" }
    data object GoalDetails : AppDestination { override val route = "goals/{goalId}" }
    data object EditGoal : AppDestination { override val route = "goals/{goalId}/edit" }
    data object Insights : AppDestination { override val route = "insights" }

    // Legacy & detail/form destinations
    data object Dashboard : AppDestination { override val route = "dashboard" }
    data object Tasks : AppDestination { override val route = "tasks" }
    data object AddTask : AppDestination {
        override val route = "tasks/add?date={date}&start={start}"
        fun route(date: String? = null, startTime: String? = null): String {
            val params = buildList {
                if (!date.isNullOrBlank()) add("date=$date")
                if (!startTime.isNullOrBlank()) add("start=$startTime")
            }
            return if (params.isEmpty()) "tasks/add" else "tasks/add?${params.joinToString("&")}"
        }
    }
    data object TaskDetails : AppDestination { override val route = "tasks/{taskId}" }
    data object EditTask : AppDestination { override val route = "tasks/{taskId}/edit" }
    data object Habits : AppDestination { override val route = "habits" }
    data object AddHabit : AppDestination { override val route = "habits/add" }
    data object HabitDetails : AppDestination { override val route = "habits/{habitId}" }
    data object EditHabit : AppDestination { override val route = "habits/{habitId}/edit" }

    // Track sub-modules
    data object Pomodoro : AppDestination { override val route = "track/pomodoro" }
    data object Wellbeing : AppDestination { override val route = "track/wellbeing" }
    data object Quran : AppDestination { override val route = "track/quran" }
    data object Salah : AppDestination { override val route = "track/salah" }
    data object PrayerTimes : AppDestination { override val route = "track/prayer-times" }
    data object Tafsir : AppDestination { override val route = "track/tafsir" }
    data object Study : AppDestination { override val route = "track/study" }
    data object Routines : AppDestination { override val route = "track/routines" }
    data object Performance : AppDestination { override val route = "track/performance" }

    // Settings, Data Safety & What's New destinations
    data object Settings : AppDestination { override val route = "settings" }
    data object PermissionSetup : AppDestination { override val route = "settings/permissions" }
    data object DataSafety : AppDestination { override val route = "settings/data-safety" }
    data object WhatsNew : AppDestination { override val route = "settings/whats-new" }
    data object Reminders : AppDestination { override val route = "settings/reminders" }
    data object AppUpdate : AppDestination { override val route = "settings/app-update" }

    // Deep Focus (personal experimental build only — routes registered only when the
    // PERSONAL_BUILD flag is on; see PersonalBuildFeatures).
    data object DeepFocus : AppDestination { override val route = "settings/deep-focus" }
    data object DeepFocusBlockedApps : AppDestination {
        override val route = "settings/deep-focus/blocked"
    }
    data object DeepFocusAllowedApps : AppDestination {
        override val route = "settings/deep-focus/allowed"
    }
}

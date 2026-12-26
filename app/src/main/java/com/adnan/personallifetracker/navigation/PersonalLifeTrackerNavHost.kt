package com.adnan.personallifetracker.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.adnan.personallifetracker.BuildConfig
import com.adnan.personallifetracker.feature.appupdate.presentation.AppUpdateLaunchDialog
import com.adnan.personallifetracker.feature.appupdate.presentation.AppUpdateRoute
import com.adnan.personallifetracker.feature.appupdate.presentation.AppUpdateViewModel
import com.adnan.personallifetracker.feature.dashboard.presentation.DashboardRoute
import com.adnan.personallifetracker.feature.deepfocus.domain.PersonalBuildFeatures
import com.adnan.personallifetracker.feature.deepfocus.presentation.DeepFocusAppPickerRoute
import com.adnan.personallifetracker.feature.deepfocus.presentation.DeepFocusPickerViewModel
import com.adnan.personallifetracker.feature.deepfocus.presentation.DeepFocusRoute
import com.adnan.personallifetracker.feature.goals.presentation.GoalDetailsRoute
import com.adnan.personallifetracker.feature.goals.presentation.GoalFormRoute
import com.adnan.personallifetracker.feature.goals.presentation.GoalsRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitDetailsRoute
import com.adnan.personallifetracker.feature.insights.presentation.InsightsRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitFormRoute
import com.adnan.personallifetracker.feature.habits.presentation.HabitsRoute
import com.adnan.personallifetracker.feature.performance.presentation.PerformanceRoute
import com.adnan.personallifetracker.feature.permissions.presentation.PermissionSetupRoute
import com.adnan.personallifetracker.feature.plan.presentation.PlanRoute
import com.adnan.personallifetracker.feature.pomodoro.presentation.PomodoroRoute
import com.adnan.personallifetracker.feature.prayertimes.presentation.PrayerTimesRoute
import com.adnan.personallifetracker.feature.routines.presentation.RoutineRoute
import com.adnan.personallifetracker.feature.salah.presentation.SalahRoute
import com.adnan.personallifetracker.feature.study.presentation.StudyRoute
import com.adnan.personallifetracker.feature.tafsir.presentation.TafsirRoute
import com.adnan.personallifetracker.feature.profile.presentation.ProfileOnboardingDialog
import com.adnan.personallifetracker.feature.profile.presentation.ProfileViewModel
import com.adnan.personallifetracker.feature.quran.presentation.DailySurahSettingsViewModel
import com.adnan.personallifetracker.feature.quran.presentation.QuranRoute
import com.adnan.personallifetracker.feature.quran.presentation.SurahOnboardingDialog
import com.adnan.personallifetracker.feature.reminders.presentation.ReminderCenterRoute
import com.adnan.personallifetracker.feature.settings.presentation.DataSafetyRoute
import com.adnan.personallifetracker.feature.settings.presentation.SettingsRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TaskDetailsRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TaskFormRoute
import com.adnan.personallifetracker.feature.tasks.presentation.TasksRoute
import com.adnan.personallifetracker.feature.today.presentation.TodayRoute
import com.adnan.personallifetracker.feature.wellbeing.presentation.WellbeingRoute
import com.adnan.personallifetracker.feature.whatsnew.presentation.WhatsNewDialog
import com.adnan.personallifetracker.feature.whatsnew.presentation.WhatsNewRoute
import com.adnan.personallifetracker.feature.whatsnew.presentation.WhatsNewViewModel

private enum class TopLevelTab(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector,
) {
    TODAY(AppDestination.Today, "Today", Icons.Default.Home),
    PLAN(AppDestination.Plan, "Plan", Icons.Default.DateRange),
    TRACK(AppDestination.Track, "Track", Icons.Default.CheckCircle),
    GOALS(AppDestination.Goals, "Goals", Icons.Default.Star),
    INSIGHTS(AppDestination.Insights, "Insights", Icons.Default.Info),
}

private val topLevelRoutes = TopLevelTab.entries.map { it.destination.route }.toSet()

@Composable
fun PersonalLifeTrackerNavHost(
    whatsNewViewModel: WhatsNewViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    dailySurahViewModel: DailySurahSettingsViewModel = hiltViewModel(),
    /** Route requested by a reminder notification tap (consumed once). */
    externalDeepLinkRoute: String? = null,
    onExternalDeepLinkHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.route in topLevelRoutes
    val whatsNewState by whatsNewViewModel.state.collectAsState()
    val appUpdateState by appUpdateViewModel.state.collectAsState()
    val dailySurahState by dailySurahViewModel.state.collectAsState()
    // Single source of truth for personal-build feature visibility (stable build: false).
    val deepFocusVisible = PersonalBuildFeatures.deepFocusVisible(BuildConfig.PERSONAL_BUILD)

    // At most one silent, non-blocking update check per process/day. It fails quietly; only the
    // manual "Check for updates" screen reports errors.
    LaunchedEffect(Unit) {
        appUpdateViewModel.runLaunchCheckOnce()
    }
    val profileState by profileViewModel.state.collectAsState()

    // A reminder notification tap opens the owning Task or Habit. Routes are validated against
    // the destination list so a malformed intent extra can never crash navigation.
    LaunchedEffect(externalDeepLinkRoute) {
        val route = externalDeepLinkRoute?.trim()?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        val isKnown = route == AppDestination.Reminders.route ||
            route == AppDestination.Pomodoro.route ||
            (deepFocusVisible && route == AppDestination.DeepFocus.route) ||
            route.startsWith("tasks/") ||
            route.startsWith("habits/")
        if (isKnown) {
            runCatching { navController.navigate(route) { launchSingleTop = true } }
        }
        onExternalDeepLinkHandled()
    }

    whatsNewState.releaseToShow?.let { releaseNote ->
        WhatsNewDialog(
            releaseNote = releaseNote,
            onDismiss = whatsNewViewModel::dismiss,
        )
    }

    appUpdateState.launchPromptRelease?.let { release ->
        AppUpdateLaunchDialog(
            release = release,
            onDownload = appUpdateViewModel::openDownloadFromLaunchPrompt,
            onDismiss = appUpdateViewModel::dismissLaunchPrompt,
        )
    }

    if (profileState.shouldShowOnboarding && whatsNewState.releaseToShow == null) {
        ProfileOnboardingDialog(
            error = profileState.error,
            onSaveName = { name ->
                // Marker first (before the name write): a process death between the two writes
                // still re-prompts the Daily 3 Surah Enable/Skip choice on the next launch
                // instead of misclassifying a new user as an existing one.
                dailySurahViewModel.markOnboardingPending()
                profileViewModel.saveName(name)
            },
        )
    }

    // New-user Enable / Skip choice for Daily 3 Surah, sequenced after profile onboarding.
    // Existing users never reach this state: their absent preference resolves to enabled.
    if (dailySurahState.isLoaded &&
        dailySurahState.isUndecided &&
        whatsNewState.releaseToShow == null &&
        !profileState.shouldShowOnboarding
    ) {
        SurahOnboardingDialog(
            onEnable = { dailySurahViewModel.setEnabled(true) },
            onSkip = { dailySurahViewModel.setEnabled(false) },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == tab.destination.route
                        } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                val targetRoute = if (tab == TopLevelTab.PLAN) {
                                    AppDestination.Plan.route()
                                } else {
                                    tab.destination.route
                                }
                                navController.navigate(targetRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Today.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            // ── Five-tab shell destinations ──────────────────────────────────
            composable(AppDestination.Today.route) {
                TodayRoute(
                    onTask = { navController.navigate("tasks/$it") },
                    onHabit = { navController.navigate("habits/$it") },
                    onSeeAll = { selectedDate ->
                        navController.navigate(AppDestination.Plan.route(selectedDate)) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                        }
                    },
                    onOpenPomodoro = { navController.navigate(AppDestination.Pomodoro.route) },
                    onOpenQuran = { navController.navigate(AppDestination.Quran.route) },
                    onOpenSalah = { navController.navigate(AppDestination.Salah.route) { launchSingleTop = true } },
                    onOpenStudy = { navController.navigate(AppDestination.Study.route) { launchSingleTop = true } },
                    onOpenDeepFocus = if (deepFocusVisible) {
                        { navController.navigate(AppDestination.DeepFocus.route) { launchSingleTop = true } }
                    } else {
                        null
                    },
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(
                route = AppDestination.Plan.route,
                arguments = listOf(
                    navArgument("date") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val selectedDate = entry.arguments?.getString("date")
                PlanRoute(
                    selectedDateArg = selectedDate,
                    onAddTask = { date, startTime ->
                        navController.navigate(AppDestination.AddTask.route(date, startTime))
                    },
                    onTaskClick = { navController.navigate("tasks/$it") },
                )
            }
            composable(AppDestination.Track.route) {
                TrackRoute(
                    onOpenHabits = { navController.navigate(AppDestination.Habits.route) },
                    onOpenSalah = { navController.navigate(AppDestination.Salah.route) },
                    onOpenPrayerTimes = { navController.navigate(AppDestination.PrayerTimes.route) },
                    onOpenQuran = { navController.navigate(AppDestination.Quran.route) },
                    onOpenTafsir = { navController.navigate(AppDestination.Tafsir.route) },
                    onOpenStudy = { navController.navigate(AppDestination.Study.route) },
                    onOpenRoutines = { navController.navigate(AppDestination.Routines.route) },
                    onOpenPomodoro = { navController.navigate(AppDestination.Pomodoro.route) },
                    onOpenWellbeing = { navController.navigate(AppDestination.Wellbeing.route) },
                    onOpenPerformance = { navController.navigate(AppDestination.Performance.route) },
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(AppDestination.Pomodoro.route) {
                PomodoroRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Wellbeing.route) {
                WellbeingRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Quran.route) {
                QuranRoute(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                )
            }
            // ── Track sub-modules (previously implemented but unreachable: their Track hub
            // rows had no registered destinations and the callbacks defaulted to no-ops) ──
            composable(AppDestination.Salah.route) {
                SalahRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.PrayerTimes.route) {
                PrayerTimesRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Tafsir.route) {
                TafsirRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Study.route) {
                StudyRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Routines.route) {
                RoutineRoute(onBack = { navController.popBackStack() })
            }
            composable(AppDestination.Performance.route) {
                PerformanceRoute(onBack = { navController.popBackStack() })
            }

            // ── Deep Focus (personal experimental build only) ────────────────
            if (deepFocusVisible) {
                composable(AppDestination.DeepFocus.route) {
                    DeepFocusRoute(
                        onBack = { navController.popBackStack() },
                        onOpenBlockedApps = {
                            navController.navigate(AppDestination.DeepFocusBlockedApps.route)
                        },
                        onOpenAllowedApps = {
                            navController.navigate(AppDestination.DeepFocusAllowedApps.route)
                        },
                    )
                }
                composable(AppDestination.DeepFocusBlockedApps.route) {
                    DeepFocusAppPickerRoute(
                        mode = DeepFocusPickerViewModel.Mode.BLOCKED,
                        title = "Blocked apps",
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(AppDestination.DeepFocusAllowedApps.route) {
                    DeepFocusAppPickerRoute(
                        mode = DeepFocusPickerViewModel.Mode.ALLOWED,
                        title = "Always allowed",
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            composable(AppDestination.Goals.route) {
                GoalsRoute(
                    onGoalClick = { navController.navigate("goals/$it") },
                    onCreate = { navController.navigate(AppDestination.AddGoal.route) },
                )
            }
            composable(AppDestination.Insights.route) {
                InsightsRoute()
            }

            // ── Goals detail/form destinations ───────────────────────────────
            composable(AppDestination.AddGoal.route) {
                GoalFormRoute(
                    goalId = null,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.GoalDetails.route) { entry ->
                val id = requireNotNull(entry.arguments?.getString("goalId"))
                GoalDetailsRoute(
                    goalId = id,
                    onEdit = { navController.navigate("goals/$it/edit") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.EditGoal.route) { entry ->
                val id = requireNotNull(entry.arguments?.getString("goalId"))
                GoalFormRoute(
                    goalId = id,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }

            // ── Legacy & deep detail/form destinations ───────────────────────
            composable(AppDestination.Dashboard.route) {
                DashboardRoute(
                    onToday = { navController.navigate(AppDestination.Today.route) },
                    onTasks = { navController.navigate(AppDestination.Tasks.route) },
                    onHabits = { navController.navigate(AppDestination.Habits.route) },
                )
            }
            composable(AppDestination.Tasks.route) {
                TasksRoute(
                    onAdd = { navController.navigate(AppDestination.AddTask.route()) },
                    onTask = { navController.navigate("tasks/$it") },
                )
            }
            composable(
                route = AppDestination.AddTask.route,
                arguments = listOf(
                    navArgument("date") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("start") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val initialDate = entry.arguments?.getString("date")
                val initialStart = entry.arguments?.getString("start")
                TaskFormRoute(
                    taskId = null,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    initialDate = initialDate,
                    initialStartTime = initialStart,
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

            // ── Settings, Data Safety & What's New destinations ──────────────
            composable(AppDestination.Settings.route) {
                SettingsRoute(
                    onOpenDataSafety = {
                        navController.navigate(AppDestination.DataSafety.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenWhatsNew = {
                        navController.navigate(AppDestination.WhatsNew.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenReminders = {
                        navController.navigate(AppDestination.Reminders.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenPermissionSetup = {
                        navController.navigate(AppDestination.PermissionSetup.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAppUpdate = {
                        navController.navigate(AppDestination.AppUpdate.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenDeepFocus = if (deepFocusVisible) {
                        {
                            navController.navigate(AppDestination.DeepFocus.route) {
                                launchSingleTop = true
                            }
                        }
                    } else {
                        null
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.DataSafety.route) {
                DataSafetyRoute(
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.WhatsNew.route) {
                WhatsNewRoute(
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.AppUpdate.route) {
                AppUpdateRoute(
                    onBack = { navController.popBackStack() },
                )
            }
            composable(AppDestination.Reminders.route) {
                ReminderCenterRoute(
                    onBack = { navController.popBackStack() },
                    onOpenTask = { taskId -> navController.navigate("tasks/$taskId") },
                    onOpenHabit = { habitId -> navController.navigate("habits/$habitId") },
                )
            }
            composable(AppDestination.PermissionSetup.route) {
                PermissionSetupRoute(onBack = { navController.popBackStack() })
            }
        }
    }
}

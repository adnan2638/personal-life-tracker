# Personal Life Tracker — Project Gap Register

Last updated: 2026-11-30 (after Batch 5)

This register records all known gaps, failing tests, partial implementations, missing edge-case/interaction handling, design inconsistencies, and deferred modules across the repository. Items are never marked `Resolved` without direct verification.

---

## 1. Known Bugs & Failing Tests

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-001 | `HabitUseCasesTest.streak_calculation_daily_and_weekly` fails at `HabitUseCasesTest.kt:212` | `feature/habits/domain` (`HabitUseCasesTest`) | `dailyHabit.streakDescription()` defaults to `LocalDate.now()` instead of passing `refDate`, causing a date-dependent `ComparisonFailure` (`"0 days"` vs `"3 days"`). | High | Open | Dedicated test-fix / stabilization pass |
| GAP-002 | Default `JAVA_HOME` (`C:\Users\ASUS\.jdks\jbr-21.0.11`) missing on dev machine; PyCharm JBR lacks `jlink.exe` | Build / Environment | Local builds currently require overriding `JAVA_HOME` per command to Temurin JDK 17 (`jdk-17.0.20.1+1`). | Medium | Open | Local dev environment setup |

---

## 2. Missing Error, Loading, Edge-Case & Interaction Handling

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-003 | `HabitViewModel.state.error` is not surfaced in `HabitsRoute` or `HabitDetailsRoute` | `feature/habits/presentation` (`HabitsScreen.kt`) | `HabitsRoute` and `HabitDetailsRoute` do not host a `SnackbarHost` or error banner to display repository/validation failures during complete, undo, or archive actions. | High | Open | Hardening / Habit UI polish |
| GAP-004 | No confirmation dialog before archiving a Task or Habit | `TasksScreens.kt` (`TaskDetailsRoute`), `HabitsScreen.kt` (`HabitDetailsRoute`, `HabitFormRoute`) | Tapping "Archive" immediately archives and pops back without confirmation or undo. | High | Open | Interaction & resilience pass |
| GAP-005 | No rapid-tap / in-flight action guard on completion, start, save, or archive buttons | `TodayScreen.kt`, `PlanScreen.kt`, `HabitsScreen.kt`, `TasksScreens.kt` | ViewModels launch coroutines on tap without disabling buttons or tracking in-flight IDs, risking duplicate/conflicting writes on rapid taps. | Medium | Open | Interaction & resilience pass |
| GAP-006 | Raw text input for dates and 24-hour times in Task & Habit forms | `TasksScreens.kt` (`TaskFormRoute`), `HabitsScreen.kt` (`HabitFormRoute`) | Date (`YYYY-MM-DD`) and time (`HH:mm`) are typed manually without Material 3 date/time pickers or inline field-level format validation before submit. | Medium | Open | Form UX & keyboard/validation pass |
| GAP-007 | Small-screen / 200% font-scaling layout resilience in `TodayHeader` and `HabitOverviewHero` | `TodayScreen.kt`, `HabitsScreen.kt` | Horizontal `Row` headers with `headlineMedium` + `64–68dp` progress rings have not been verified at 200% font scale or narrow (<360dp) viewports. | Medium | Open | Accessibility & responsive layout pass |
| GAP-008 | `PlanViewModel` selected date/month not persisted across process death | `feature/plan/presentation` (`PlanViewModel.kt`) | Uses `MutableStateFlow` without `SavedStateHandle`, so process death resets selection to `LocalDate.now()`. | Low | Open | State restoration polish |
| GAP-009 | Quick time-slot chips on Plan do not reflect occupied vs free hours or full-day timeline slots | `feature/plan/presentation` (`PlanScreen.kt`) | Shows 5 static quick slots (`09:00`–`20:00`) rather than dynamically highlighting free/occupied intervals. | Low | Open | Plan enhancement |

---

## 3. Design System & Reusable Component Gaps

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-010 | Shared Blueprint Section 8 UI components not extracted to `core/designsystem/component/` | `core/designsystem` | `CompletionCircleControl`, divided timeline rows, and standard loading/empty/error state containers are currently duplicated locally across `TodayScreen.kt`, `PlanScreen.kt`, and `HabitsScreen.kt`. | Medium | Open | Component extraction pass |
| GAP-011 | `TasksScreens.kt` (`TasksRoute`, `TaskDetailsRoute`, `TaskFormRoute`) and legacy `DashboardScreen.kt` still use pre-Blueprint stock Material 3 cards/layouts | `feature/tasks/presentation`, `feature/dashboard/presentation` | Not yet aligned to Calm Precision tokens, spacing, and divided list patterns. | Medium | Open | Task Details / Form polish batch |
| GAP-012 | `MainActivity.kt` does not enable edge-to-edge system bar styling matching `#FAF8F4` / `#121413` | `MainActivity.kt`, `res/values/themes.xml` | System status/navigation bars use default platform styling rather than themed edge-to-edge bars. | Low | Open | Theme / polish pass |

---

## 4. Navigation, Shell & Core Feature Gaps (Approved Blueprint Scope)

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-013 | Global "+" create sheet on Today and Plan (Blueprint Section 5, Refinement 2) | `navigation/`, `TodayScreen.kt`, `PlanScreen.kt` | Plan has a Task-only FAB; Today has no global create action yet. | Medium | Open | Post-Batch 5 / Shell completion |
| GAP-014 | Settings & Profile top-bar entry and Settings screen (Blueprint Section 5, Refinement 3 & Section 13) | `navigation/`, future `feature/settings` | No top-bar Settings/Profile icon or Settings screen (Theme override System/Light/Dark, Profile name, Data export/backup, Privacy) is implemented yet. | Medium | Open | Settings batch |
| GAP-015 | Goals tab (`GoalsRoute`) | `navigation/ShellTabScreens.kt`, future `feature/goals` | Currently an honest empty-state placeholder; goal creation, milestones, and linked progress tracking are not implemented. | High | Open | Goals batch |
| GAP-016 | Insights tab (`InsightsRoute`) | `navigation/ShellTabScreens.kt`, future `feature/insights` | Currently an honest empty-state placeholder; daily/weekly/monthly reports and task/habit analytics are not implemented. | High | Open | Insights batch (Batch 6+) |

---

## 5. Deferred Roadmap Modules & Platform Capabilities

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-017 | Recurring tasks and missed-task background evaluator | `feature/tasks`, Room schema | Explicitly deferred in `PROJECT_CONTEXT.md` and Blueprint phased roadmap; requires explicit schema/migration approval. | Medium | Deferred | Future Task phase |
| GAP-018 | Notifications, WorkManager, and AlarmManager scheduling (including Habit `reminderEnabled` execution) | `core/notifications`, `core/scheduling` | `Habit.reminderEnabled` is persisted, but no notification channels, workers, or alarms are implemented. | Medium | Deferred | Reminders / Notifications phase |
| GAP-019 | Islamic Life Management (calculated Salah times, Jama'ah tracking, Qur'an, Hadith) | Future `feature/islamic` | Deferred to Phase 2+ per Blueprint and batch instructions. | High | Deferred | Phase 2 (after core loop) |
| GAP-020 | Academic Management (courses, syllabus, study sessions, exams, assignments) | Future `feature/academic` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-021 | Learning & Skill Development (roadmaps, milestones, ML/programming sessions) | Future `feature/learning` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-022 | Fitness & Health (workout schedule, exercise/sleep logs) | Future `feature/fitness` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-023 | Focus & Digital Discipline (focus timer, `UsageStatsManager`, local `VpnService` blocker) | Future `feature/focus`, `feature/wellbeing` | Deferred per Blueprint phased roadmap; requires explicit permission & VPN approval. | Medium | Deferred | Future module phase |
| GAP-024 | Data export/import (JSON/CSV) and local backup/restore | Future `feature/settings` / `core/database` | Deferred; no backup/export UI or serializer exists yet. | Low | Deferred | Settings / Data phase |

---

## 6. Batch Verification Log

- **Batch 0:** Baseline inspected; `assembleDebug` passed; `testDebugUnitTest` ran `37` tests (`36` passed, `1` failed: `GAP-001`).
- **Batch 1:** Locked Design System (`Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`) + 5-tab `NavigationBar` shell implemented; `assembleDebug` passed.
- **Batch 2:** Shared derived schedule/completion layer (`DerivedScheduleModels.kt`, `ScheduleEvaluator.kt`, `ObserveDailyScheduleUseCase.kt`) + `ScheduleEvaluatorTest` implemented and passed; `assembleDebug` passed.
- **Batch 3:** `TodayViewModel` & `TodayScreen` integrated with `ObserveDailyScheduleUseCase`, hero task, chronological timeline, compact habits, and `See all` → `Plan` date argument; focused tests + `assembleDebug` passed.
- **Batch 4:** `PlanCalendar`, `PlanViewModel`, `PlanScreen`, `PlanCalendarTest`, and `TaskFormRoute` date/time prefill implemented; focused tests + `assembleDebug` passed.
- **Batch 5:** `HabitAnalytics`, `TrackRoute` editorial layout, `HabitsRoute` & `HabitDetailsRoute` Calm Precision redesign, and `HabitAnalyticsTest` implemented; focused tests + `assembleDebug` passed.

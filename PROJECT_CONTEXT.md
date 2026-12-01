# Personal Life Tracker — Project Context

## Product vision

Personal Life Tracker is an offline-first native Android application for helping its user build consistent habits, support academic progress, maintain a healthy routine, and stay accountable through measurable daily and weekly actions. It covers academic work, fitness, sleep/routine, Islamic practices, digital wellbeing, focus, rewards, accountability, and analytics over time.

The product is not a generic scorekeeper: analytics must represent actual measurable behavior, and user-reported religious activity is never inferred automatically.

## Current project status

Phase 1A (Task foundation), Phase 1B (Task UI), and the Habit vertical slice are complete and verified. The application includes Room-backed tasks, task categories, habits, and habit completion histories, exposed via unidirectional Flows to ViewModels and Compose Material 3 screens. The Dashboard provides a compact overview of today's tasks and habits with direct navigation entry points.

## Current MVP phase

**Phase 1B & Habit Vertical Slice — Complete**

Scope:
- Tasks: Room persistence, domain use cases, Task list, add/edit form, details, and lifecycle state management.
- Habits: Room persistence (version 2 schema with `habit` and `habit_completion`), Flow-based history and streak observation via `HabitWithCompletions`, habit list with complete/undo actions, and add/edit/archive flow.
- Navigation: Navigation Compose routes for Dashboard, Tasks, and Habits.
- Dashboard: Daily task summary (completed, unresolved, overdue, high priority, next deadline) and habit progress summary (completed count, total active, best streak).

## Approved tech stack

| Area | Choice |
| --- | --- |
| Platform / language | Native Android / Kotlin |
| UI | Jetpack Compose, Material 3 |
| Architecture | Feature-oriented packages; MVVM/Clean Architecture principles |
| Persistent data | Room (source of truth, version 2) |
| Preferences | DataStore |
| Dependency injection | Hilt |
| Async / state | Coroutines + Flow |
| Navigation | Navigation Compose |
| Background work | WorkManager |
| Precise schedules, when needed | AlarmManager |
| Notifications | Android notification system |
| Digital wellbeing, later | UsageStatsManager |
| Focus blocking, later | Local `VpnService` |
| Authentication / cloud backend | None for MVP |

## Architecture

Features follow this dependency path:

`Compose UI -> ViewModel -> use case/domain logic -> repository -> data source`

UI state is immutable. UI does not directly access Room DAOs or Android system APIs. The initial single `:app` module is organized by feature and shared core packages; extract Gradle modules only when a concrete architectural reason emerges.

### Long-term package/module direction

Potential future modules are `:app`, `:core:common`, `:core:database`, `:core:domain`, `:core:designsystem`, `:core:notifications`, `:core:scheduling`, and feature modules for dashboard, tasks, habits, academic, ML, fitness, sleep, Islamic, wellbeing, focus, rewards, analytics, and settings. These are direction only, not a mandate to create all modules now.

## Database architecture principles

- Room is the source of truth for persistent application data.
- Repositories mediate data access; DAOs remain in the data layer.
- Database schema versions and migrations are explicit and tested as schema changes are introduced.
- Historical records are append/preserve-oriented. Updating current goals or preferences must not rewrite previous records.
- Current schema is Version 3: contains `task`, `task_category`, `habit`, and `habit_completion`. Category references are enforced through a Room foreign key. Migrations 1->2 and 2->3 are explicit and tested.
- Task, category, and habit deletion is a soft archive operation. Archived records remain available for historical use.

### Task data model and rules

A task has a UUID-style ID, title, optional notes and category, date, optional start/deadline times, priority, optional estimated duration, status, optional completion timing/time, creation/update timestamps, and a soft-delete timestamp. Priority is one of `LOW`, `MEDIUM`, or `HIGH`, and defaults to `MEDIUM`. Supported statuses are `PLANNED`, `IN_PROGRESS`, `COMPLETED`, `PARTIAL`, and `MISSED`.

`completionTiming` is present only on `COMPLETED` tasks. Completing at or before a deadline is `ON_TIME`; completing after it is `LATE`. A task without a deadline never becomes missed automatically. The missed-task evaluator is intentionally deferred. `PARTIAL` is explicit and has no percentage/progress tracking.

A category has a UUID-style ID, name, creation/update timestamps, and archive timestamp. Active names are unique case-insensitively at the database level; archiving clears the internal uniqueness key without deleting the record.

### Habit data model and rules

A habit is a fixed-routine execution tracker with:
- `id`: UUID-style ID.
- `name`: non-blank habit title.
- `notes`: optional notes.
- `frequency`: `DAILY` or `WEEKLY`.
- `targetPerWeek`: integer between 1 and 7 (e.g. 4 for Workout, 7 for ML Learning or Qur'an Recitation).
- `expectedTime`: optional 24-hour local time representation (`HH:mm`, e.g. "18:00") rendered in 12-hour format for user-facing UI ("6:00 PM").
- `reminderEnabled`: reminder/check-in toggle, ready for future scheduling.
- `createdAt`, `updatedAt`, `archivedAt`: timestamps for creation, modification, and soft-delete archiving.
- `completions`: persisted completion dates (`YYYY-MM-DD`).
- Weekly progress calculates completions within the ISO week (Monday–Sunday) and compares against `targetPerWeek` without failing non-completion rest days.
- Streaks calculate consecutive days (daily habits) or consecutive target-achieved weeks (weekly habits).
- Archiving or editing a habit soft-updates records and preserves all historical completion dates.

## Navigation and Routes

The application uses Navigation Compose with the following destinations defined in `AppDestination`:
- `dashboard`: Compact overview of today's tasks and habits with navigation buttons.
- `today`: Unified daily execution view with today's tasks (start/complete) and active habits (complete/undo).
- `tasks`: Task list with sorting and filtering.
- `tasks/add`: Task creation form.
- `tasks/{taskId}`: Task details and lifecycle transitions.
- `tasks/{taskId}/edit`: Task edit form.
- `habits`: Active habits list prioritizing today's execution with complete/undo actions and streak tracking.
- `habits/add`: Habit creation form.
- `habits/{habitId}`: Habit details and historical completion log.
- `habits/{habitId}/edit`: Habit edit and archive form.

## Core business rules and architectural invariants

1. Core MVP functions work without internet.
2. Notifications are derived from application/database state, and delivery is never proof that an activity occurred.
3. Religious activities are recorded only through user action; they are never automatically inferred.
4. Financial penalties are records only and never cause automatic money transfers.
5. Do not use AccessibilityService as a general-purpose content blocker.
6. Future blocking uses local VPN architecture and must not collect browsing history.
7. Do not add authentication, cloud sync, advertisements, unnecessary analytics, or unnecessary permissions without approval.
8. Do not implement future features merely because this document describes them.

## Notification and permission strategy

Notification channels, scheduling abstractions, WorkManager, and AlarmManager are introduced only alongside a concrete feature. Exact alarms are reserved for precise user-facing schedules where appropriate. Phase 0 requests no notification, usage-access, VPN, or exact-alarm permissions.

## Roadmap

1. Phase 0: Android foundation and Dashboard shell (Completed).
2. Phase 1A: Task data/domain foundation (Completed).
3. Phase 1B: Task UI (Completed).
4. Habit vertical slice: Data, domain, UI, and dashboard integration (Completed).
5. Future approved feature areas: Academic, Machine Learning, Fitness, Sleep/Routine, Islamic/Salah, Digital Wellbeing, Focus Mode/Blocking, Rewards, Accountability/Penalties, Analytics, and Settings.

Feature order, schemas, and system permissions for subsequent phases require explicit instruction.

## Completed features

- Product README and Phase 0 project governance documentation.
- Phase 0 Android/Compose foundation and Dashboard shell.
- Phase 1A task/category Room schema, DAO, repository, domain use cases, validation, and unit-test source.
- Phase 1B Tasks list, add/edit form, details screen, category selection/creation, task lifecycle actions, navigation routes, and Dashboard entry point.
- Habit vertical slice: Room database version 2 (`habit` and `habit_completion`), migration 1->2, repository with reactive completion history mapping (`HabitWithCompletions`), streak calculation, domain use cases (`CreateHabit`, `UpdateHabit`, `ArchiveHabit`, `CompleteHabit`, `UndoHabitCompletion`, `ObserveActiveHabits`), `HabitViewModel`, `HabitsRoute`, `HabitFormRoute`, navigation routes (`habits`, `habits/add`, `habits/{habitId}/edit`), and compact Dashboard summary.
- Today vertical slice: Unified daily execution experience with `TodayRoute`, `TodayScreen`, `TodayViewModel`, `ObserveTodayTasksUseCase`, `TodayItem` union model, today's task execution actions (start/complete), active habit execution actions (complete/undo), empty and loading states, navigation route `today`, and Dashboard entry point.

## Deferred features

Recurring tasks, missed-task scheduling, task notifications; exams, courses, syllabus and study tracking; math practice; ML sessions/timer; fitness and sleep tracking; Salah, Jama'ah, Qur'an, Hadith, and other Islamic activities; digital wellbeing and UsageStatsManager; focus mode/VPN blocking; rewards; penalties; goal engine; analytics; backup/import; cloud sync.

## Known limitations

No missed-task evaluator, notifications, workers, alarms, runtime permissions, or external integrations are implemented. Core functionality remains strictly offline-first.

## Testing status

Task, Habit, and Today domains have comprehensive unit tests:
- `TaskUseCasesTest`: covers task validation, priority defaults, start/deadline validations, completion timing, partial status, category uniqueness, and archive preservation.
- `HabitUseCasesTest`: covers habit creation, blank-name rejection, completions, undo completion, duplicate completion prevention, archive behavior, persisted completion history mapping, and streak calculations.
- `TodayUseCasesTest`: covers today's task date filtering, empty state, active habit inclusion, task completion state reflection, and habit complete/undo state reflection.
- Verification passes with `testDebugUnitTest` and `assembleDebug`.

## Git workflow

Keep changes focused and Git history honest. Run relevant build/tests before reporting completion. Do not commit unless explicitly requested; when requested, make focused commits only after verification.

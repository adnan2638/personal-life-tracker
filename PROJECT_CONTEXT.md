# Personal Life Tracker — Project Context

## Product vision

Personal Life Tracker is an offline-first native Android application for helping its user build consistent habits, support academic progress, maintain a healthy routine, and stay accountable through measurable daily and weekly actions. It covers academic work, fitness, sleep/routine, Islamic practices, digital wellbeing, focus, rewards, accountability, and analytics over time.

The product is not a generic scorekeeper: analytics must represent actual measurable behavior, and user-reported religious activity is never inferred automatically.

## Current project status

Phase 1A (Task foundation), Phase 1B (Task UI), the Habit vertical slice, Today/Plan/Track/Insights tabs, Goals Management (Batch 7A), What's New + Data Safety (Batch 7B), the Reliable Reminder & Notification System (Batch 8), and the GitHub Releases Update Check (Batch 9) are implemented in source. The application includes Room-backed tasks, task categories, habits, habit completion histories, and goals (Room schema v5), reminder configuration, plus DataStore-backed release-note version tracking and offline local JSON backup/restore via Android's Storage Access Framework. Reminders use `AlarmManager` scheduling, two notification channels, boot/time-change receivers, and a `WorkManager` reconciliation worker. Note that Batches 7A, 7B, and 8 were authored in an environment without a JDK or Android SDK, so Gradle compilation and automated test execution remain pending on a configured machine.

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
| Persistent data | Room (source of truth, version 4) |
| Preferences | DataStore |
| Dependency injection | Hilt |
| Async / state | Coroutines + Flow |
| Navigation | Navigation Compose |
| Background work | WorkManager (reminder reconciliation, Batch 8) |
| Precise schedules, when needed | AlarmManager (task/habit reminders, Batch 8) |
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
- Current schema is Version 4: contains `task`, `task_category`, `habit`, `habit_completion`, and `goal`. Category references are enforced through a Room foreign key. Migrations 1->2, 2->3, and 3->4 are explicit; `exportSchema` is now `true` with `room.schemaLocation = app/schemas`, but no automated migration test exists yet (see GAP-031).
- Task, category, and habit deletion is a soft archive operation. Archived records remain available for historical use.
- Room schema v5 adds a standalone `reminder` table (one row per Task or Habit reminder, unique on `targetType` + `targetId`). Task and Habit rows are not altered by Batch 8.

### Task data model and rules

A task has a UUID-style ID, title, optional notes and category, date, optional start/deadline times, priority, optional estimated duration, status, optional completion timing/time, creation/update timestamps, and a soft-delete timestamp. Priority is one of `LOW`, `MEDIUM`, or `HIGH`, and defaults to `MEDIUM`. Supported statuses are `PLANNED`, `IN_PROGRESS`, `COMPLETED`, `PARTIAL`, and `MISSED`.

`completionTiming` is present only on `COMPLETED` tasks. Completing at or before a deadline is `ON_TIME`; completing after it is `LATE`. A task without a deadline never becomes missed automatically. The missed-task evaluator is intentionally deferred. `PARTIAL` is explicit and has no percentage/progress tracking.

A category has a UUID-style ID, name, creation/update timestamps, and archive timestamp. Active names are unique case-insensitively at the database level; archiving clears the internal uniqueness key without deleting the record.

### Goal data model and rules

A goal is a long-term, manually reported objective. Goals are deliberately **independent of Tasks and Habits**: there are no milestones and no task/habit links in this slice.

- `id`: UUID-style ID.
- `title`: non-blank goal title.
- `notes`: optional notes.
- `progress`: integer 0..100, set by the user. Progress is never inferred from other records.
- `status`: `ACTIVE`, `COMPLETED`, or `ARCHIVED`.
- `targetDate`: optional ISO-8601 local date (`YYYY-MM-DD`).
- `createdAt`, `updatedAt`, `completedAt`, `archivedAt`: timestamps for creation, modification, explicit completion, and soft archive.

Rules:
- Reaching 100% does **not** complete a goal; completion requires an explicit user action and is confirmed in the UI.
- Completing a goal records `completedAt` and forces `progress` to 100 so the stored record cannot contradict itself.
- Reopening a completed goal by reducing progress below 100 restores `ACTIVE` and clears `completedAt`.
- Archiving is a soft archive: the row is preserved with all progress and completion data and is excluded from the active and completed lists.
- Active goals with a past `targetDate` are flagged as overdue; completed and archived goals never are.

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
- `goals`: Goals tab — active goals plus a separate completed section; archived goals are excluded.
- `goals/add`: Goal creation form.
- `goals/{goalId}`: Goal details — progress slider, complete (with confirmation), archive.
- `goals/{goalId}/edit`: Goal edit form (descriptive fields only).
- `insights`: Daily and weekly consistency breakdown derived from recorded tasks and habits.
- `settings`: Settings index (reachable from the Today header and Track top bar) linking to Data Safety and What's New.
- `settings/data-safety`: Local Data & Safety screen showing on-device record counts, local-only storage guarantees, manual JSON backup export, and validated atomic restore with confirmation.
- `settings/whats-new`: Release notes archive for installed and prior app versions.
- `settings/app-update`: Manual "Check for updates" against the newest public GitHub release, with
  release notes, an optional launch prompt for any newer stable release, and browser-based
  download.
- `settings/reminders`: All task and habit reminders with delivery-permission state, per-reminder
  enable/disable and cancellation, and a manual "re-check reminders now" action.
- Notification taps deep-link to `tasks/{taskId}` or `habits/{habitId}`.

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

Notification channels, scheduling abstractions, WorkManager, and AlarmManager are introduced only alongside a concrete feature. Exact alarms are reserved for precise user-facing schedules where appropriate.

**Batch 8 implementation (approved by the reminders feature):**

- A reminder is user-controlled data: target type (Task or Habit), target id, enabled flag, local
  date, local time, and repeat rule (`ONCE` or `DAILY`). At most one reminder exists per target.
- Notifications represent stored reminder state only. Delivering a notification never records a
  task completion, habit completion, or any other activity; the user must still act in the app.
- Scheduling has exactly one authority: `ReconcileRemindersUseCase` derives the desired alarm set
  from Room and is invoked at app start, on every `reminder` table change, after a restore, on
  boot/package replacement/time or time-zone change, and every 12 hours from WorkManager. It is
  idempotent, so repeated invocation cannot duplicate alarms.
- Alarms use `setExactAndAllowWhileIdle` when exact alarms are permitted; otherwise they degrade
  to `setAndAllowWhileIdle` (possibly a few minutes late) rather than being dropped, and the UI
  states which mode is active.
- Reminders whose target is archived (or, for tasks, completed) are cancelled at reconciliation
  and reported as paused rather than silently firing.
- Permissions introduced: `POST_NOTIFICATIONS` (runtime, API 33+), `RECEIVE_BOOT_COMPLETED`,
  `SCHEDULE_EXACT_ALARM` (maxSdk 32), and `USE_EXACT_ALARM` (API 33+). No usage-access, VPN,
  storage, or network permissions were added.
- A stale alarm delivery (more than 24 h late, e.g. after the device was powered off) is dropped
  instead of misrepresenting when the reminder was due.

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
- Goals vertical slice (Batch 7A): Room `goal` table (schema v4, migration 3->4), `GoalRepository`, domain rules for manual 0-100% progress, explicit completion with confirmation, reopen-on-progress-drop, soft archive preserving all data, optional target date, `GoalsViewModel`, and `GoalsRoute`/`GoalDetailsRoute`/`GoalFormRoute`. Goals are independent of Tasks and Habits; milestones and task linking are not part of this slice.
- What's New & Data Safety (Batch 7B):
  - **What's New** (`feature/whatsnew`): `PackageManagerAppVersionProvider` (reads installed `PackageInfo` version with `BuildConfig` fallback), DataStore-backed `DataStoreWhatsNewPreferencesRepository` (`whats_new_last_seen_version`), `AppVersionComparator`, `ReleaseNotesCatalog` (factual release notes for `0.1.0` and `0.2.0`), `EvaluateWhatsNewOnLaunchUseCase` + `DismissWhatsNewUseCase` (silent baseline recording on first install, show-once modal on version upgrade, no repeat after dismissal), `WhatsNewDialog` in `PersonalLifeTrackerNavHost`, and `WhatsNewRoute` (`settings/whats-new`). App version bumped to `0.2.0` (`versionCode = 2`).
  - **Data Safety** (`feature/settings`): `SettingsRoute` (`settings`, reachable via Settings icon on `Today` and `Track`), `DataSafetyRoute` (`settings/data-safety`) explaining local-only storage (`allowBackup="false"`, zero network/server upload) with live local record counts, manual SAF `.json` backup export (`ExportBackupToDocumentUseCase`), strict zero-dependency JSON parser/encoder (`BackupJsonCodec`), pre-restore format/schema/FK/uniqueness/domain validator (`BackupValidator`), two-step explicit user confirmation (`PrepareBackupRestoreUseCase` -> `ConfirmBackupRestoreUseCase`), and single-transaction atomic Room replacement with automatic rollback on failure (`RoomDataSafetyRepository`).
- Reminder & Notification System (Batch 8):
  - **Domain/rules** (`core/domain/reminder`): `Reminder`, `ReminderTargetType`, `ReminderRepeat`,
    `ReminderRules` (next-occurrence computation in the device zone, staleness tolerance,
    post-delivery advancement, target eligibility), `ReminderNotificationText`, and
    `ReminderStatus` (armed/paused/blocked explanation).
  - **Persistence** (`feature/reminders/data`): Room v5 `reminder` table with a unique
    (`targetType`, `targetId`) index and explicit `Migration(4, 5)`; `RoomReminderRepository`;
    read-only `RoomReminderTargetRepository` projection; `LegacyHabitReminderBridge` (adoption-only
    compatibility for pre-existing `Habit.reminderEnabled` values).
  - **Use cases** (`feature/reminders/domain`): `SetReminderUseCase`, `SetReminderEnabledUseCase`,
    `DeleteReminderUseCase`, `ObserveReminderStatusUseCase`, `RecordReminderDeliveryUseCase`,
    `PruneOrphanedRemindersUseCase`, and `ReconcileRemindersUseCase` (single scheduling authority).
  - **Platform** (`core/scheduling`, `core/notifications`): `AndroidReminderAlarmScheduler`,
    `ReminderAlarmReceiver`, `ReminderRescheduleReceiver` (boot / package-replaced / time / zone),
    `ReminderReconcileWorker` (12 h WorkManager health check), `ReminderNotificationChannels`
    (separate task and habit channels), and `AndroidReminderNotifier`.
  - **UI** (`feature/reminders/presentation`): shared `ReminderSection` editor (date, time picker,
    once/daily, truthful permission banners) embedded in the Task and Habit forms,
    `ReminderStatusCard` on Task and Habit details, and `ReminderCenterRoute`
    (`settings/reminders`).
  - **Backup**: reminders are an optional additional section in the local JSON backup; restoring
    rebuilds alarms and existing v1 files without the section remain valid.
- Today vertical slice: Unified daily execution experience with `TodayRoute`, `TodayScreen`, `TodayViewModel`, `ObserveTodayTasksUseCase`, `TodayItem` union model, today's task execution actions (start/complete), active habit execution actions (complete/undo), empty and loading states, navigation route `today`, and Dashboard entry point.

## Deferred features

Recurring tasks, missed-task scheduling, task notifications; exams, courses, syllabus and study tracking; math practice; ML sessions/timer; fitness and sleep tracking; Salah, Jama'ah, Qur'an, Hadith, and other Islamic activities; digital wellbeing and UsageStatsManager; focus mode/VPN blocking; rewards; penalties; goal milestones and task/habit linking; CSV export, encrypted backup archives, and preferences backup; cloud sync.

## Known limitations

No missed-task evaluator, notifications, workers, alarms, runtime permissions, or external integrations are implemented. Core functionality remains strictly offline-first.

## Testing status

Task, Habit, and Today domains have comprehensive unit tests:
- `TaskUseCasesTest`: covers task validation, priority defaults, start/deadline validations, completion timing, partial status, category uniqueness, and archive preservation.
- `HabitUseCasesTest`: covers habit creation, blank-name rejection, completions, undo completion, duplicate completion prevention, archive behavior, persisted completion history mapping, and streak calculations.
- `TodayUseCasesTest`: covers today's task date filtering, empty state, active habit inclusion, task completion state reflection, and habit complete/undo state reflection.
- `GoalUseCasesTest`: 26 tests covering goal creation and validation, edit semantics, progress updates and clamping, 100%-does-not-auto-complete, explicit completion (`completedAt`), reopen-on-progress-drop, idempotent completion, soft archive preserving data, observation excluding archived goals, overdue rules, display split, and summary aggregation.
- `WhatsNewUseCasesTest`: 6 tests covering semantic version comparison, build/pre-release suffixes and invalid inputs, first-installation silent baseline recording, upgrade detection and single-show dismissal persistence, subsequent update re-triggering, and downgrade/uncatalogued version handling.
- `ReminderRulesTest`: 25 tests covering reminder id derivation, once/daily occurrence
  computation, disabled/future-start handling, eligibility for archived/completed targets, stale
  and early delivery rejection, post-delivery advancement, notification text/tap routes, status
  explanation, reminder creation/edit/disable/delete validation, idempotent reconciliation,
  cancellation for completed/archived targets, orphan pruning, and degraded-permission reporting.
- `DataSafetyBackupTest`: 11 tests covering full JSON round-trip across all 6 Room tables (including escaped characters and soft-archived rows), format ID / backup version / Room schema version validation, foreign-key and case-insensitive active category uniqueness validation, task/goal domain invariant checks, malformed JSON rejection, non-destructive `PrepareBackupRestoreUseCase` staging prior to confirmation, and atomic rollback preservation on restore failure.

**Verification caveat (Batches 7A & 7B):** both batches were authored in an environment without a JDK or Android SDK, so `testDebugUnitTest` and `assembleDebug` have **not** been executed against them. Earlier batches' claims above are historical records of runs made on the development machine. See `PROJECT_GAP_REGISTER.md` GAP-025 (and GAP-001) for pre-existing test issues that must be fixed in a stabilization pass before the full unit-test suite can pass cleanly.

## Git workflow

Keep changes focused and Git history honest. Run relevant build/tests before reporting completion. Do not commit unless explicitly requested; when requested, make focused commits only after verification.

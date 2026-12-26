# Personal Life Tracker — Project Gap Register

Last updated: 2026-12-02 (GAP fix batch on `arena/dab8cedb-personal-life-tracker`, continuing directly from the Batch 8 tip `4857b65`)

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
| GAP-003 | ~~`HabitViewModel.state.error` is not surfaced in `HabitsRoute` or `HabitDetailsRoute`~~ | `feature/habits/presentation` (`HabitsScreen.kt`) | **Fixed 2026-12-02 (GAP fix batch).** `HabitsRoute` and `HabitDetailsRoute` now host a `SnackbarHost`; a `LaunchedEffect(state.error)` shows repository/validation failures from complete, undo and archive actions as a snackbar and calls `clearError()`, mirroring the existing `GoalsRoute` pattern. | High | **Resolved (static review only)** | Code-review verified; `assembleDebug` not run (no JDK/Android SDK in sandbox) |
| GAP-004 | ~~No confirmation dialog before archiving a Task or Habit~~ | `TasksScreens.kt` (`TaskDetailsRoute`), `HabitsScreen.kt` (`HabitDetailsRoute`, `HabitFormRoute`) | **Fixed 2026-12-02 (GAP fix batch).** All three archive entry points now open a confirmation `AlertDialog` naming the record and stating its data is kept; the archive action and pop-back only run after explicit confirmation. Post-archive undo remains out of scope (no unarchive use case exists in the domain). | High | **Resolved (static review only)** | Code-review verified; `assembleDebug` not run (no JDK/Android SDK in sandbox) |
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
| GAP-012 | ~~`MainActivity.kt` does not enable edge-to-edge system bar styling matching `#FAF8F4` / `#121413`~~ | `MainActivity.kt`, `res/values*/themes.xml`, `res/values*/colors.xml` | **Fixed 2026-12-02 (GAP fix batch).** `MainActivity.applyThemedEdgeToEdge()` draws edge-to-edge (`WindowCompat.setDecorFitsSystemWindows(false)`) and paints both system bars with the locked background token via a new `@color/app_background` resource (`#FAF8F4` light / `#121413` night). The insets controller flips bar-icon appearance per night mode (activity recreation re-applies it), and the day/night themes set a matching `windowBackground` so the cold-start frame matches the Compose theme. | Low | **Resolved (static review only)** | Code-review verified; `assembleDebug` not run (no JDK/Android SDK in sandbox) |

---

## 4. Navigation, Shell & Core Feature Gaps (Approved Blueprint Scope)

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-013 | Global "+" create sheet on Today and Plan (Blueprint Section 5, Refinement 2) | `navigation/`, `TodayScreen.kt`, `PlanScreen.kt` | Plan has a Task-only FAB; Today has no global create action yet. | Medium | Open | Post-Batch 5 / Shell completion |
| GAP-014 | Settings & Profile top-bar entry and Settings screen (Blueprint Section 5, Refinement 3 & Section 13) | `navigation/`, `feature/settings` | **Partially addressed in Batch 7B.** Top-bar Settings entry on `Today` and `Track`, `SettingsRoute` (`settings`), `DataSafetyRoute` (`settings/data-safety` with local storage info + manual JSON backup/restore), and `WhatsNewRoute` (`settings/whats-new`) are now implemented. Remaining unbuilt Settings items: Theme override (System/Light/Dark) and Profile name customization; `Plan`/`Goals`/`Insights` do not have a Settings icon. | Medium | **Partially Open (static review only)** | Theme & Profile Settings pass |
| GAP-015 | Goals tab (`GoalsRoute`) | `feature/goals` | **Resolved in Batch 7A.** Goals are implemented as a full vertical slice: Room `goal` table (schema v4, migration 3->4), repository, use cases, `GoalsViewModel`, and `GoalsRoute`/`GoalDetailsRoute`/`GoalFormRoute`. Scope delivered: create, edit, details, manual 0-100% progress, explicit completion with confirmation, soft archive, optional target date. Milestones and task/habit linking were explicitly out of scope for 7A and remain unbuilt. | High | **Resolved (static review only)** | Verified by code review; `assembleDebug`/`testDebugUnitTest` NOT executed in the authoring environment (no JDK/Android SDK) |
| GAP-016 | ~~Insights tab (`InsightsRoute`)~~ | `feature/insights` | **Stale entry corrected on 2026-12-01.** The Insights tab is NOT a placeholder: `InsightsAnalytics`, `InsightsReport`, `ObserveInsightsUseCase`, `InsightsViewModel` and `InsightsScreen` (401 LOC) exist and are wired to `AppDestination.Insights`, with 8 dedicated unit tests. Remaining genuine gaps in this area are narrower: no monthly range, and the selected date is not saved across process death (same class of issue as GAP-008). | Low | **Corrected / Partially Open** | Monthly aggregation + state restoration |

---

## 5. Deferred Roadmap Modules & Platform Capabilities

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-017 | Recurring tasks and missed-task background evaluator | `feature/tasks`, Room schema | Explicitly deferred in `PROJECT_CONTEXT.md` and Blueprint phased roadmap; requires explicit schema/migration approval. | Medium | Deferred | Future Task phase |
| GAP-018 | Notifications, WorkManager, and AlarmManager scheduling (including Habit `reminderEnabled` execution) | `core/notifications`, `core/scheduling` | **Addressed in Batch 8.** Room v5 `reminder` table, `AlarmManager` exact/inexact scheduling, two notification channels, alarm/boot/time-change receivers, a 12-hour WorkManager reconciliation worker, permission UX, and reminder editing/cancellation are implemented. `Habit.reminderEnabled` now produces a real daily reminder (compatibility bridge) instead of an inert flag. Remaining deferred sub-items: snooze, notification action buttons that mutate records, and per-reminder sound/vibration. | Medium | **Partially Open (snooze/actions deferred)** | Follow-up reminders polish |
| GAP-019 | Islamic Life Management (calculated Salah times, Jama'ah tracking, Qur'an, Hadith) | Future `feature/islamic` | Deferred to Phase 2+ per Blueprint and batch instructions. | High | Deferred | Phase 2 (after core loop) |
| GAP-020 | Academic Management (courses, syllabus, study sessions, exams, assignments) | Future `feature/academic` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-021 | Learning & Skill Development (roadmaps, milestones, ML/programming sessions) | Future `feature/learning` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-022 | Fitness & Health (workout schedule, exercise/sleep logs) | Future `feature/fitness` | Deferred per Blueprint phased roadmap. | Medium | Deferred | Future module phase |
| GAP-023 | Focus & Digital Discipline (focus timer, `UsageStatsManager`, local `VpnService` blocker) | Future `feature/focus`, `feature/wellbeing` | Deferred per Blueprint phased roadmap; requires explicit permission & VPN approval. | Medium | Deferred | Future module phase |
| GAP-024 | Data export/import (JSON/CSV) and local backup/restore | `feature/settings`, `core/database` | **Partially addressed in Batch 7B.** Manual SAF JSON backup export and validated, explicitly confirmed atomic Room restore across all 5 persistent tables (`task_category`, `task`, `habit`, `habit_completion`, `goal`) are implemented in `feature/settings`. Remaining deferred capabilities: CSV export, passphrase-encrypted backup archives, and DataStore preferences inclusion in backups; full Gradle/device verification is also pending (authored in JDK-less sandbox). | Low | **Partially Open (static review only)** | Gradle/device verification + optional CSV/encryption |

---

## 5b. Newly Registered Gaps (found during the 2026-12-01 repository audit)

These were verified by reading the code during Batch 7A preparation. They are recorded here so they are not silently lost; none of them were fixed in 7A except where noted.

| ID | Gap / Requirement | Affected Screen / Module | Why Incomplete | Priority | Status | Dependency / Intended Phase |
| --- | --- | --- | --- | --- | --- | --- |
| GAP-025 | `TaskUseCasesTest.kt:49` passes `Int` literals to `TaskValidation.validateDetails(...)` which takes `Long?` parameters — this line cannot compile as written, so the `testDebugUnitTest` suite cannot currently build | `feature/tasks/domain` (`TaskUseCasesTest`) | Test-only defect; production signature is correct. Needs `21L, 20L` | High | Open | Test-fix / stabilization pass |
| GAP-026 | `WorkManager` (`work-runtime-ktx` 2.10.0) and `DataStore` are declared dependencies. Both are now used: `DataStore` in Batch 7B (`DataStoreWhatsNewPreferencesRepository`) and `WorkManager` in **Batch 8** (`ReminderReconcileWorker`). `androidx.lifecycle:lifecycle-runtime-compose` remains declared but unused (`collectAsStateWithLifecycle` appears 0 times, plain `collectAsState()` is used across routes) | `app/build.gradle.kts`, all ViewModel-consuming routes | `DataStore` addressed in 7B, `WorkManager` in Batch 8; the separate issue of non-lifecycle-aware state collection (`collectAsState()` instead of `collectAsStateWithLifecycle()`) remains open | Medium | **Partially Open (lifecycle pass pending)** | Lifecycle pass |
| GAP-027 | Legacy `dashboard` route is unreachable: `AppDestination.Dashboard` and its `composable(...)` entry exist, but no `navigate("dashboard")` call exists anywhere. `DashboardScreen.kt` (159 LOC) is dead code and injects two ViewModels directly into a route composable | `feature/dashboard/presentation`, `navigation/` | Superseded by the five-tab shell (`today` is the start destination); never removed | Low | Open | Shell cleanup |
| GAP-028 | ~~No launcher icon~~ | `app/src/main/res`, `AndroidManifest.xml` | **Fixed 2026-12-02 (GAP fix batch).** Added an adaptive launcher icon: `drawable/ic_launcher_background.xml` (brand teal `#0E7C74`) + `drawable/ic_launcher_foreground.xml` (cream completion-ring/check motif kept inside the 66dp adaptive safe zone), exposed as `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`; the manifest now declares `android:icon` and `android:roundIcon`. minSdk 26 means the anydpi-v26 adaptive resource is the only required configuration — no legacy density PNGs. | Medium | **Resolved (static review only)** | XML/vector resources review-verified; `assembleDebug` not run (no JDK/Android SDK in sandbox) |
| GAP-029 | `TaskValidation.validateCompletion` is production-dead code: only `TaskUseCasesTest` calls it. The invariant it encodes is enforced ad hoc inside `CompleteTaskUseCase`/`MarkTaskPartialUseCase`/`StartTaskUseCase` instead | `feature/tasks/domain` | Refactor left incomplete | Low | Open | Task domain cleanup |
| GAP-030 | ~~`gradlew` is committed without the execute bit (`-rw-r--r--`), so `./gradlew` fails until `chmod +x`~~ | repository root | **Fixed 2026-12-02 (GAP fix batch).** `gradlew` re-committed as mode `100755` (`git update-index --chmod=+x`), so `./gradlew` works without a local `chmod`. `gradlew.bat` intentionally stays non-executable. | Low | **Resolved (verified in git)** | `git ls-files -s gradlew` → `100755` |
| GAP-031 | No Room schema files were ever exported before 7A (`exportSchema = false`, no `schemas/` dir), and there is no migration test. The PROJECT_CONTEXT claim that "migrations 1->2 and 2->3 are explicit and tested" was therefore not backed by any artifact | `core/database`, `app/build.gradle.kts` | Schema export now enabled in **7A** (`exportSchema = true` + `room.schemaLocation`), but the `4.json` file is only produced by a real build — **not yet generated**, and no `MigrationTestHelper` test exists | Medium | Partially addressed in 7A | Next build run + migration-test pass |
| GAP-032 | `plans/presentation` `PlanScreen` hardcodes `quickTimeSlots` (restates GAP-009) and `TasksRoute.selectedDate` is a declared-but-unused parameter | `feature/plan`, `feature/tasks` | Dead parameter / static slot list | Low | Open | Plan + Task polish |
| GAP-033 | ~~`GoalDetailsRoute` (`GoalDetailsScreen.kt`) has no `SnackbarHost` to surface `GoalsViewModel.state.error` on failed progress/complete/archive operations, and only locks the progress slider rather than offering a reopen control once a goal is `COMPLETED`~~ | `feature/goals/presentation` (`GoalDetailsScreen.kt`) | **Fixed 2026-12-02 (GAP fix batch).** `GoalDetailsRoute` now hosts a `SnackbarHost` wired to `state.error` (same pattern as `GoalsRoute`). COMPLETED goals keep the progress slider unlocked: dragging below 100% reopens the goal through `GoalRules.applyProgress` (domain clears COMPLETED + `completedAt`) and is confirmed with a "Goal reopened" snackbar so the state change is never silent; per-status helper text replaces the generic lock message. ARCHIVED goals stay locked. | Medium | **Resolved (static review only)** | Code-review verified against the reopen semantics already covered by `GoalUseCasesTest`; `assembleDebug`/`testDebugUnitTest` not run (no JDK/Android SDK in sandbox) |
| GAP-038 | App update discovery/distribution was unspecified: there was no way to learn that a newer build had been published | `feature/appupdate`, `AndroidManifest.xml`, `SettingsScreens.kt` | **Addressed in Batch 9.** GitHub Releases update check: `GitHubReleaseSource` (public Releases API, drafts/prereleases ignored, APK asset preferred over release page), `GitHubReleaseJsonParser` (pure, unit-tested mapping with honest failure reasons), `AppUpdatePolicy`/`CheckForAppUpdateUseCase`/`EvaluateUpdatePromptOnLaunchUseCase` (strictly-newer comparison via the existing `AppVersionComparator`, at most one launch check per day, prompt for any newer stable release including a single step such as 0.3.0 → 0.4.0, per-release dismissal), `TrustedUpdateUrls` (HTTPS + this-repository allowlist; untrusted APK/release URLs are rejected and the canonical trusted release page is used instead), `ApkAssetSelector` (order-independent APK choice preferring the version-matching universal asset), `AppUpdateRoute` (`settings/app-update`) and `AppUpdateLaunchDialog`. Adds only the `INTERNET` permission, and the feature degrades honestly when GitHub is unreachable. Not a silent auto-updater: the user always confirms the browser download. | Medium | **Implemented (static review only)** | Gradle/device verification pending; release signing and a published `v*` release are prerequisites for a real end-to-end check |
| GAP-034 | Local JSON backups are unencrypted UTF-8 files and cover Room persistent tables only (excluding DataStore preferences such as `whats_new_last_seen_version`); restores from future higher Room schema versions (> v4) are rejected rather than forward-migrated | `feature/settings` (`BackupJsonCodec`, `BackupValidator`, `RoomDataSafetyRepository`) | Intentional scope boundary for Batch 7B offline data-safety foundation: avoids third-party crypto dependencies and refuses unverified schema versions safely | Low | Open | Future Settings / Backup enhancement |

---

## 6. Batch Verification Log

- **Batch 0:** Baseline inspected; `assembleDebug` passed; `testDebugUnitTest` ran `37` tests (`36` passed, `1` failed: `GAP-001`).
- **Batch 1:** Locked Design System (`Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`) + 5-tab `NavigationBar` shell implemented; `assembleDebug` passed.
- **Batch 2:** Shared derived schedule/completion layer (`DerivedScheduleModels.kt`, `ScheduleEvaluator.kt`, `ObserveDailyScheduleUseCase.kt`) + `ScheduleEvaluatorTest` implemented and passed; `assembleDebug` passed.
- **Batch 3:** `TodayViewModel` & `TodayScreen` integrated with `ObserveDailyScheduleUseCase`, hero task, chronological timeline, compact habits, and `See all` → `Plan` date argument; focused tests + `assembleDebug` passed.
- **Batch 4:** `PlanCalendar`, `PlanViewModel`, `PlanScreen`, `PlanCalendarTest`, and `TaskFormRoute` date/time prefill implemented; focused tests + `assembleDebug` passed.
- **Batch 5:** `HabitAnalytics`, `TrackRoute` editorial layout, `HabitsRoute` & `HabitDetailsRoute` Calm Precision redesign, and `HabitAnalyticsTest` implemented; focused tests + `assembleDebug` passed.
- **Batch 7A (Goals Management):** New `feature/goals` vertical slice — `Goal`/`GoalStatus`/commands, `GoalRepository` + `RoomGoalRepository`, `GoalRules` (progress/completion/reopen/overdue invariants), `GoalAnalytics`, seven use cases, `GoalDao`/`GoalEntity`, `GoalsModule`, `GoalsViewModel`, and `GoalsRoute`/`GoalDetailsRoute`/`GoalFormRoute`. Room bumped to **schema v4** with explicit `Migration(3, 4)` creating the standalone `goal` table plus `index_goal_status`/`index_goal_archivedAt`; `exportSchema` flipped to `true` with `room.schemaLocation = app/schemas`. `GoalUseCasesTest` adds **26** tests (create/edit/progress/clamp/complete/reopen/idempotent-complete/soft-archive/observe-filter/overdue/split/summary) using an in-memory fake, matching the existing test style.
  - **Verification status — static only.** The authoring environment has no JDK and no Android SDK, and outbound access to `deb.debian.org` is blocked, so no JDK/Android SDK could be installed and Gradle could never resolve `google()` artifacts regardless. `assembleDebug`, `testDebugUnitTest` and KSP schema generation were therefore **NOT executed**. What was checked instead: brace/paren balance on every touched file, full resolution of every `com.adnan.*` import against declarations in the source tree, presence of every referenced Goals type, and column-order/index-name equivalence between the `Migration(3, 4)` DDL and `GoalEntity`. The exported `app/schemas/4.json` does not exist yet and must be produced by the first real build.
  - **Not verified behaviourally:** Hilt graph validation, Compose compilation, and actual KSP/Room codegen for the new entity.
- **Batch 7B (What's New + Data Safety):**
  - **Part 1 — What's New (`feature/whatsnew`):** Added `AppVersionComparator`, `ReleaseNote` / `ReleaseNotesCatalog` (accurate notes for `0.1.0` and `0.2.0`), `InstalledAppVersionProvider` (`PackageManagerAppVersionProvider` reading Android `PackageInfo` with `BuildConfig` fallback), `WhatsNewPreferencesRepository` (`DataStoreWhatsNewPreferencesRepository` storing `whats_new_last_seen_version` in existing `PreferencesModule` DataStore), `EvaluateWhatsNewOnLaunchUseCase` + `DismissWhatsNewUseCase` (silent baseline recording on first install, show-once `WhatsNewDialog` modal on version upgrade, no repeat after dismissal), `WhatsNewViewModel`, and `WhatsNewRoute` (`settings/whats-new`). Bumped `versionCode = 2` and `versionName = "0.2.0"` in `app/build.gradle.kts`.
  - **Part 2 — Data Safety (`feature/settings`):** Added `SettingsRoute` (`settings`, linked from Settings icon in `Today` header and `Track` top bar) and `DataSafetyRoute` (`settings/data-safety`) presenting local-only storage guarantees (`allowBackup="false"`, zero network/cloud upload), live Room record counts across all 5 tables, manual SAF `.json` backup export (`ExportBackupToDocumentUseCase` + `ContentResolverBackupDocumentGateway`), zero-dependency strict JSON encoder/decoder (`BackupJsonCodec`), pre-restore validator (`BackupValidator`: format ID, backup version, Room schema v1..v4 compatibility, primary-key uniqueness, `task_category.activeName` uniqueness, `task.categoryId -> task_category.id` and `habit_completion.habitId -> habit.id` referential integrity, and task/habit/goal domain invariants), mandatory user confirmation dialog (`PrepareBackupRestoreUseCase` -> `ConfirmBackupRestoreUseCase`), and single-transaction atomic replacement (`RoomDataSafetyRepository.restoreSnapshotAtomically` via `database.withTransaction` deleting child tables before parent tables and inserting parent tables before child tables, with automatic SQLite rollback on any error). Added backup/count/delete-all queries to `TaskDao`, `TaskCategoryDao`, `HabitDao`, and `GoalDao` without altering Room schema v4.
  - **Tests added:** `WhatsNewUseCasesTest` (6 unit tests) and `DataSafetyBackupTest` (7 unit tests). Pre-existing `GAP-001` and `GAP-025` in unrelated test files were intentionally left untouched per scope rules.
  - **Verification status — static + SQLite transactional simulation only.** Like Batch 7A, this sandbox has no JDK (`java`/`javac`), no `kotlinc`, and no Android SDK, and `google()` Maven repositories are unreachable from the sandbox network allowlist, so `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` could **NOT** be executed. Verified instead: (1) delimiter/brace balance and resolution of every `com.adnan.*` import across all 106 Kotlin files in `app/src`; (2) Python `sqlite3` (v3.40.1, `PRAGMA foreign_keys = ON`) execution against the exact Room v4 DDL verifying child-first deletion, parent-first insertion, `activeName` uniqueness on active vs archived categories, and full transactional rollback preserving existing rows on simulated failure; (3) line-by-line inspection of all Batch 7A and 7B integration boundaries.

---

## 7. Batch 8 (Reliable Reminder & Notification System) — implementation record

| ID | Item | Status after Batch 8 |
| --- | --- | --- |
| GAP-018 | Notifications + AlarmManager + WorkManager scheduling | Implemented for tasks and habits (see `docs/BATCH_8_REMINDERS_AUDIT.md`). |
| GAP-026 | Unused `WorkManager` dependency | Resolved — `ReminderReconcileWorker` runs every 12 h. |
| GAP-031 | No exported Room schema for the current version | Room is now version **5**; `Migration(4, 5)` is explicit and its DDL mirrors `ReminderEntity`. `app/schemas/5.json` is still produced only by a real build. |
| GAP-035 | No migration test harness (`MigrationTestHelper`) exists, so migrations 1->5 are verified only by DDL review | Open — unchanged by Batch 8; still requires a configured Android toolchain. |
| GAP-036 | Reminder delivery is verified only by deterministic unit tests over `ReminderRules`/`ReconcileRemindersUseCase`; real-device doze, OEM battery-manager, and reboot behaviour is unverified | Open — requires instrumentation/device testing. |
| GAP-037 | `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` and `POST_NOTIFICATIONS` were added in Batch 8; the app degrades to inexact alarms and reports blocked notifications, but a per-OEM verification pass has not been done | Open — device verification pass. |

**Batch 8 verification status — static + logic-only.** This environment still has no JDK, no
`kotlinc`, and no Android SDK, and only `github.com`/Maven-registry hosts are reachable, so
`./gradlew testDebugUnitTest` and `./gradlew assembleDebug` could **not** be executed. What was
verified instead: (1) delimiter balance and resolution of every `com.adnan.*` import across all
Kotlin sources; (2) deterministic review of every Room and notification contract against the
Android APIs used; (3) the pure-domain reminder rules and reconciliation are covered by new unit
tests (`ReminderRulesTest`, 25 tests) plus 4 new backup tests, but those tests have **not** been
executed. See the audit document for the full reliability model.

---

## 8. GAP Fix Batch (2026-12-02) — GAP-003, GAP-004, GAP-012, GAP-028, GAP-030, GAP-033

Branch: `arena/dab8cedb-personal-life-tracker`, continuing directly from the Batch 8 tip
`4857b65` (`arena/298dfea9-personal-life-tracker`). Batch 8 content is untouched; this batch only
adds the six fixes below plus this record. `main` was not modified.

**Changes**

- **GAP-003** (`HabitsScreen.kt`): `HabitsRoute` and `HabitDetailsRoute` each host a
  `SnackbarHost`; a `LaunchedEffect(state.error)` shows the error via `showSnackbar(...)` and
  calls `viewModel.clearError()`. New imports: `AlertDialog`, `SnackbarHost`, `SnackbarHostState`
  (material3; the `AlertDialog` import is shared with the GAP-004 dialogs). `HabitFormRoute`
  already surfaced `state.error` inline and was left as-is.
- **GAP-004** (`HabitsScreen.kt`, `TasksScreens.kt`): confirmation `AlertDialog` before archive in
  `HabitDetailsRoute` (was `viewModel.archive(habit.id, onBack)` on first tap), `HabitFormRoute`
  (was `viewModel.archive(habitId, onDone)`), and `TaskDetailsRoute` (was
  `viewModel.archive(id, onBack)`). Dialogs name the record, state that its data is kept, and only
  archive on the confirm button; cancel/dismiss never archives. Matches the existing goal-archive
  confirmation style. These were the only three `viewModel.archive` call sites in presentation code
  (verified by grep).
- **GAP-012** (`MainActivity.kt`, `res/values/themes.xml`, new `res/values-night/themes.xml`, new
  `res/values/colors.xml`, new `res/values-night/colors.xml`): `applyThemedEdgeToEdge()` called
  from `onCreate` before `setContent`. Uses only stable APIs already on the classpath
  (`androidx.core` 1.15.0 + framework): `WindowCompat.setDecorFitsSystemWindows(window, false)`,
  `window.setStatusBarColor`/`setNavigationBarColor` painted from `@color/app_background`
  (`#FAF8F4` day / `#121413` night, mirroring `Color.kt` tokens), and
  `WindowInsetsControllerCompat.setAppearanceLightStatusBars`/`setAppearanceLightNavigationBars`
  driven by the current `UI_MODE_NIGHT` (night-mode change recreates the activity — no
  `configChanges` in the manifest — which re-applies the styling). Themes additionally set
  `windowBackground` to the same token so the cold-start frame matches.
- **GAP-028** (new `res/drawable/ic_launcher_background.xml`,
  new `res/drawable/ic_launcher_foreground.xml`, new `res/mipmap-anydpi-v26/ic_launcher.xml`,
  new `res/mipmap-anydpi-v26/ic_launcher_round.xml`, `AndroidManifest.xml`): adaptive icon with
  brand-teal background and a cream completion-ring/check foreground confined to the 66dp safe
  zone; manifest `<application>` now declares `android:icon="@mipmap/ic_launcher"` and
  `android:roundIcon="@mipmap/ic_launcher_round"`. minSdk 26 ⇒ the `anydpi-v26` adaptive resource
  is resolvable on every supported device; no PNG fallbacks needed.
- **GAP-030** (repository root): `gradlew` mode changed `100644` → `100755` via
  `git update-index --chmod=+x` (plus the worktree `chmod +x`).
- **GAP-033** (`GoalDetailsScreen.kt`): `GoalDetailsRoute` hosts a `SnackbarHost` with the
  `GoalsRoute` error pattern (`showSnackbar` + `clearError`). `GoalDetailsContent` unlocks the
  slider for COMPLETED goals (`editable = goal.status != GoalStatus.ARCHIVED`) with per-status
  helper text; committing a value below 100 on a completed goal reopens it via the existing
  `UpdateGoalProgress`/`GoalRules.applyProgress` domain path and shows a "Goal reopened" snackbar
  from `rememberCoroutineScope`. Completion-at-100 confirmation behavior is unchanged. New
  imports: `SnackbarHost`, `SnackbarHostState`, `rememberCoroutineScope`, `launch`.

**Verification status — static review only.** Same environment constraint as Batches 7A/7B/8: no
JDK, no `kotlinc`, no Android SDK, and `google()`/`services.gradle.org` are unreachable from this
sandbox, so `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` could **not** be executed.
Verified instead: (1) delimiter balance (string/comment-aware) on every touched Kotlin file; (2)
every new import resolves against a declared dependency or the framework
(`androidx.compose.material3`, `androidx.core.view`/`content`, `kotlinx.coroutines`,
`android.content.res`, `android.os`); (3) XML well-formedness of every touched/added resource and
the manifest, and existence of every manifest/theme reference (`@mipmap/ic_launcher`,
`@mipmap/ic_launcher_round`, `@color/app_background`, `@style/Theme.PersonalLifeTracker`); (4)
`gradlew` git mode `100755`; (5) grep audit that no other production archive call sites exist and
that no pre-existing behavior (reminder flows, deep links, dialogs) was altered. The pre-existing
GAP-001 and GAP-025 test defects were intentionally left untouched per the established scope rule.

## 9. Full Repair Pass (2026-12-26) — navigation restoration & Deep Focus enforcement

- **Unreachable implemented features restored.** Salah (`track/salah`), Prayer Times
  (`track/prayer-times`), Tafsir (`track/tafsir`), Study (`track/study`), Routines & Workouts
  (`track/routines`) and Performance (`track/performance`) were fully implemented (Room tables in
  schema v7, repositories, ViewModels, screens) but had **no `composable(...)` registration** in
  `PersonalLifeTrackerNavHost`, and the Track hub passed no callbacks for them (defaults were
  no-ops), so tapping those rows did nothing. Permission Setup (`settings/permissions`) had the
  same defect from Settings. All seven destinations are now registered and their entry points
  wired; Today also gained Salah/Study summary rows (real stored records only).
- **Today Deep Focus status bug.** `TodayViewModel` computed the Deep Focus summary but never
  copied `enabled/sessionEndAt/accessibilityEnabled/blockedCount` into `TodayUiState`, so the
  Home row permanently showed defaults. Fixed passthrough.
- **Deep Focus enforcement (on-device leaks).** Root causes addressed in
  `DeepFocusAccessibilityService`: (1) only `TYPE_WINDOW_STATE_CHANGED` was handled — Recents
  resumes and multi-window transitions missed; `TYPE_WINDOWS_CHANGED` is now also handled, while
  IME and `android` transition windows are ignored so they can never become the tracked
  foreground; (2) blocking depended solely on an async background activity start (delayed, and
  refused outright by some OEM builds) — a synchronous `TYPE_ACCESSIBILITY_OVERLAY` cover
  (`DeepFocusOverlayController`) now hides the blocked app immediately, with the block activity
  as primary surface and ticker retries if its launch is refused; (3) no re-check existed after
  the block surface vanished — a 1 s ticker re-evaluates the foreground package against cached
  config/session (also expiring sessions during the service lifetime); (4) per-event async
  DataStore reads could complete out of order — decisions now use collector-fed caches.
  `DeepFocusBlockActivity` no longer finishes on a transient null session emission (that
  exposed the blocked app); it finishes only at the known session end or when no session was
  ever seen. Back still goes Home; no early-end or settings exit exists on the block surface.
- **Deep Focus data integrity.** Picker toggles are now single-transaction DataStore edits
  (`toggleBlockedPackage`/`toggleAllowedPackage`) instead of read-then-write, so rapid taps
  cannot lose updates; the blocked/allowed mutual exclusion is enforced in the same transaction.
  This app's own package is stripped on every repository read/write/session snapshot. Stored
  selections for uninstalled apps are pruned on picker/ViewModel load (`DeepFocusAppCatalog.isInstalled`).
  Master-switch semantics are unchanged (switch gates new sessions; a running session always
  runs to its scheduled end — covered by existing policy tests).
- **Study Deep Focus link.** `StudyViewModel` read `_error` inside `combine` without including
  it as an input (failures never reached the UI) and could arm a linked session without the
  accessibility service; both fixed (error is now a combine input; linking re-checks the real
  service state at start time).
- **Known remaining gaps (unchanged by this pass):** local JSON backup/restore still covers only
  the original six tables (categories, tasks, habits, completions, goals, reminders); Pomodoro,
  Quran, Salah, Tafsir, Study and Routine records are not exported (restore never deletes those
  tables, so no on-device data is lost — GAP-024 remains open). Exam Countdown, Syllabus and
  Money Tracker do not exist in this codebase and were not invented. GAP-001/GAP-025 test defects
  predate this pass; CI baseline at `227dfcd` reported 219/219 unit tests passing.

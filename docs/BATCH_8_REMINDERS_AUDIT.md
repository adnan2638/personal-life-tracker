# Batch 8 — Reminder & Notification System: Pre-Implementation Audit

Repository: `adnan2638/personal-life-tracker`
Audited against: Batch 7B (`8fc0b3fdf272556c87d3b5e7b94dcad33234acdf`), Room schema v4.
Audit type: static source inspection (no JDK / Android SDK / Gradle in the authoring environment).

---

## 1. What already exists

| Area | Reality in the codebase |
| --- | --- |
| Habit reminder flag | `Habit.reminderEnabled: Boolean` (domain), `HabitEntity.reminderEnabled` (Room v3 column), carried through `CreateHabitCommand` / `UpdateHabitCommand`, `HabitMappers`, `HabitUseCases`, `HabitViewModel`, and `HabitFormRoute` (a `Switch` labelled "Reminder / Notify at expected time"). |
| Habit reminder time | `Habit.expectedTime: String?` storing 24-hour `HH:mm`, validated with `LocalTime.parse`, rendered with `formattedExpectedTime()` ("6:00 PM"). This is free text entry in the form, not a picker. |
| Task reminder support | **None.** `Task` / `TaskEntity` have no reminder fields; `TaskFormRoute` has no reminder UI. |
| Scheduling | **None.** No `AlarmManager`, no `WorkManager` usage, no receivers, no channels, no notification code anywhere in `app/src`. |
| Manifest | Only `MainActivity` + `Application`. No permissions, no `<receiver>` entries. |
| Backup | `BackupPayload` (v1) covers exactly 5 tables: `task_category`, `task`, `habit`, `habit_completion`, `goal`. `reminderEnabled` is serialized for habits. |
| Tests | `HabitUseCasesTest` asserts `reminderEnabled` round-trips through create/update/entity mapping. No scheduling, notification, or alarm tests exist. |
| Registered gap | `GAP-018` ("Notifications, WorkManager, and AlarmManager scheduling — `Habit.reminderEnabled` is persisted but no channels/workers/alarms") and `GAP-026` ("`WorkManager` is declared but unused"). |

## 2. What is missing

1. No persistence for a reminder's **date and time** (habits only had a "notify at expected time" toggle — no date, no absolute instant, no per-target record for tasks).
2. No notification channel, no notification builder, no small icon resource.
3. No `POST_NOTIFICATIONS` / `SCHEDULE_EXACT_ALARM` / `RECEIVE_BOOT_COMPLETED` declaration or runtime permission handling.
4. No alarm receiver, no boot/time-change receiver, no rescheduling path after reboot, app update, or force-stop.
5. No WorkManager job to reconcile alarms that the OS dropped (Android clears alarms on reboot; force-stop clears them permanently until the app is opened).
6. No cancellation path: archiving a habit or completing a task cannot stop an already-scheduled notification.
7. No UI to inspect, edit, or cancel a reminder after creation, and no visible state on Task/Habit details.
8. No deep link from a notification back to the relevant task/habit.

## 3. What is broken

`Habit.reminderEnabled` (and its form switch) is **inert**: it is persisted, backed up, and displayed, but nothing consumes it. A user who enables it receives nothing. This is the concrete "why notifications fail" answer: there is no consumer of the flag at all — no channel, no scheduler, no receiver, no permission request. `Habit.expectedTime` likewise has no delivery path.

## 4. What can be reused

- `Habit.reminderEnabled` / `expectedTime` as the **backward-compatible habit view** of a reminder (kept in sync, still valid in backup format v1).
- Room v4 + explicit migration pattern (`DatabaseModule.migration3To4`) for adding a v5 `reminder` table; `exportSchema = true` is already on.
- `BackupJsonCodec` / `BackupValidator` additive-section pattern (`optionalArray`) for including reminders without a format-version break.
- The `feature/…/{domain,data,di,presentation}` slice shape, `AppDestination`, `PersonalLifeTrackerNavHost`, and the Calm Precision design tokens (`AppSpacing`, `LocalSemanticColors`).
- `work-runtime-ktx` 2.10.0, already declared and unused — finally justified by a periodic reminder health check.
- The Hilt `SingletonComponent` modules (`DatabaseModule`, `PreferencesModule`) for the new scheduler/coordinator bindings.
- The dense, existing form style in `TasksScreens.kt` / `HabitsScreen.kt` for embedding a compact reminder editor.

## 5. What must change

1. **New `feature/reminders` slice** (domain/data/di/presentation) owning `Reminder(targetType, targetId, enabled, date, timeOfDay, repeatRule)`. Task and Habit domain models stay separate and untouched — a reminder references a target by type + id, it never merges the two models.
2. **Room v5** with a `reminder` table (unique index on `targetType + targetId`, so exactly one reminder per target) and an explicit `Migration(4, 5)`.
3. **`core/scheduling` + `core/notifications`**: `AlarmManager`-based exact scheduling with an inexact `setAndAllowWhileIdle` fallback when `SCHEDULE_EXACT_ALARM` is not granted; notification channel; alarm receiver; boot/time-zone/package-replaced receiver; WorkManager 12-hour reconciliation worker.
4. **Single scheduling authority**: a `ReminderSyncCoordinator` observes the `reminder` table and reconciles every alarm from database state (schedule / cancel / re-schedule). No second, parallel scheduling path is introduced — use cases only mutate Room.
5. **Permission UX**: notification permission request + "blocked" state, exact-alarm degraded-state hint, all surfaced in the reminder editor and a new `settings/reminders` status screen.
6. **UI**: reminder editor embedded in the Task and Habit forms; reminder state + cancel action on Task/Habit details; notification tap deep-links to the target.
7. **Cancellation semantics**: completing/archiving a task and archiving a habit cancel the reminder at the next reconciliation, driven by database state (never by a silent background side effect).
8. **Backup**: reminders added as an optional payload section so restore keeps reminder configuration and v1 files remain readable/rejectable only on genuine inconsistency.
9. **Docs/gap register**: `GAP-018`, `GAP-026`, and the release notes must be updated to reflect what is now real.

## 6. Reliability model (why notifications will fire)

| Failure mode | Mitigation implemented |
| --- | --- |
| App never scheduled anything | Reminder rows are reconciled at every app start and on every reminder-table change. |
| Notification permission not granted | Checked before every post; the UI reports the blocked state instead of failing silently. |
| Exact-alarm permission withheld (API 31+) | Falls back to `setAndAllowWhileIdle` (inexact, may be delayed) and the UI says so. |
| Device reboot (alarms cleared) | `RECEIVE_BOOT_COMPLETED` receiver reschedules all reminders. |
| App update / time zone / clock change | `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED` receiver reschedules; daily reminders are recomputed in the current zone. |
| Force-stop or OS-dropped alarm | Periodic WorkManager health check (12 h) re-reconciles. |
| Duplicate alarms after edits | Every alarm is keyed by a stable `PendingIntent` (one per reminder id), so scheduling is idempotent and cancels replace the previous alarm. |
| Time-zone / DST correctness | Occurrences are computed from local date + local time in the device zone at schedule time (`ZonedDateTime`), never from a frozen UTC constant for repeating reminders. |
| Reminder for a deleted/completed item still firing | Reconciliation cancels reminders whose target is archived, deleted, or completed. |
| Notification delivery mistaken for activity | Notifications are derived from stored reminder state and never write completion or activity records. |

## 7. Non-goals (explicitly out of scope for Batch 8)

Task/habit recurrence rules, snooze, notification actions that mutate domain state, sound/vibration per-reminder configuration, push notifications, cloud sync, Batch 8+ features, and any change to `main` or `sync-local-implementation`.

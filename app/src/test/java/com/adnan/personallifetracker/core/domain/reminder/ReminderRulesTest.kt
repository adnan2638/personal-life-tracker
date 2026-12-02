package com.adnan.personallifetracker.core.domain.reminder

import com.adnan.personallifetracker.feature.reminders.data.LegacyHabitReminderBridge
import com.adnan.personallifetracker.feature.reminders.domain.DeleteReminderUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.RecordReminderDeliveryUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderAlarmScheduler
import com.adnan.personallifetracker.feature.reminders.domain.ReminderNotifier
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetSnapshot
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderCommand
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderEnabledUseCase
import com.adnan.personallifetracker.feature.reminders.domain.SetReminderUseCase
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private val ZONE: ZoneId = ZoneId.of("Asia/Dhaka")

private fun atIso(iso: String): Long =
    ZonedDateTime.ofInstant(Instant.parse(iso), ZONE).toInstant().toEpochMilli()

/** Device-local wall clock in [ZONE], which is what the reminder UI actually stores. */
private fun atLocal(local: String): Long =
    ZonedDateTime.of(LocalDateTime.parse(local), ZONE).toInstant().toEpochMilli()

private class FakeReminderRepository : ReminderRepository {
    val rows = MutableStateFlow<Map<String, Reminder>>(emptyMap())
    var upsertCount = 0
        private set

    fun resetWriteCount() {
        upsertCount = 0
    }

    override fun observeAll(): Flow<List<Reminder>> =
        rows.map { it.values.sortedBy { r -> r.scheduledDate } }

    override fun observeForTarget(targetType: ReminderTargetType, targetId: String): Flow<Reminder?> =
        rows.map { it.values.firstOrNull { r -> r.targetType == targetType && r.targetId == targetId } }

    override suspend fun findForTarget(targetType: ReminderTargetType, targetId: String): Reminder? =
        rows.value.values.firstOrNull { it.targetType == targetType && it.targetId == targetId }

    override suspend fun findById(id: String): Reminder? = rows.value[id]

    override suspend fun getAllEnabled(): List<Reminder> = rows.value.values.filter { it.enabled }

    override suspend fun getAll(): List<Reminder> = rows.value.values.toList()

    override suspend fun upsert(reminder: Reminder) {
        upsertCount++
        rows.value = rows.value + (reminder.id to reminder)
    }

    override suspend fun upsertAll(reminders: List<Reminder>) {
        upsertCount += reminders.size
        rows.value = rows.value + reminders.associateBy { it.id }
    }

    override suspend fun deleteForTarget(targetType: ReminderTargetType, targetId: String) {
        rows.value = rows.value.filterValues {
            !(it.targetType == targetType && it.targetId == targetId)
        }
    }

    override suspend fun deleteById(id: String) {
        rows.value = rows.value - id
    }

    override suspend fun countAll(): Int = rows.value.size

    override suspend fun deleteAll() {
        rows.value = emptyMap()
    }
}

private class FakeTargetRepository : ReminderTargetRepository {
    val tasks = mutableMapOf<String, ReminderTargetSnapshot>()
    val habits = mutableMapOf<String, ReminderTargetSnapshot>()

    override suspend fun loadTaskTarget(targetId: String): ReminderTargetSnapshot? = tasks[targetId]

    override suspend fun loadHabitTarget(targetId: String): ReminderTargetSnapshot? = habits[targetId]

    override fun observeTargetChanges(): Flow<Unit> = emptyFlow()
}

private class FakeScheduler : ReminderAlarmScheduler {
    val scheduled = mutableMapOf<String, Long>()
    val cancelled = mutableSetOf<String>()
    var exactAllowed = true

    override fun schedule(reminder: Reminder, triggerAtMillis: Long) {
        scheduled[reminder.id] = triggerAtMillis
        cancelled.remove(reminder.id)
    }

    override fun cancel(reminderId: String) {
        scheduled.remove(reminderId)
        cancelled.add(reminderId)
    }

    override fun canScheduleExactAlarms(): Boolean = exactAllowed
}

private class FakeNotifier : ReminderNotifier {
    val shown = mutableListOf<ReminderNotificationContent>()
    var allowed = true

    override fun areNotificationsAllowed(): Boolean = allowed

    override fun show(reminder: Reminder, content: ReminderNotificationContent) {
        shown.add(content)
    }
}

class ReminderRulesTest {

    private fun reminder(
        date: String = "2026-12-01",
        time: String = "09:30",
        repeat: ReminderRepeat = ReminderRepeat.ONCE,
        enabled: Boolean = true,
        type: ReminderTargetType = ReminderTargetType.TASK,
    ) = Reminder(
        id = Reminder.idFor(type, "target-1"),
        targetType = type,
        targetId = "target-1",
        enabled = enabled,
        scheduledDate = LocalDate.parse(date),
        scheduledTime = LocalTime.parse(time),
        repeat = repeat,
        createdAt = 0L,
        updatedAt = 0L,
    )

    @Test
    fun reminder_id_is_derived_per_target_and_unique_per_type() {
        assertEquals("task:1", Reminder.idFor(ReminderTargetType.TASK, "1"))
        assertTrue(Reminder.idFor(ReminderTargetType.TASK, "1") != Reminder.idFor(ReminderTargetType.HABIT, "1"))
    }

    @Test
    fun one_time_reminder_returns_future_instant_only() {
        val r = reminder(date = "2026-12-01", time = "09:30")
        val before = atLocal("2026-12-01T08:00:00")
        val after = atLocal("2026-12-01T10:00:00")

        assertNotNull(ReminderRules.nextTriggerAt(r, before, ZONE))
        assertNull(ReminderRules.nextTriggerAt(r, after, ZONE))
    }

    @Test
    fun disabled_reminder_has_no_next_trigger() {
        val r = reminder(enabled = false)
        assertNull(ReminderRules.nextTriggerAt(r, atIso("2026-12-01T00:00:00Z"), ZONE))
    }

    @Test
    fun daily_reminder_rolls_to_next_day_after_time_passed() {
        val r = reminder(date = "2026-12-01", time = "09:30", repeat = ReminderRepeat.DAILY)
        val now = atIso("2026-12-01T10:00:00Z")

        val next = ReminderRules.nextTriggerAt(r, now, ZONE)
        assertNotNull(next)
        val nextLocal = Instant.ofEpochMilli(next!!).atZone(ZONE)
        assertEquals(LocalDate.parse("2026-12-02"), nextLocal.toLocalDate())
        assertEquals(LocalTime.parse("09:30"), nextLocal.toLocalTime())
    }

    @Test
    fun daily_reminder_respects_future_start_date() {
        val r = reminder(date = "2026-12-05", time = "07:00", repeat = ReminderRepeat.DAILY)
        val now = atIso("2026-12-01T00:00:00Z")
        val next = Instant.ofEpochMilli(ReminderRules.nextTriggerAt(r, now, ZONE)!!).atZone(ZONE)
        assertEquals(LocalDate.parse("2026-12-05"), next.toLocalDate())
    }

    @Test
    fun eligibility_never_notifies_for_archived_or_completed_items() {
        assertTrue(ReminderRules.isTargetEligible(ReminderTargetType.TASK, false, false))
        assertFalse(ReminderRules.isTargetEligible(ReminderTargetType.TASK, true, false))
        assertFalse(ReminderRules.isTargetEligible(ReminderTargetType.TASK, false, true))
        assertTrue(ReminderRules.isTargetEligible(ReminderTargetType.HABIT, false, true))
        assertFalse(ReminderRules.isTargetEligible(ReminderTargetType.HABIT, true, false))
    }

    @Test
    fun stale_delivery_is_rejected_but_recent_delivery_is_accepted() {
        val r = reminder(date = "2026-12-01", time = "09:30")
        val onTime = atIso("2026-12-01T09:30:05Z")
        val threeDaysLate = atIso("2026-12-04T09:30:05Z")

        assertTrue(ReminderRules.shouldDeliver(r, onTime, ZONE))
        assertFalse(ReminderRules.shouldDeliver(r, threeDaysLate, ZONE))
    }

    @Test
    fun delivery_before_the_scheduled_instant_is_rejected() {
        val r = reminder(date = "2026-12-01", time = "09:30")
        assertFalse(ReminderRules.shouldDeliver(r, atLocal("2026-12-01T08:00:00"), ZONE))
    }

    @Test
    fun one_time_reminder_is_retired_after_firing() {
        val r = reminder(date = "2026-12-01", time = "09:30")
        val after = ReminderRules.advanceAfterFiring(r, atIso("2026-12-01T09:30:01Z"), ZONE)
        assertFalse(after.enabled)
        assertNotNull(after.lastFiredAt)
        assertNull(ReminderRules.nextTriggerAt(after, atIso("2026-12-01T09:31:00Z"), ZONE))
    }

    @Test
    fun daily_reminder_advances_one_day_after_firing() {
        val r = reminder(date = "2026-12-01", time = "09:30", repeat = ReminderRepeat.DAILY)
        val firedAt = atIso("2026-12-01T09:30:01Z")
        val after = ReminderRules.advanceAfterFiring(r, firedAt, ZONE)

        assertTrue(after.enabled)
        assertEquals(LocalDate.parse("2026-12-02"), after.scheduledDate)
        val next = Instant.ofEpochMilli(ReminderRules.nextTriggerAt(after, firedAt, ZONE)!!).atZone(ZONE)
        assertEquals(LocalDate.parse("2026-12-02"), next.toLocalDate())
    }

    @Test
    fun notification_text_uses_target_title_and_stays_per_type() {
        val taskContent = ReminderNotificationText.forTarget(
            targetType = ReminderTargetType.TASK,
            targetId = "t1",
            targetTitle = "  Revise linear algebra ",
        )
        val habitContent = ReminderNotificationText.forTarget(
            targetType = ReminderTargetType.HABIT,
            targetId = "h1",
            targetTitle = "Workout",
            targetDetail = "Scheduled for 6:00 PM.",
        )

        assertEquals("Task reminder", taskContent.title)
        assertTrue(taskContent.body.contains("Revise linear algebra"))
        assertFalse(taskContent.body.contains("  "))
        assertEquals("h1", habitContent.targetId)
        assertEquals(ReminderNotificationTarget(ReminderTargetType.HABIT, "h1").route, "habits/h1")
        assertEquals(ReminderNotificationTarget(ReminderTargetType.TASK, "t1").route, "tasks/t1")
    }

    @Test
    fun status_reports_why_a_reminder_will_not_fire() {
        val armed = ReminderStatus(
            targetType = ReminderTargetType.TASK,
            targetId = "t1",
            hasReminder = true,
            enabled = true,
            nextTriggerAtMillis = 1000L,
            notificationsAllowed = true,
            exactAlarmsAllowed = true,
        )
        assertTrue(armed.isArmed)

        assertFalse(armed.copy(notificationsAllowed = false).isArmed)
        assertFalse(armed.copy(targetEligible = false).isArmed)
        assertFalse(armed.copy(enabled = false).isArmed)
        assertEquals("No reminder set", armed.copy(hasReminder = false).summaryLabel)
    }

    @Test
    fun request_codes_are_stable_positive_and_distinct_per_reminder() {
        val first = ReminderRequestCodes.forReminder("task:abc-123")
        val same = ReminderRequestCodes.forReminder("task:abc-123")
        val other = ReminderRequestCodes.forReminder("habit:abc-123")

        assertEquals(first, same)
        assertTrue(first >= 0)
        assertTrue(other >= 0)
        assertTrue(first != other)
    }

    @Test
    fun daily_trigger_is_computed_in_the_devices_current_zone() {
        val newYork = ZoneId.of("America/New_York")
        val r = reminder(date = "2026-03-08", time = "09:30", repeat = ReminderRepeat.DAILY)
        val now = ZonedDateTime.of(
            LocalDate.parse("2026-03-08"),
            LocalTime.parse("08:00"),
            newYork,
        ).toInstant().toEpochMilli()

        val next = Instant.ofEpochMilli(ReminderRules.nextTriggerAt(r, now, newYork)!!)
            .atZone(newYork)

        assertEquals(LocalDate.parse("2026-03-08"), next.toLocalDate())
        assertEquals(LocalTime.parse("09:30"), next.toLocalTime())
    }

    @Test
    fun one_time_trigger_uses_the_stored_wall_clock_in_the_given_zone() {
        val dhaka = ZoneId.of("Asia/Dhaka")
        val r = reminder(date = "2026-12-01", time = "09:30")
        val expected = ZonedDateTime.of(
            LocalDate.parse("2026-12-01"),
            LocalTime.parse("09:30"),
            dhaka,
        ).toInstant().toEpochMilli()

        assertEquals(expected, r.triggerAt(dhaka))
    }
}

class ReminderUseCasesTest {

    private val repository = FakeReminderRepository()
    private val targets = FakeTargetRepository()
    private val scheduler = FakeScheduler()
    private val notifier = FakeNotifier()

    private fun seedTask(id: String = "task-1", archived: Boolean = false, completed: Boolean = false) {
        targets.tasks[id] = ReminderTargetSnapshot(
            targetType = ReminderTargetType.TASK,
            targetId = id,
            title = "Revise chapter 3",
            detail = "Focus on eigenvalues",
            archived = archived,
            completed = completed,
        )
    }

    @Test
    fun creates_a_reminder_for_an_existing_task() = runTest {
        seedTask()
        // 02:00 in Asia/Dhaka, well before the 09:30 reminder.
        val now = atIso("2026-11-30T20:00:00Z")
        val reminder = SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(
                targetType = ReminderTargetType.TASK,
                targetId = "task-1",
                scheduledDate = LocalDate.parse("2026-12-01"),
                scheduledTime = LocalTime.parse("09:30"),
                repeat = ReminderRepeat.ONCE,
            ),
        )

        assertEquals("task:task-1", reminder.id)
        assertTrue(reminder.enabled)
        assertEquals(1, repository.rows.value.size)
    }

    @Test
    fun rejects_a_reminder_for_a_missing_target() = runTest {
        try {
            SetReminderUseCase(repository, targets, zoneId = { ZONE })(
                SetReminderCommand(
                    targetType = ReminderTargetType.HABIT,
                    targetId = "missing",
                    scheduledDate = LocalDate.parse("2026-12-01"),
                    scheduledTime = LocalTime.parse("09:30"),
                    repeat = ReminderRepeat.DAILY,
                ),
            )
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            assertEquals(0, repository.rows.value.size)
        }
    }

    @Test
    fun rejects_a_one_time_reminder_in_the_past() = runTest {
        seedTask()
        val now = atIso("2026-12-01T12:00:00Z")
        try {
            SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
                SetReminderCommand(
                    targetType = ReminderTargetType.TASK,
                    targetId = "task-1",
                    scheduledDate = LocalDate.parse("2026-12-01"),
                    scheduledTime = LocalTime.parse("09:30"),
                    repeat = ReminderRepeat.ONCE,
                ),
            )
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            assertEquals(0, repository.rows.value.size)
        }
    }

    @Test
    fun editing_a_reminder_preserves_creation_time_and_target() = runTest {
        seedTask()
        val first = SetReminderUseCase(repository, targets, now = { 1000L }, zoneId = { ZONE })(
            SetReminderCommand(
                ReminderTargetType.TASK, "task-1",
                LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY,
            ),
        )
        val edited = SetReminderUseCase(repository, targets, now = { 5000L }, zoneId = { ZONE })(
            SetReminderCommand(
                ReminderTargetType.TASK, "task-1",
                LocalDate.parse("2026-12-03"), LocalTime.parse("18:00"), ReminderRepeat.ONCE,
            ),
        )

        assertEquals(first.id, edited.id)
        assertEquals(1000L, edited.createdAt)
        assertEquals(5000L, edited.updatedAt)
        assertEquals(LocalTime.parse("18:00"), edited.scheduledTime)
        assertEquals(1, repository.rows.value.size)
    }

    @Test
    fun disable_keeps_the_configured_time() = runTest {
        seedTask()
        SetReminderUseCase(repository, targets, now = { 1000L }, zoneId = { ZONE })(
            SetReminderCommand(
                ReminderTargetType.TASK, "task-1",
                LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY,
            ),
        )
        val disabled = SetReminderEnabledUseCase(repository, now = { 2000L })(
            ReminderTargetType.TASK, "task-1", false,
        )

        assertNotNull(disabled)
        assertFalse(disabled!!.enabled)
        assertEquals(LocalTime.parse("09:30"), disabled.scheduledTime)
    }

    @Test
    fun deletion_removes_the_reminder_for_that_target_only() = runTest {
        seedTask("task-1")
        seedTask("task-2")
        val set = SetReminderUseCase(repository, targets, now = { atIso("2026-11-30T00:00:00Z") }, zoneId = { ZONE })
        set(SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY))
        set(SetReminderCommand(ReminderTargetType.TASK, "task-2", LocalDate.parse("2026-12-01"), LocalTime.parse("10:30"), ReminderRepeat.DAILY))

        DeleteReminderUseCase(repository)(ReminderTargetType.TASK, "task-1")

        assertNull(repository.findForTarget(ReminderTargetType.TASK, "task-1"))
        assertNotNull(repository.findForTarget(ReminderTargetType.TASK, "task-2"))
    }

    @Test
    fun reconciliation_schedules_enabled_eligible_reminders() = runTest {
        seedTask()
        // 02:00 Asia/Dhaka on 2026-12-01, i.e. before the 09:30 one-time reminder.
        val now = atIso("2026-11-30T20:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.ONCE),
        )

        val report = ReconcileRemindersUseCase(repository, targets, scheduler, notifier, zoneId = { ZONE }, now = { now })()

        assertEquals(1, report.scheduledCount)
        assertEquals(1, scheduler.scheduled.size)
        val expected = ZonedDateTime.of(LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ZONE).toInstant().toEpochMilli()
        assertEquals(expected, scheduler.scheduled["task:task-1"])
    }

    @Test
    fun reconciliation_cancels_reminders_for_completed_or_archived_tasks() = runTest {
        val now = atIso("2026-12-01T06:00:00Z")
        seedTask("task-1")
        seedTask("task-2")
        val set = SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })
        set(SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY))
        set(SetReminderCommand(ReminderTargetType.TASK, "task-2", LocalDate.parse("2026-12-01"), LocalTime.parse("10:30"), ReminderRepeat.DAILY))

        targets.tasks["task-1"] = targets.tasks.getValue("task-1").copy(completed = true)
        targets.tasks["task-2"] = targets.tasks.getValue("task-2").copy(archived = true)

        ReconcileRemindersUseCase(repository, targets, scheduler, notifier, zoneId = { ZONE }, now = { now })()

        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.cancelled.contains("task:task-1"))
        assertTrue(scheduler.cancelled.contains("task:task-2"))
    }

    @Test
    fun reconciliation_is_idempotent() = runTest {
        seedTask()
        val now = atIso("2026-12-01T06:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY),
        )
        val reconcile = ReconcileRemindersUseCase(repository, targets, scheduler, notifier, zoneId = { ZONE }, now = { now })

        reconcile()
        val firstTrigger = scheduler.scheduled["task:task-1"]
        reconcile()

        assertEquals(firstTrigger, scheduler.scheduled["task:task-1"])
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun reconciliation_drops_orphaned_reminders() = runTest {
        seedTask("task-1")
        val now = atIso("2026-12-01T06:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY),
        )
        targets.tasks.clear()

        ReconcileRemindersUseCase(repository, targets, scheduler, notifier, zoneId = { ZONE }, now = { now })()

        assertTrue(repository.rows.value.isEmpty())
        assertTrue(scheduler.cancelled.contains("task:task-1"))
    }

    @Test
    fun reconciliation_reports_degraded_permissions_without_failing() = runTest {
        seedTask()
        val now = atIso("2026-12-01T06:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY),
        )
        scheduler.exactAllowed = false
        notifier.allowed = false

        val report = ReconcileRemindersUseCase(repository, targets, scheduler, notifier, zoneId = { ZONE }, now = { now })()

        assertFalse(report.exactAlarmsAllowed)
        assertFalse(report.notificationsAllowed)
        assertEquals(1, report.scheduledCount)
        assertTrue(report.summary.contains("scheduled"))
    }

    @Test
    fun recording_delivery_advances_daily_state_without_touching_other_targets() = runTest {
        seedTask("task-1")
        seedTask("task-2")
        val now = atIso("2026-12-01T06:00:00Z")
        val set = SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })
        set(SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.DAILY))
        set(SetReminderCommand(ReminderTargetType.TASK, "task-2", LocalDate.parse("2026-12-01"), LocalTime.parse("10:30"), ReminderRepeat.DAILY))

        RecordReminderDeliveryUseCase(repository, zoneId = { ZONE })(
            "task:task-1", atIso("2026-12-01T09:30:02Z"),
        )

        val advanced = repository.findById("task:task-1")!!
        assertEquals(LocalDate.parse("2026-12-02"), advanced.scheduledDate)
        assertEquals(LocalDate.parse("2026-12-01"), repository.findById("task:task-2")!!.scheduledDate)
    }

    @Test
    fun delivery_of_a_one_time_reminder_disables_it() = runTest {
        seedTask()
        // 02:00 Asia/Dhaka on 2026-12-01, i.e. before the 09:30 one-time reminder.
        val now = atIso("2026-11-30T20:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(ReminderTargetType.TASK, "task-1", LocalDate.parse("2026-12-01"), LocalTime.parse("09:30"), ReminderRepeat.ONCE),
        )

        RecordReminderDeliveryUseCase(repository, zoneId = { ZONE })("task:task-1", atIso("2026-12-01T09:30:01Z"))

        assertFalse(repository.findById("task:task-1")!!.enabled)
    }

    @Test
    fun reconciliation_does_not_write_unchanged_reminder_rows_back() = runTest {
        seedTask()
        val now = atIso("2026-12-01T06:00:00Z")
        SetReminderUseCase(repository, targets, now = { now }, zoneId = { ZONE })(
            SetReminderCommand(
                ReminderTargetType.TASK,
                "task-1",
                LocalDate.parse("2026-12-01"),
                LocalTime.parse("09:30"),
                ReminderRepeat.DAILY,
            ),
        )
        repository.resetWriteCount()
        val reconcile = ReconcileRemindersUseCase(
            repository,
            targets,
            scheduler,
            notifier,
            zoneId = { ZONE },
            now = { now },
        )

        reconcile()
        reconcile()

        // Writing the same rows back would re-trigger the reminder-table observer forever and
        // keep replacing/cancelling the alarm that is about to fire.
        assertEquals(0, repository.upsertCount)
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun archived_target_cannot_be_given_a_reminder() = runTest {
        seedTask(archived = true)
        try {
            SetReminderUseCase(repository, targets, zoneId = { ZONE })(
                SetReminderCommand(
                    ReminderTargetType.TASK,
                    "task-1",
                    LocalDate.parse("2026-12-01"),
                    LocalTime.parse("09:30"),
                    ReminderRepeat.DAILY,
                ),
            )
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            assertEquals(0, repository.rows.value.size)
        }
    }

    @Test
    fun legacy_habit_bridge_creates_a_daily_reminder_without_overwriting_editor_changes() = runTest {
        val bridge = LegacyHabitReminderBridge(repository, now = { 1234L })

        bridge.syncHabitReminder(
            habitId = "habit-1",
            reminderEnabled = true,
            expectedTime = "06:15",
            habitCreatedAt = 100L,
        )

        val created = repository.findForTarget(ReminderTargetType.HABIT, "habit-1")!!
        assertEquals(ReminderRepeat.DAILY, created.repeat)
        assertEquals(LocalTime.parse("06:15"), created.scheduledTime)
        assertTrue(created.enabled)

        // Once the reminder editor owns the row, the legacy habit toggle must not clobber it.
        repository.upsert(created.copy(scheduledTime = LocalTime.parse("20:45")))
        bridge.syncHabitReminder(
            habitId = "habit-1",
            reminderEnabled = true,
            expectedTime = "06:15",
            habitCreatedAt = 100L,
        )

        assertEquals(
            LocalTime.parse("20:45"),
            repository.findForTarget(ReminderTargetType.HABIT, "habit-1")!!.scheduledTime,
        )
    }

    @Test
    fun legacy_habit_bridge_ignores_disabled_or_invalid_time() = runTest {
        val bridge = LegacyHabitReminderBridge(repository, now = { 1234L })

        bridge.syncHabitReminder("h1", reminderEnabled = false, expectedTime = "06:15", habitCreatedAt = 0L)
        bridge.syncHabitReminder("h2", reminderEnabled = true, expectedTime = "not-a-time", habitCreatedAt = 0L)

        assertEquals(0, repository.rows.value.size)
    }
}

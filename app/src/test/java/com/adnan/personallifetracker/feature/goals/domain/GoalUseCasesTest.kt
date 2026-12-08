package com.adnan.personallifetracker.feature.goals.domain

import com.adnan.personallifetracker.feature.goals.domain.model.CreateGoalCommand
import com.adnan.personallifetracker.feature.goals.domain.model.Goal
import com.adnan.personallifetracker.feature.goals.domain.model.GoalStatus
import com.adnan.personallifetracker.feature.goals.domain.model.UpdateGoalCommand
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** In-memory fake matching [GoalRepository]; mirrors the style used by Habit/Today tests. */
class InMemoryGoalRepository : GoalRepository {
    private val goals = MutableStateFlow<List<Goal>>(emptyList())

    override fun observe(): Flow<List<Goal>> = goals.map { list -> list.filter { it.archivedAt == null } }

    override suspend fun find(id: String): Goal? = goals.value.firstOrNull { it.id == id }

    override suspend fun save(goal: Goal) {
        goals.value = goals.value.filterNot { it.id == goal.id } + goal
    }

    override suspend fun archive(id: String, archivedAt: Long) {
        goals.value = goals.value.map { goal ->
            if (goal.id == id && goal.archivedAt == null) {
                goal.copy(status = GoalStatus.ARCHIVED, archivedAt = archivedAt)
            } else {
                goal
            }
        }
    }

    val all: List<Goal> get() = goals.value
}

class GoalUseCasesTest {

    private val repository = InMemoryGoalRepository()

    // ── Creation ────────────────────────────────────────────────────────────

    @Test
    fun creates_goal_with_defaults() = runTest {
        val goal = CreateGoal(repository, now = { 1000L })(
            CreateGoalCommand(title = "Read 20 books"),
        )
        assertEquals("Read 20 books", goal.title)
        assertEquals(0, goal.progress)
        assertEquals(GoalStatus.ACTIVE, goal.status)
        assertNull(goal.targetDate)
        assertNull(goal.notes)
        assertEquals(1000L, goal.createdAt)
        assertEquals(1000L, goal.updatedAt)
        assertNull(goal.completedAt)
        assertNull(goal.archivedAt)
        assertEquals(listOf(goal.id), repository.all.map { it.id })
    }

    @Test
    fun create_rejects_blank_title() = runTest {
        assertIllegalArgument {
            CreateGoal(repository)(CreateGoalCommand(title = "   "))
        }
    }

    @Test
    fun create_rejects_progress_outside_range() = runTest {
        assertIllegalArgument {
            CreateGoal(repository)(CreateGoalCommand(title = "Valid", progress = 101))
        }
    }

    @Test
    fun create_rejects_invalid_target_date() = runTest {
        assertIllegalArgument {
            CreateGoal(repository)(CreateGoalCommand(title = "Valid", targetDate = "14/03/2027"))
        }
    }

    @Test
    fun create_accepts_partial_starting_progress_without_completing() = runTest {
        val goal = CreateGoal(repository)(CreateGoalCommand(title = "Half done", progress = 40))
        assertEquals(40, goal.progress)
        assertEquals(GoalStatus.ACTIVE, goal.status)
        assertNull(goal.completedAt)
    }

    @Test
    fun create_at_hundred_progress_does_not_auto_complete() = runTest {
        val goal = CreateGoal(repository)(CreateGoalCommand(title = "All done", progress = 100))
        assertEquals(100, goal.progress)
        assertEquals(GoalStatus.ACTIVE, goal.status)
        assertNull(goal.completedAt)
    }

    @Test
    fun create_trims_title_and_blank_notes() = runTest {
        val goal = CreateGoal(repository)(
            CreateGoalCommand(title = "  Fit again  ", notes = "   ", targetDate = "  "),
        )
        assertEquals("Fit again", goal.title)
        assertNull(goal.notes)
        assertNull(goal.targetDate)
    }

    // ── Edit ────────────────────────────────────────────────────────────────

    @Test
    fun edit_updates_descriptive_fields_only() = runTest {
        val created = CreateGoal(repository, now = { 1000L })(CreateGoalCommand(title = "Old", progress = 25))
        val updated = UpdateGoal(repository, now = { 2000L })(
            UpdateGoalCommand(id = created.id, title = "New", notes = "note", targetDate = "2027-03-14"),
        )
        assertEquals("New", updated.title)
        assertEquals("note", updated.notes)
        assertEquals("2027-03-14", updated.targetDate)
        assertEquals(25, updated.progress)
        assertEquals(GoalStatus.ACTIVE, updated.status)
        assertEquals(1000L, updated.createdAt)
        assertEquals(2000L, updated.updatedAt)
    }

    @Test
    fun edit_rejects_archived_goal() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Archivable"))
        ArchiveGoal(repository)(created.id)
        assertIllegalArgument {
            UpdateGoal(repository)(UpdateGoalCommand(id = created.id, title = "Nope"))
        }
    }

    @Test
    fun edit_rejects_missing_goal() = runTest {
        assertIllegalArgument {
            UpdateGoal(repository)(UpdateGoalCommand(id = "missing", title = "Nope"))
        }
    }

    @Test
    fun edit_clears_target_date_when_blank() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "With date", targetDate = "2027-01-01"))
        val updated = UpdateGoal(repository)(UpdateGoalCommand(id = created.id, title = "With date", targetDate = "  "))
        assertNull(updated.targetDate)
    }

    // ── Progress ────────────────────────────────────────────────────────────

    @Test
    fun progress_update_persists_value_without_completing() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Progress"))
        val updated = UpdateGoalProgress(repository, now = { 3000L })(created.id, 60)
        assertEquals(60, updated.progress)
        assertEquals(GoalStatus.ACTIVE, updated.status)
        assertNull(updated.completedAt)
        assertEquals(3000L, updated.updatedAt)
    }

    @Test
    fun progress_reaching_hundred_keeps_goal_active_until_explicitly_completed() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Almost"))
        val updated = UpdateGoalProgress(repository)(created.id, 100)
        assertEquals(100, updated.progress)
        assertEquals(GoalStatus.ACTIVE, updated.status)
        assertNull(updated.completedAt)
    }

    @Test
    fun progress_is_clamped_into_valid_range() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Clamp"))
        assertEquals(100, UpdateGoalProgress(repository)(created.id, 150).progress)
        assertEquals(0, UpdateGoalProgress(repository)(created.id, -20).progress)
    }

    @Test
    fun progress_change_is_rejected_for_archived_goal() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Archived"))
        ArchiveGoal(repository)(created.id)
        assertIllegalArgument { UpdateGoalProgress(repository)(created.id, 50) }
    }

    // ── Completion & reopen ─────────────────────────────────────────────────

    @Test
    fun completing_sets_status_and_completed_at() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Finish", progress = 70))
        val completed = CompleteGoal(repository, now = { 5000L })(created.id)
        assertEquals(GoalStatus.COMPLETED, completed.status)
        assertEquals(100, completed.progress)
        assertEquals(5000L, completed.completedAt)
        assertEquals(5000L, completed.updatedAt)
    }

    @Test
    fun reopening_below_hundred_restores_active_and_clears_completed_at() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Reopen"))
        CompleteGoal(repository, now = { 5000L })(created.id)
        val reopened = UpdateGoalProgress(repository, now = { 6000L })(created.id, 80)
        assertEquals(GoalStatus.ACTIVE, reopened.status)
        assertEquals(80, reopened.progress)
        assertNull(reopened.completedAt)
        assertEquals(6000L, reopened.updatedAt)
    }

    @Test
    fun keeping_progress_at_hundred_on_completed_goal_does_not_reopen_it() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Stay"))
        CompleteGoal(repository, now = { 5000L })(created.id)
        val updated = UpdateGoalProgress(repository)(created.id, 100)
        assertEquals(GoalStatus.COMPLETED, updated.status)
        assertEquals(5000L, updated.completedAt)
    }

    @Test
    fun completing_twice_is_idempotent_on_status() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Twice"))
        CompleteGoal(repository, now = { 5000L })(created.id)
        val again = CompleteGoal(repository, now = { 7000L })(created.id)
        assertEquals(GoalStatus.COMPLETED, again.status)
        assertEquals(7000L, again.completedAt)
    }

    // ── Archive ─────────────────────────────────────────────────────────────

    @Test
    fun archiving_is_soft_and_preserves_data() = runTest {
        val created = CreateGoal(repository, now = { 1000L })(CreateGoalCommand(title = "Keep me", progress = 45))
        CompleteGoal(repository, now = { 2000L })(created.id)
        val archived = ArchiveGoal(repository, now = { 3000L })(created.id)

        assertEquals(GoalStatus.ARCHIVED, archived.status)
        assertEquals(3000L, archived.archivedAt)
        // Completion forced progress to 100 and recorded completedAt; archiving preserved both.
        assertEquals(100, archived.progress)
        assertEquals(2000L, archived.completedAt)

        val storedRow = repository.all.first { it.id == created.id }
        assertEquals(GoalStatus.ARCHIVED, storedRow.status)
        assertEquals(100, storedRow.progress)
        assertEquals(2000L, storedRow.completedAt)
        // Creation data is untouched by the soft archive.
        assertEquals(1000L, storedRow.createdAt)

        // Still readable by id after archiving (history preserved).
        val stored = GetGoalUseCase(repository)(created.id)
        assertNotNull(stored)
        assertEquals(GoalStatus.ARCHIVED, stored!!.status)
    }

    @Test
    fun archived_goals_disappear_from_the_observed_list() = runTest {
        val keep = CreateGoal(repository)(CreateGoalCommand(title = "Keep"))
        val drop = CreateGoal(repository)(CreateGoalCommand(title = "Drop"))
        ArchiveGoal(repository)(drop.id)

        val observed = ObserveGoals(repository)().first()
        assertEquals(listOf(keep.id), observed.map { it.id })
    }

    @Test
    fun archiving_twice_is_rejected() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Once"))
        ArchiveGoal(repository)(created.id)
        assertIllegalArgument { ArchiveGoal(repository)(created.id) }
    }

    @Test
    fun completing_an_archived_goal_is_rejected() = runTest {
        val created = CreateGoal(repository)(CreateGoalCommand(title = "Gone"))
        ArchiveGoal(repository)(created.id)
        assertIllegalArgument { CompleteGoal(repository)(created.id) }
    }

    // ── Derived rules ───────────────────────────────────────────────────────

    @Test
    fun overdue_only_applies_to_active_goals_with_past_target_dates() {
        val today = LocalDate.parse("2027-03-14")
        val base = Goal(
            id = "1", title = "T", progress = 10, status = GoalStatus.ACTIVE,
            targetDate = "2027-03-13", createdAt = 0, updatedAt = 0,
        )
        assertTrue(GoalRules.isOverdue(base, today))
        assertFalse(GoalRules.isOverdue(base.copy(targetDate = "2027-03-14"), today))
        assertFalse(GoalRules.isOverdue(base.copy(targetDate = null), today))
        assertFalse(GoalRules.isOverdue(base.copy(status = GoalStatus.COMPLETED), today))
        assertFalse(GoalRules.isOverdue(base.copy(status = GoalStatus.ARCHIVED), today))
    }

    @Test
    fun display_split_keeps_completed_separate_and_excludes_archived() {
        val active = Goal(id = "a", title = "A", status = GoalStatus.ACTIVE, createdAt = 1, updatedAt = 1)
        val completed = Goal(
            id = "c", title = "C", progress = 100, status = GoalStatus.COMPLETED,
            completedAt = 1, createdAt = 1, updatedAt = 1,
        )
        val archived = Goal(
            id = "z", title = "Z", status = GoalStatus.ARCHIVED, archivedAt = 1, createdAt = 1, updatedAt = 1,
        )
        val sections = GoalAnalytics.splitForDisplay(listOf(archived, completed, active))
        assertEquals(listOf("a"), sections.active.map { it.id })
        assertEquals(listOf("c"), sections.completed.map { it.id })
        assertTrue(sections.active.none { it.id == "z" })
        assertTrue(sections.completed.none { it.id == "z" })
    }

    @Test
    fun summary_counts_and_averages_active_progress_only() {
        val goals = listOf(
            Goal(id = "1", title = "A", progress = 20, status = GoalStatus.ACTIVE, createdAt = 1, updatedAt = 1),
            Goal(id = "2", title = "B", progress = 80, status = GoalStatus.ACTIVE, createdAt = 1, updatedAt = 1),
            Goal(id = "3", title = "C", progress = 100, status = GoalStatus.COMPLETED, completedAt = 1, createdAt = 1, updatedAt = 1),
        )
        val summary = GoalAnalytics.summarize(goals)
        assertEquals(2, summary.activeCount)
        assertEquals(1, summary.completedCount)
        assertEquals(50, summary.averageProgress)
    }
}

private suspend fun assertIllegalArgument(block: suspend () -> Unit) {
    try {
        block()
        fail("Expected IllegalArgumentException")
    } catch (_: IllegalArgumentException) {
        // Expected validation result.
    }
}

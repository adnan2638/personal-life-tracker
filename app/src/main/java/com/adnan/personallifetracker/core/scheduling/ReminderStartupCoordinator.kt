package com.adnan.personallifetracker.core.scheduling

import android.content.Context
import com.adnan.personallifetracker.feature.reminders.domain.PruneOrphanedRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import com.adnan.personallifetracker.feature.reminders.domain.ReminderTargetRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Keeps platform alarms in sync with stored reminder state.
 *
 * Three triggers, one authority ([ReconcileRemindersUseCase]):
 *  1. every app start (covers force-stop recovery, upgrades, and OS alarm loss),
 *  2. every change to the `reminder` table (covers edits, cancellation, and delivery state),
 *  3. every change to the task/habit tables (covers completion, deletion, and archive, which
 *     make a reminder ineligible even though its own row did not change).
 *
 * Because every path funnels through the same idempotent reconciliation, there is exactly one
 * scheduling system in the app. Reconciliation never writes reminder rows, so these observers
 * cannot feed back into an endless scheduling loop.
 */
@Singleton
class ReminderStartupCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reconcileReminders: ReconcileRemindersUseCase,
    private val pruneOrphaned: PruneOrphanedRemindersUseCase,
    private val reminderRepository: ReminderRepository,
    private val targetRepository: ReminderTargetRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Called from the Application once the Hilt graph is available. */
    fun start() {
        ReminderReconcileWorker.enqueue(context)
        scope.launch {
            runCatching { pruneOrphaned() }
                .onFailure { ReminderLog.w("Orphan prune failed", it) }
            reconcile("startup")
        }
        scope.launch {
            // The initial emission is intentionally reconciled too: it closes the small window
            // where a reminder could be written between the startup pass and this collector.
            reminderRepository.observeAll().collect { reconcile("reminder-table-change") }
        }
        scope.launch {
            targetRepository.observeTargetChanges().collect { reconcile("target-change") }
        }
    }

    private suspend fun reconcile(reason: String) {
        runCatching { reconcileReminders() }
            .onSuccess { report ->
                ReminderLog.d(
                    "Reconcile ($reason): ${report.summary}, " +
                        "exact=${report.exactAlarmsAllowed}, " +
                        "notifications=${report.notificationsAllowed}",
                )
            }
            .onFailure { ReminderLog.e("Reconcile ($reason) failed", it) }
    }
}

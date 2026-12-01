package com.adnan.personallifetracker.core.scheduling

import android.content.Context
import com.adnan.personallifetracker.feature.reminders.domain.PruneOrphanedRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import com.adnan.personallifetracker.feature.reminders.domain.ReminderRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Keeps platform alarms in sync with stored reminder state.
 *
 * Two triggers, one authority ([ReconcileRemindersUseCase]):
 *  1. every app start (covers force-stop recovery, upgrades, and OS alarm loss),
 *  2. every change to the `reminder` table (covers edits, cancellation, and completion/archive
 *     side effects that make a target ineligible).
 *
 * Because both paths funnel through the same idempotent reconciliation, there is exactly one
 * scheduling system in the app.
 */
@Singleton
class ReminderStartupCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reconcileReminders: ReconcileRemindersUseCase,
    private val pruneOrphaned: PruneOrphanedRemindersUseCase,
    private val reminderRepository: ReminderRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Called from the Application once the Hilt graph is available. */
    fun start() {
        ReminderReconcileWorker.enqueue(context)
        scope.launch {
            runCatching { pruneOrphaned() }
            runCatching { reconcileReminders() }
        }
        scope.launch {
            // `drop(1)` skips the initial Room emit so startup does not reconcile twice.
            reminderRepository.observeAll()
                .drop(1)
                .collect {
                    runCatching { reconcileReminders() }
                }
        }
    }
}

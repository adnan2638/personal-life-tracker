package com.adnan.personallifetracker.core.scheduling

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.adnan.personallifetracker.feature.reminders.domain.ReconcileRemindersUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * Periodic reminder health check (WorkManager).
 *
 * AlarmManager alarms are cleared by the OS on reboot and permanently on force-stop. The boot
 * receiver covers reboots, but Android stops delivering broadcasts to a force-stopped package
 * until the user reopens the app — and aggressive OEM power management can still drop alarms.
 * This worker is the safety net: every 12 hours it re-derives the entire alarm set from Room,
 * which is exactly what reconciliation already does, so it cannot introduce divergent state.
 *
 * It is intentionally *not* the primary scheduling mechanism: WorkManager's 15-minute minimum
 * interval and inexact batching make it unsuitable for "remind me at 9:30".
 */
class ReminderReconcileWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    /** Hilt entry point so the worker keeps a plain, reflection-constructible public constructor. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReminderWorkerEntryPoint {
        fun reconcileRemindersUseCase(): ReconcileRemindersUseCase
    }

    override suspend fun doWork(): Result = runCatching {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReminderWorkerEntryPoint::class.java,
        )
        val report = entryPoint.reconcileRemindersUseCase()()
        ReminderLog.d("Periodic reconcile: ${report.summary}")
        Result.success()
    }.getOrElse { error ->
        ReminderLog.w("Periodic reconcile failed; will retry", error)
        Result.retry()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "reminder_reconcile_periodic"
        private const val INTERVAL_HOURS = 12L

        /** Enqueues (or preserves) the periodic health check. Safe to call on every app start. */
        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderReconcileWorker>(
                INTERVAL_HOURS,
                TimeUnit.HOURS,
            )
                .setConstraints(Constraints.NONE)
                .build()

            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            }
        }
    }
}

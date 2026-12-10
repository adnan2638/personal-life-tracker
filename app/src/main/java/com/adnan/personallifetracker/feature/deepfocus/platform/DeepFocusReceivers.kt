package com.adnan.personallifetracker.feature.deepfocus.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.RevalidateDeepFocusSessionUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reboot recovery for a stored Deep Focus session.
 *
 * Full-session rule: a reboot must NOT silently discard a session that is still inside its
 * validated time window — that would end the session early and defeat the full-session
 * requirement. Instead the stored session is revalidated: a still-running session is
 * PRESERVED with its original end time (blocking then resumes for the remaining time), while
 * an expired or corrupt session is cleared, so a device that was off past the scheduled end
 * time comes back with the session already finished on schedule.
 *
 * Android limitations (documented deliberately — the app works within what an unprivileged
 * sideloaded app can do):
 *  - Blocking only happens while the accessibility service is running. Android does not let
 *    an app force-start an accessibility service after boot; the system rebinds an enabled
 *    service after BOOT_COMPLETED, but aggressive OEM battery optimizers (MIUI, EMUI, One UI
 *    and friends) may delay or block that restart. During any gap the session still expires
 *    correctly on its end time — enforcement may just resume late.
 *  - The app schedules no exact alarms or background wake-ups for the end time: every
 *    blocking decision checks the wall clock, so the session always ends at its configured
 *    time regardless of which component (block screen tick, accessibility event, app or
 *    service restart) notices first. The status notification self-dismisses via
 *    Notification.Builder#setTimeoutAfter for the same reason.
 *  - The end time is wall-clock based; time the device spends powered off simply passes, and
 *    the session ends during that downtime if its scheduled end occurs while off.
 *
 * BOOT_COMPLETED is a protected broadcast, so this receiver must be exported; it only reads
 * and clears this app's own DataStore keys and never touches any content.
 */
@AndroidEntryPoint
class DeepFocusBootReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var notifier: DeepFocusNotifier

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                RevalidateDeepFocusSessionUseCase(repository)()
                val session = repository.getSession()
                val config = repository.getConfig()
                if (session != null && config.enabled) {
                    // Session survived the reboot: re-post its status notification so the
                    // remaining time stays visible until the scheduled end.
                    notifier.showSessionActive(session.endAtEpochMillis)
                } else {
                    notifier.cancelSessionNotification()
                }
            }
            pendingResult.finish()
        }
    }
}

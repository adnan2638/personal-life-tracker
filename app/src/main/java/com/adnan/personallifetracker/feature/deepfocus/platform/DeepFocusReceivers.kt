package com.adnan.personallifetracker.feature.deepfocus.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.adnan.personallifetracker.feature.deepfocus.domain.ClearDeepFocusSessionOnBootUseCase
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles the ongoing notification's "End session" action: clears the stored session and
 * removes the notification. The block screen observes the session and finishes itself.
 */
@AndroidEntryPoint
class DeepFocusEndSessionReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var notifier: DeepFocusNotifier

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                repository.clearSession()
                notifier.cancelSessionNotification()
            }
            pendingResult.finish()
        }
    }
}

/**
 * Reboot safety: a stored Deep Focus session never survives a reboot, so the device can never
 * come back up locked. Configuration (enabled/blocked/allowed) is preserved. BOOT_COMPLETED
 * is a protected broadcast; this receiver only clears this app's own DataStore keys.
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
                ClearDeepFocusSessionOnBootUseCase(repository)()
                notifier.cancelSessionNotification()
            }
            pendingResult.finish()
        }
    }
}

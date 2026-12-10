package com.adnan.personallifetracker.feature.deepfocus.platform

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicy
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.RevalidateDeepFocusSessionUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Deep Focus enforcement point (personal build only; disabled in the stable manifest).
 *
 * Why an accessibility service: an ordinary sideloaded app can observe foreground usage with
 * Usage Access, but it cannot react to an app switch — background activity starts are
 * restricted on Android 10+, so only an accessibility service receives the foreground-package
 * transition in real time and may bring up the block screen over it. No alternative supported
 * by an unprivileged app (root, device owner, hidden APIs) is used.
 *
 * Privacy scope: the service is configured with typeWindowStateChanged and
 * canRetrieveWindowContent=false, so it learns only the foreground package name. It never
 * receives view hierarchies, text, passwords, or notification content, and nothing it learns
 * ever leaves the device.
 */
@AndroidEntryPoint
class DeepFocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var appCatalog: DeepFocusAppCatalog

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onServiceConnected() {
        super.onServiceConnected()
        // App/process-restart cleanup the moment the system (re)binds us: an expired or corrupt
        // stored session is cleared before any blocking decision is made.
        serviceScope.launch {
            runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val foregroundPackage = event.packageName?.toString()?.trim().orEmpty()
        if (foregroundPackage.isEmpty()) return
        serviceScope.launch { evaluateForegroundPackage(foregroundPackage) }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun evaluateForegroundPackage(foregroundPackage: String) {
        val config = runCatching { repository.getConfig() }.getOrNull() ?: return
        val session = runCatching { repository.getSession() }.getOrNull()
        val shouldBlock = DeepFocusPolicy.shouldBlock(
            featureEnabled = config.enabled,
            session = session,
            foregroundPackage = foregroundPackage,
            nowMillis = System.currentTimeMillis(),
            ownPackageName = packageName,
        )
        if (!shouldBlock) return

        // Launching our own single-top block activity from the accessibility context is the
        // supported way to cover a blocked app. The block screen shows the remaining time;
        // the session ends on its own at the scheduled end time (no early-end control).
        val intent = Intent(this, DeepFocusBlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(DeepFocusBlockActivity.EXTRA_BLOCKED_PACKAGE, foregroundPackage)
            putExtra(
                DeepFocusBlockActivity.EXTRA_BLOCKED_LABEL,
                runCatching { appCatalog.labelFor(foregroundPackage) }
                    .getOrDefault(foregroundPackage),
            )
        }
        runCatching { startActivity(intent) }
    }
}

package com.adnan.personallifetracker.feature.deepfocus.platform

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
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
 *
 * Reliability notes (Bug C):
 *  - The last foreground package is remembered, and the stored session is observed for the
 *    service's lifetime: starting a session while a blocked app is already in front (no
 *    window change follows) re-evaluates that package immediately instead of waiting for
 *    the user to switch apps again. The previous implementation only reacted to window
 *    events, so enabling Deep Focus over an already-open blocked app silently did nothing.
 *  - Every evaluation revalidates the stored session first, so an expired/corrupt session
 *    is cleared during the service's lifetime — not only when the service (re)connects or
 *    the block screen happens to be showing.
 *  - Block-screen launches for the same package are rate-limited, so multi-window/dialog
 *    event bursts cannot spam activity starts.
 *  - Honest limit: if the user/OEM disables or kills this service, no blocking happens at
 *    all. The UI therefore derives its "blocking" status from the actual accessibility
 *    permission state and never claims blocking is active while the service is off.
 */
@AndroidEntryPoint
class DeepFocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var appCatalog: DeepFocusAppCatalog
    @Inject lateinit var notifier: DeepFocusNotifier

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var lastForegroundPackage: String = ""
    @Volatile private var lastBlockLaunchAtMillis: Long = 0L
    @Volatile private var lastBlockLaunchPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        // App/process-restart cleanup the moment the system (re)binds us: an expired or corrupt
        // stored session is cleared before any blocking decision is made.
        serviceScope.launch {
            runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .onSuccess { cleared -> if (cleared) notifier.cancelSessionNotification() }
        }
        // Re-evaluate the remembered foreground package whenever a session starts/changes,
        // so starting Deep Focus over an already-open blocked app blocks immediately.
        serviceScope.launch {
            runCatching {
                repository.observeSession().collect { session ->
                    val foreground = lastForegroundPackage
                    if (session != null && foreground.isNotBlank()) {
                        evaluateForegroundPackage(foreground)
                    }
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val foregroundPackage = event.packageName?.toString()?.trim().orEmpty()
        if (foregroundPackage.isEmpty()) return
        lastForegroundPackage = foregroundPackage
        serviceScope.launch { evaluateForegroundPackage(foregroundPackage) }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun evaluateForegroundPackage(foregroundPackage: String) {
        // Our own UI (including the block screen) is never a blocking target.
        if (foregroundPackage == packageName) return

        var session = runCatching { repository.getSession() }.getOrNull()
        // Expiry/corruption cleanup during the service's lifetime (Bug C): never enforce —
        // or keep displayed — a session that is no longer inside its validated window.
        if (session != null && !DeepFocusPolicy.isActive(session, System.currentTimeMillis())) {
            val cleared = runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .getOrDefault(false)
            if (cleared) notifier.cancelSessionNotification()
            session = null
        }

        val config = runCatching { repository.getConfig() }.getOrNull() ?: return
        val shouldBlock = DeepFocusPolicy.shouldBlock(
            featureEnabled = config.enabled,
            session = session,
            foregroundPackage = foregroundPackage,
            nowMillis = System.currentTimeMillis(),
            ownPackageName = packageName,
        )
        if (!shouldBlock) return

        // Rate-limit relaunches for the same package (dialog/multi-window event bursts).
        val now = System.currentTimeMillis()
        if (
            foregroundPackage == lastBlockLaunchPackage &&
            now - lastBlockLaunchAtMillis < BLOCK_LAUNCH_COOLDOWN_MILLIS
        ) {
            return
        }
        lastBlockLaunchPackage = foregroundPackage
        lastBlockLaunchAtMillis = now

        // Launching our own single-top block activity from the accessibility context is the
        // supported way to cover a blocked app. The block screen shows the blocked app and
        // the remaining time; the session ends on its own at the scheduled end time.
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

    private companion object {
        const val BLOCK_LAUNCH_COOLDOWN_MILLIS = 2_000L
    }
}

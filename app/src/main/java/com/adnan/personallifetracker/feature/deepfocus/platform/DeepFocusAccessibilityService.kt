package com.adnan.personallifetracker.feature.deepfocus.platform

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAppCatalog
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusConfig
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicy
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusSession
import com.adnan.personallifetracker.feature.deepfocus.domain.RevalidateDeepFocusSessionUseCase
import com.adnan.personallifetracker.feature.deepfocus.presentation.formatSessionEnd
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Deep Focus enforcement point (personal build only; disabled in the stable manifest).
 *
 * Why an accessibility service: an ordinary sideloaded app can observe foreground usage with
 * Usage Access, but it cannot react to an app switch — background activity starts are
 * restricted on Android 10+, so only an accessibility service receives the foreground-package
 * transition in real time. No alternative supported by an unprivileged app (root, device
 * owner, hidden APIs) is used.
 *
 * Privacy scope: the service is configured with typeWindowStateChanged|typeWindowsChanged and
 * canRetrieveWindowContent=false, so it learns only the foreground package name. It never
 * receives view hierarchies, text, passwords, or notification content, and nothing it learns
 * ever leaves the device.
 *
 * Enforcement model (repaired after on-device testing showed the previous activity-only
 * approach leaking access):
 *  1. **Immediate overlay cover.** The moment a blocked package is detected, a
 *     TYPE_ACCESSIBILITY_OVERLAY window (see [DeepFocusOverlayController]) is shown
 *     synchronously from the event callback. Unlike an activity start, adding this window is
 *     not subject to background-activity-start restrictions or OEM launch blocking, and there
 *     is no transition delay — the blocked app's content is never visible or tappable.
 *  2. **Block activity as the primary surface.** DeepFocusBlockActivity is launched over the
 *     blocked app whenever the platform allows it (accessibility services are normally exempt
 *     from background-start limits, but some OEM builds refuse anyway). When it comes to the
 *     front, the overlay is removed and the activity is what the user sees; if the launch is
 *     refused or delayed, the overlay stays up and the launch is retried on the next tick.
 *  3. **Continuous re-evaluation.** A 1-second ticker re-checks the last known foreground
 *     package against the running session for the service's whole lifetime. This closes the
 *     gaps that produce no new accessibility event: the block surface being dismissed while
 *     the blocked app is already front, returning to an existing window via Recents, switching
 *     between two blocked apps, split-screen/PiP changes, and the session expiring silently.
 *     Both TYPE_WINDOW_STATE_CHANGED and TYPE_WINDOWS_CHANGED events are handled (the previous
 *     implementation ignored the latter, missing exactly those transitions).
 *  4. **Cached decisions.** Config/session are cached from their DataStore flows, so each
 *     evaluation is a pure in-memory policy check — no async read can complete out of order
 *     and resurrect a stale "not blocked" decision after a "blocked" one.
 *
 * Honest platform limits: if the user/OEM disables or kills this service, no blocking happens
 * at all (Android gives an unprivileged app no way to prevent that). The UI therefore derives
 * its "blocking" status from the actual accessibility permission state and never claims
 * blocking is active while the service is off. Calls, the notification shade, Home, system
 * Settings and keyboards are never treated as blockable (see [DeepFocusPolicy]).
 */
@AndroidEntryPoint
class DeepFocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var appCatalog: DeepFocusAppCatalog
    @Inject lateinit var notifier: DeepFocusNotifier

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var overlayController: DeepFocusOverlayController? = null

    // Latest config/session, refreshed by collectors. Volatile: written by collector
    // coroutines, read by event callbacks and the ticker (all on the main thread today, but
    // visibility must not depend on that staying true).
    @Volatile private var cachedConfig: DeepFocusConfig? = null
    @Volatile private var cachedSession: DeepFocusSession? = null
    @Volatile private var cacheLoaded: Boolean = false
    @Volatile private var cacheLoadInFlight: Boolean = false

    @Volatile private var lastForegroundPackage: String = ""
    @Volatile private var lastBlockLaunchAtMillis: Long = 0L
    @Volatile private var lastBlockLaunchPackage: String = ""
    @Volatile private var lastExpiryClearEndAt: Long = -1L
    @Volatile private var cachedLabelForPackage: String = ""
    @Volatile private var cachedLabel: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayController = DeepFocusOverlayController(this) { goHomeFromOverlay() }

        // App/process-restart cleanup the moment the system (re)binds us: an expired or corrupt
        // stored session is cleared before any blocking decision is made.
        serviceScope.launch {
            runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .onSuccess { cleared -> if (cleared) notifier.cancelSessionNotification() }
        }

        // Keep the decision cache fresh; every change re-evaluates the current foreground, so
        // starting a session over an already-open blocked app blocks it immediately.
        serviceScope.launch {
            runCatching {
                repository.observeConfig().collect { config ->
                    cachedConfig = config
                    cacheLoaded = true
                    evaluateLastForeground()
                }
            }
        }
        serviceScope.launch {
            runCatching {
                repository.observeSession().collect { session ->
                    cachedSession = session
                    cacheLoaded = true
                    if (session == null) overlayController?.hide()
                    evaluateLastForeground()
                }
            }
        }

        // 1 Hz re-evaluation: covers transitions that fire no (or a misleading) event and
        // keeps the overlay countdown fresh. Cheap: a pure cached policy check.
        serviceScope.launch {
            while (true) {
                delay(TICK_INTERVAL_MILLIS)
                evaluateLastForeground()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        // TYPE_WINDOW_STATE_CHANGED alone misses Recents resumes of an already-created
        // window and multi-window changes; TYPE_WINDOWS_CHANGED covers those transitions.
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }
        val foregroundPackage = event.packageName?.toString()?.trim().orEmpty()
        if (foregroundPackage.isEmpty()) return
        // Framework transition windows ("android") are never a real foreground destination;
        // treating one as foreground would drop the cover mid-transition.
        if (foregroundPackage == "android") return
        // The keyboard window must never become "the foreground app": showing it means the
        // user is typing in whatever is underneath (possibly a blocked app), and switching
        // the tracked foreground to the IME would silently drop enforcement.
        if (DeepFocusPolicy.isLikelyInputMethod(foregroundPackage)) return
        // Our own accessibility-overlay window reports windows-changed events for our own
        // package; that is not a foreground switch to our UI, so it must not hide the cover.
        // (The block activity arriving emits a window-state-changed event and is handled.)
        if (foregroundPackage == packageName &&
            event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            overlayController?.isShowing == true
        ) {
            return
        }
        lastForegroundPackage = foregroundPackage
        evaluateLastForeground()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        overlayController?.hide()
        serviceScope.cancel()
        super.onDestroy()
    }

    /** Overlay "Go to Home": leave via the system Home action; enforcement stays armed. */
    private fun goHomeFromOverlay() {
        overlayController?.hide()
        // Clear the tracked foreground until the launcher's own event arrives, so the next
        // ticker tick cannot instantly re-cover before the Home transition completes.
        lastForegroundPackage = ""
        runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
    }

    private fun evaluateLastForeground() {
        val foregroundPackage = lastForegroundPackage
        val config = cachedConfig
        val session = cachedSession
        if (!cacheLoaded || config == null) {
            ensureCacheLoaded()
            return
        }
        if (foregroundPackage.isBlank()) return

        val now = System.currentTimeMillis()

        // Expiry/corruption cleanup during the service's lifetime — checked first so it also
        // runs while our own UI is in front: an expired session is cleared (once per end
        // time), its notification dropped, and any cover removed. Never enforce it again.
        if (session != null && !DeepFocusPolicy.isActive(session, now)) {
            clearExpiredSessionOnce(session.endAtEpochMillis)
            overlayController?.hide()
            return
        }

        // Our own UI (including the block screen) is never a blocking target. The block
        // activity is in front in this case: drop the redundant overlay and let it show.
        if (foregroundPackage == packageName) {
            overlayController?.hide()
            return
        }

        val shouldBlock = DeepFocusPolicy.shouldBlock(
            featureEnabled = config.enabled,
            session = session,
            foregroundPackage = foregroundPackage,
            nowMillis = now,
            ownPackageName = packageName,
        )
        if (!shouldBlock) {
            overlayController?.hide()
            return
        }

        // Blocked app in front: cover it instantly, then bring the block activity up.
        val label = labelFor(foregroundPackage)
        val endAt = session?.endAtEpochMillis ?: 0L
        overlayController?.showOrUpdate(
            label = label,
            remainingText = buildRemainingText(endAt, now),
        )
        launchBlockActivityIfDue(foregroundPackage, label, now)
    }

    private fun ensureCacheLoaded() {
        if (cacheLoadInFlight) return
        cacheLoadInFlight = true
        serviceScope.launch {
            runCatching { repository.getConfig() }.onSuccess { cachedConfig = it }
            runCatching { repository.getSession() }.onSuccess { cachedSession = it }
            cacheLoaded = cachedConfig != null
            cacheLoadInFlight = false
            evaluateLastForeground()
        }
    }

    private fun clearExpiredSessionOnce(sessionEndAt: Long) {
        if (lastExpiryClearEndAt == sessionEndAt) return
        lastExpiryClearEndAt = sessionEndAt
        serviceScope.launch {
            val cleared = runCatching { RevalidateDeepFocusSessionUseCase(repository)() }
                .getOrDefault(false)
            if (cleared) notifier.cancelSessionNotification()
        }
    }

    private fun labelFor(packageName: String): String {
        if (packageName == cachedLabelForPackage && cachedLabel.isNotBlank()) return cachedLabel
        val label = runCatching { appCatalog.labelFor(packageName) }
            .getOrDefault(packageName)
        cachedLabelForPackage = packageName
        cachedLabel = label
        return label
    }

    private fun launchBlockActivityIfDue(foregroundPackage: String, label: String, now: Long) {
        // Rate-limit relaunches (dialog/multi-window event bursts, ticker retries). A
        // suppressed launch is harmless: the overlay cover is already showing.
        if (foregroundPackage == lastBlockLaunchPackage &&
            now - lastBlockLaunchAtMillis < BLOCK_LAUNCH_COOLDOWN_MILLIS
        ) {
            return
        }
        lastBlockLaunchPackage = foregroundPackage
        lastBlockLaunchAtMillis = now

        val intent = Intent(this, DeepFocusBlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
            putExtra(DeepFocusBlockActivity.EXTRA_BLOCKED_PACKAGE, foregroundPackage)
            putExtra(DeepFocusBlockActivity.EXTRA_BLOCKED_LABEL, label)
        }
        // If the platform/OEM refuses this background start, refusal is silent — but the
        // overlay above already covers the blocked app, and the ticker retries shortly.
        runCatching { startActivity(intent) }
    }

    private fun buildRemainingText(endAtEpochMillis: Long, nowMillis: Long): String {
        val remaining = (endAtEpochMillis - nowMillis).coerceAtLeast(0L)
        if (remaining <= 0L) return "This app is on your blocked list"
        val totalMinutes = (remaining / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val duration = when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
        val endLabel = formatSessionEnd(endAtEpochMillis)
        return if (endLabel.isEmpty()) {
            "Blocked for another $duration"
        } else {
            "Blocked for another $duration · ends $endLabel"
        }
    }

    private companion object {
        const val BLOCK_LAUNCH_COOLDOWN_MILLIS = 1_500L
        const val TICK_INTERVAL_MILLIS = 1_000L
    }
}

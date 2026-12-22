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
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Deep Focus enforcement point (personal build only; disabled in the stable manifest).
 *
 * Caches the active config and session in memory via DataStore Flows so window transitions are
 * evaluated synchronously with zero I/O race, and handles both `TYPE_WINDOW_STATE_CHANGED` and
 * `TYPE_WINDOWS_CHANGED` (plus `rootInActiveWindow` fallback) to reliably intercept blocked apps
 * launched from Recents or split-screen.
 */
@AndroidEntryPoint
class DeepFocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var appCatalog: DeepFocusAppCatalog
    @Inject lateinit var notifier: DeepFocusNotifier

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var cachedConfig: DeepFocusConfig = DeepFocusConfig()
    @Volatile private var cachedSession: DeepFocusSession? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            runCatching {
                val cleared = RevalidateDeepFocusSessionUseCase(repository)()
                if (cleared) notifier.cancelSessionNotification()
            }
        }
        serviceScope.launch {
            repository.observeConfig().collectLatest { cachedConfig = it }
        }
        serviceScope.launch {
            repository.observeSession().collectLatest { cachedSession = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val foregroundPackage = event.packageName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: runCatching { rootInActiveWindow?.packageName?.toString()?.trim() }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
            ?: return

        evaluateForegroundPackage(foregroundPackage)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun evaluateForegroundPackage(foregroundPackage: String) {
        val now = System.currentTimeMillis()
        val session = cachedSession
        if (session != null && !DeepFocusPolicy.isActive(session, now)) {
            serviceScope.launch {
                runCatching {
                    val cleared = RevalidateDeepFocusSessionUseCase(repository)()
                    if (cleared) notifier.cancelSessionNotification()
                }
            }
            return
        }

        val shouldBlock = DeepFocusPolicy.shouldBlock(
            featureEnabled = cachedConfig.enabled,
            session = session,
            foregroundPackage = foregroundPackage,
            nowMillis = now,
            ownPackageName = packageName,
        )
        if (!shouldBlock) return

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

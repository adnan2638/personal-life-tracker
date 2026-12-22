package com.adnan.personallifetracker.feature.deepfocus.platform

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.adnan.personallifetracker.MainActivity
import com.adnan.personallifetracker.core.designsystem.theme.PersonalLifeTrackerTheme
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRoutes
import com.adnan.personallifetracker.feature.deepfocus.presentation.DeepFocusBlockContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

/**
 * Full-screen block surface launched over a blocked app while a Deep Focus session is active.
 *
 * Safety model:
 *  - It closes itself as soon as the session ends — expired (handled below) or cleared by
 *    restart cleanup — because it observes the stored session.
 *  - There is deliberately no early-end control here (or anywhere): a session always runs to
 *    its scheduled end time.
 *  - Back simply returns to the underlying app; the accessibility service re-evaluates it, so
 *    backing out never bypasses the session.
 *  - It is excluded from recents and single-top, so repeated triggers never stack up.
 */
@AndroidEntryPoint
class DeepFocusBlockActivity : ComponentActivity() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var notifier: DeepFocusNotifier

    private var blockedLabel by mutableStateOf("")
    private var sessionLoaded by mutableStateOf(false)
    private var sessionEndAt by mutableLongStateOf(0L)
    private var sessionActive by mutableStateOf(false)
    private var nowMillis by mutableLongStateOf(System.currentTimeMillis())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readIntent(intent)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    runCatching { startActivity(homeIntent) }
                    finish()
                }
            },
        )

        setContent {
            PersonalLifeTrackerTheme {
                // 1 Hz clock drives the countdown and detects the automatic end-of-session.
                LaunchedEffect(Unit) {
                    while (true) {
                        nowMillis = System.currentTimeMillis()
                        delay(1_000L)
                    }
                }

                // Observe the stored session: any form of session end (expiry handled
                // below, restart cleanup) finishes this screen.
                LaunchedEffect(Unit) {
                    repository.observeSession().collect { session ->
                        sessionActive = session != null
                        sessionEndAt = session?.endAtEpochMillis ?: 0L
                        sessionLoaded = true
                    }
                }

                LaunchedEffect(sessionLoaded, sessionActive) {
                    if (sessionLoaded && !sessionActive) finish()
                }

                // Expiry: time passes without a DataStore change, so clear the session here.
                LaunchedEffect(nowMillis, sessionActive) {
                    if (sessionActive && sessionEndAt > 0L && nowMillis >= sessionEndAt) {
                        runCatching {
                            repository.clearSession()
                            notifier.cancelSessionNotification()
                        }
                    }
                }

                if (sessionActive) {
                    DeepFocusBlockContent(
                        blockedLabel = blockedLabel,
                        remainingMillis = (sessionEndAt - nowMillis).coerceAtLeast(0L),
                        onOpenSettings = { openDeepFocusSettings() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(source: Intent) {
        val packageName = source.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        blockedLabel = source.getStringExtra(EXTRA_BLOCKED_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: packageName
    }

    private fun openDeepFocusSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_DEEP_LINK_ROUTE, DeepFocusRoutes.MAIN)
        }
        runCatching { startActivity(intent) }
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCKED_LABEL = "extra_blocked_label"
    }
}

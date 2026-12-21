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
import com.adnan.personallifetracker.core.designsystem.theme.PersonalLifeTrackerTheme
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusNotifier
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusRepository
import com.adnan.personallifetracker.feature.deepfocus.presentation.DeepFocusBlockContent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

/**
 * Full-screen block surface launched over a blocked app while a Deep Focus session is active.
 *
 * Safety model (Bug A):
 *  - It closes itself as soon as the session ends — expired (handled below) or cleared by
 *    restart cleanup — because it observes the stored session.
 *  - There is deliberately no early-end control and NO settings exit here: the previous
 *    "Deep Focus settings" button launched the main activity and finished this one, which
 *    exposed the blocked app underneath (e.g. Messenger became usable) and allowed changing
 *    session settings from inside a block. Settings are only reachable by leaving to Home
 *    and opening the app normally, like any other app.
 *  - Back goes Home instead of returning to the blocked app: finishing this activity would
 *    reveal the blocked app in its own task. Home is always an allowed escape (the whole
 *    point of the full-session rule is focus, not device lockout — calls, shade, Home and
 *    system Settings remain reachable at OS level). If the user returns to the blocked app
 *    via Recents while the session runs, the accessibility service re-shows this screen.
 *  - It lives in its own task (see android:taskAffinity in the manifest), is excluded from
 *    recents and is single-top, so repeated triggers never stack up.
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

        // Back must never simply finish() into the blocked app underneath (Bug A).
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    goHome()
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
                        sessionEndAtMillis = sessionEndAt,
                        onGoHome = { goHome() },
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

    /**
     * Leaves to the launcher Home screen and finishes this block surface. Home is the only
     * in-app exit: it never exposes the blocked app, and reopening that app while the
     * session runs re-triggers the block via the accessibility service.
     */
    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCKED_LABEL = "extra_blocked_label"
    }
}

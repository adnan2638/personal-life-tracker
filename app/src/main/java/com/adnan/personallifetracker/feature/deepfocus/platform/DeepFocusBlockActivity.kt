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
 * Safety model:
 *  - It closes itself only when the session actually ends: the local clock reaches the known
 *    session end (which also clears the stored session), or no session was ever observed.
 *    A transient null from the session flow (e.g. a DataStore IOException mapping to empty
 *    preferences) while the last known session is still inside its window does NOT finish
 *    this screen — finishing would expose the blocked app underneath, the exact failure this
 *    guards against. The countdown keeps running from the last known end time instead, and
 *    the accessibility service re-covers instantly if this activity is ever gone early.
 *  - There is deliberately no early-end control and NO settings exit here: a previous
 *    "Deep Focus settings" button launched the main activity and finished this one, exposing
 *    the blocked app underneath and allowing session changes from inside a block. Settings
 *    are only reachable by leaving to Home and opening the app normally, like any other app.
 *  - Back goes Home instead of returning to the blocked app: finishing this activity would
 *    reveal the blocked app in its own task. Home is always an allowed escape (the whole
 *    point of the full-session rule is focus, not device lockout — calls, shade, Home and
 *    system Settings remain reachable at OS level). If the user returns to the blocked app
 *    via Recents while the session runs, the accessibility service re-shows the cover.
 *  - It lives in its own task (see android:taskAffinity in the manifest), is excluded from
 *    recents and is single-top, so repeated triggers never stack up. No lifecycle callback
 *    here (pause/stop) finishes it — only Back/Home and genuine session end do.
 */
@AndroidEntryPoint
class DeepFocusBlockActivity : ComponentActivity() {

    @Inject lateinit var repository: DeepFocusRepository
    @Inject lateinit var notifier: DeepFocusNotifier

    private var blockedLabel by mutableStateOf("")
    private var sessionLoaded by mutableStateOf(false)
    private var hasSeenSession by mutableStateOf(false)
    private var knownSessionEndAt by mutableLongStateOf(0L)
    private var nowMillis by mutableLongStateOf(System.currentTimeMillis())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readIntent(intent)

        // Back must never simply finish() into the blocked app underneath.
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

                // Observe the stored session, remembering the last known end time. A null
                // emission only means "no session" when we never saw one, or its end has
                // passed; otherwise it is treated as transient and the screen stays up.
                LaunchedEffect(Unit) {
                    repository.observeSession().collect { session ->
                        sessionLoaded = true
                        if (session != null) {
                            hasSeenSession = true
                            knownSessionEndAt = session.endAtEpochMillis
                        }
                    }
                }

                // Nothing was ever blocking (spurious launch): close instead of trapping
                // the user on a cover screen with no session behind it.
                LaunchedEffect(sessionLoaded, hasSeenSession) {
                    if (sessionLoaded && !hasSeenSession) finish()
                }

                // Expiry: time passes without a DataStore change, so clear the session here,
                // drop its notification, and close. This is the ONLY time-based finish.
                LaunchedEffect(nowMillis, knownSessionEndAt) {
                    val endAt = knownSessionEndAt
                    if (endAt > 0L && nowMillis >= endAt && !isFinishing) {
                        runCatching {
                            repository.clearSession()
                            notifier.cancelSessionNotification()
                        }
                        finish()
                    }
                }

                val endAt = knownSessionEndAt
                if (hasSeenSession && endAt > nowMillis) {
                    DeepFocusBlockContent(
                        blockedLabel = blockedLabel,
                        remainingMillis = endAt - nowMillis,
                        sessionEndAtMillis = endAt,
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
     * session runs re-triggers the cover via the accessibility service.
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

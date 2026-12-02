package com.adnan.personallifetracker

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.adnan.personallifetracker.core.designsystem.theme.PersonalLifeTrackerTheme
import com.adnan.personallifetracker.navigation.PersonalLifeTrackerNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /**
     * Route requested by a reminder notification tap. Consumed once by the nav host so a
     * configuration change cannot re-navigate the user unexpectedly.
     */
    private var pendingDeepLinkRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyThemedEdgeToEdge()
        pendingDeepLinkRoute = intent.getStringExtra(EXTRA_DEEP_LINK_ROUTE)

        setContent {
            PersonalLifeTrackerTheme {
                PersonalLifeTrackerNavHost(
                    externalDeepLinkRoute = pendingDeepLinkRoute,
                    onExternalDeepLinkHandled = { pendingDeepLinkRoute = null },
                )
            }
        }
    }

    /** Handles a notification tap while the activity is already alive. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_DEEP_LINK_ROUTE)?.let { route ->
            pendingDeepLinkRoute = route
        }
    }

    /**
     * GAP-012: themed edge-to-edge system bars.
     *
     * Content is drawn behind the status and navigation bars, and both bars are painted with
     * the locked app background token — `#FAF8F4` in light mode and `#121413` at night, via
     * `@color/app_background` (values / values-night) — so the system bars always match the
     * Compose theme exactly. The inset controller flips the bar icons for contrast against
     * that background (dark icons on the light background, light icons on the dark one).
     *
     * Night-mode changes recreate the activity (the manifest declares no `configChanges`),
     * which re-applies this styling with the correct appearance.
     */
    private fun applyThemedEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val background = ContextCompat.getColor(this, R.color.app_background)
        window.setStatusBarColor(background)
        window.setNavigationBarColor(background)
        val nightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val insetsController = WindowInsetsControllerCompat(window, window.decorView)
        insetsController.setAppearanceLightStatusBars(!nightMode)
        insetsController.setAppearanceLightNavigationBars(!nightMode)
    }

    companion object {
        const val EXTRA_DEEP_LINK_ROUTE = "extra_deep_link_route"
    }
}

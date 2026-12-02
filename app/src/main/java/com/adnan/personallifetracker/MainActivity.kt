package com.adnan.personallifetracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    companion object {
        const val EXTRA_DEEP_LINK_ROUTE = "extra_deep_link_route"
    }
}

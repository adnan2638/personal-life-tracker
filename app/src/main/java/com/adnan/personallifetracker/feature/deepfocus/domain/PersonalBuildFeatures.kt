package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Single source of truth for personal-build feature visibility. Both the navigation graph and
 * the Settings entry consult this function, so the stable configuration (PERSONAL_BUILD=false)
 * can never expose a Deep Focus surface while the personal build always can.
 */
object PersonalBuildFeatures {

    fun deepFocusVisible(personalBuild: Boolean): Boolean = personalBuild

    /** Route prefixes exposed only in the personal build. */
    fun deepFocusRoutes(personalBuild: Boolean): List<String> =
        if (deepFocusVisible(personalBuild)) {
            listOf(
                DeepFocusRoutes.MAIN,
                DeepFocusRoutes.BLOCKED_APPS,
                DeepFocusRoutes.ALLOWED_APPS,
            )
        } else {
            emptyList()
        }
}

object DeepFocusRoutes {
    const val MAIN = "settings/deep-focus"
    const val BLOCKED_APPS = "settings/deep-focus/blocked"
    const val ALLOWED_APPS = "settings/deep-focus/allowed"
}

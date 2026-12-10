package com.adnan.personallifetracker.feature.deepfocus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Personal-build versus stable-build feature visibility: the stable configuration
 * (PERSONAL_BUILD=false, the default for every public build) must expose no Deep Focus
 * surface, while the personal build exposes all of them. The navigation graph and the
 * Settings entry both consult [PersonalBuildFeatures], so this is the visibility contract.
 */
class PersonalBuildFeaturesTest {

    @Test
    fun stable_build_hides_deep_focus() {
        assertFalse(PersonalBuildFeatures.deepFocusVisible(false))
        assertEquals(emptyList<String>(), PersonalBuildFeatures.deepFocusRoutes(false))
    }

    @Test
    fun personal_build_exposes_deep_focus() {
        assertTrue(PersonalBuildFeatures.deepFocusVisible(true))
        assertEquals(
            listOf(
                "settings/deep-focus",
                "settings/deep-focus/blocked",
                "settings/deep-focus/allowed",
            ),
            PersonalBuildFeatures.deepFocusRoutes(true),
        )
    }

    @Test
    fun deep_focus_routes_are_the_navigation_destinations() {
        assertEquals("settings/deep-focus", DeepFocusRoutes.MAIN)
        assertEquals("settings/deep-focus/blocked", DeepFocusRoutes.BLOCKED_APPS)
        assertEquals("settings/deep-focus/allowed", DeepFocusRoutes.ALLOWED_APPS)
        assertTrue(DeepFocusRoutes.MAIN.startsWith("settings/"))
    }

    @Test
    fun stable_and_personal_visibility_are_exact_mirrors() {
        // Every visible route in the personal build is absent in the stable build.
        val personal = PersonalBuildFeatures.deepFocusRoutes(true).toSet()
        val stable = PersonalBuildFeatures.deepFocusRoutes(false).toSet()
        assertTrue(personal.isNotEmpty())
        assertTrue(stable.isEmpty())
        assertFalse(personal.containsAll(stable) && stable.isNotEmpty())
    }
}

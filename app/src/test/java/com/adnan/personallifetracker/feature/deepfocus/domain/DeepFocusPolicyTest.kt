package com.adnan.personallifetracker.feature.deepfocus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deep Focus session lifecycle and blocking decisions: expiry/cap validation, whitelist and
 * blocked-list precedence, incoming-call and essential-system exclusions, and the restart
 * cleanup guarantees that make a permanent lockout impossible. Reboot recovery itself is
 * exercised through RevalidateDeepFocusSessionUseCase in DeepFocusSessionUseCasesTest.
 */
class DeepFocusPolicyTest {

    private val ownPackage = "com.adnan.personallifetracker"
    private val blockedApp = "com.social.distracting"
    private val t0 = 1_700_000_000_000L

    private fun session(
        startAt: Long = t0,
        durationMillis: Long = 30 * 60_000L,
        blocked: Set<String> = setOf(blockedApp),
        allowed: Set<String> = emptySet(),
    ) = DeepFocusSession(
        startedAtEpochMillis = startAt,
        endAtEpochMillis = startAt + durationMillis,
        blockedPackages = blocked,
        allowedPackages = allowed,
    )

    // ── Session lifecycle ─────────────────────────────────────────────────────

    @Test
    fun session_is_active_only_inside_its_time_window() {
        val s = session()

        assertTrue(DeepFocusPolicy.isActive(s, t0))
        assertTrue(DeepFocusPolicy.isActive(s, t0 + 60_000L))
        assertTrue(DeepFocusPolicy.isActive(s, s.endAtEpochMillis - 1L))
        assertFalse("expired at the end boundary", DeepFocusPolicy.isActive(s, s.endAtEpochMillis))
        assertFalse(DeepFocusPolicy.isActive(s, s.endAtEpochMillis + 1L))
    }

    @Test
    fun remaining_time_counts_down_to_zero_and_stays_zero_when_inactive() {
        val s = session()

        assertEquals(30 * 60_000L, DeepFocusPolicy.remainingMillis(s, t0))
        assertEquals(15 * 60_000L, DeepFocusPolicy.remainingMillis(s, t0 + 15 * 60_000L))
        assertEquals(0L, DeepFocusPolicy.remainingMillis(s, s.endAtEpochMillis))
        assertEquals(0L, DeepFocusPolicy.remainingMillis(null, t0))
    }

    @Test
    fun session_beyond_the_four_hour_cap_is_corrupt_and_never_enforced() {
        val s = session(durationMillis = DeepFocusDuration.MAX_SESSION_MILLIS + 1L)

        assertNull(DeepFocusPolicy.sanitize(s, t0 + 60_000L))
        assertFalse(DeepFocusPolicy.isActive(s, t0 + 60_000L))
        assertFalse(
            DeepFocusPolicy.shouldBlock(true, s, blockedApp, t0 + 60_000L, ownPackage),
        )
    }

    @Test
    fun session_ending_before_it_starts_is_corrupt_and_never_enforced() {
        val s = DeepFocusSession(t0 + 1_000L, t0, setOf(blockedApp), emptySet())

        assertNull(DeepFocusPolicy.sanitize(s, t0))
        assertFalse(DeepFocusPolicy.shouldBlock(true, s, blockedApp, t0, ownPackage))
    }

    @Test
    fun session_starting_in_the_future_is_corrupt_and_never_enforced() {
        // Clock moved backwards after the session was stored: unblock rather than over-block.
        val s = session(startAt = t0 + 60_000L)

        assertNull(DeepFocusPolicy.sanitize(s, t0))
        assertFalse(DeepFocusPolicy.shouldBlock(true, s, blockedApp, t0, ownPackage))
    }

    @Test
    fun expired_session_never_blocks() {
        val s = session()

        assertFalse(DeepFocusPolicy.shouldBlock(true, s, blockedApp, s.endAtEpochMillis, ownPackage))
        assertFalse(DeepFocusPolicy.shouldBlock(true, s, blockedApp, s.endAtEpochMillis + 5_000L, ownPackage))
    }

    // ── Whitelist / blocked-list decisions ────────────────────────────────────

    @Test
    fun blocked_package_is_blocked_while_the_session_runs() {
        val s = session()

        assertTrue(DeepFocusPolicy.shouldBlock(true, s, blockedApp, t0 + 1_000L, ownPackage))
    }

    @Test
    fun package_outside_the_blocked_list_is_never_blocked() {
        val s = session()

        assertFalse(DeepFocusPolicy.shouldBlock(true, s, "com.productive.tool", t0 + 1_000L, ownPackage))
    }

    @Test
    fun whitelist_always_wins_over_the_blocked_list() {
        val s = session(allowed = setOf(blockedApp))

        assertFalse(DeepFocusPolicy.shouldBlock(true, s, blockedApp, t0 + 1_000L, ownPackage))
        // …and whitelisted apps are allowed even while a session runs.
        assertFalse(DeepFocusPolicy.shouldBlock(true, s, "com.any.other.app", t0 + 1_000L, ownPackage))
    }

    @Test
    fun master_switch_off_does_not_bypass_an_already_active_session() {
        val s = session()

        assertTrue(DeepFocusPolicy.shouldBlock(false, s, blockedApp, t0 + 1_000L, ownPackage))
    }

    @Test
    fun master_switch_off_does_not_block_after_the_session_expires() {
        val s = session()

        assertFalse(
            DeepFocusPolicy.shouldBlock(false, s, blockedApp, s.endAtEpochMillis, ownPackage),
        )
    }

    @Test
    fun no_session_never_blocks() {
        assertFalse(DeepFocusPolicy.shouldBlock(true, null, blockedApp, t0, ownPackage))
    }

    @Test
    fun blank_foreground_package_never_blocks() {
        val s = session()

        assertFalse(DeepFocusPolicy.shouldBlock(true, s, "", t0 + 1_000L, ownPackage))
        assertFalse(DeepFocusPolicy.shouldBlock(true, s, "   ", t0 + 1_000L, ownPackage))
    }

    // ── Incoming-call & essential-system exclusions ───────────────────────────

    @Test
    fun incoming_call_and_telecom_packages_are_never_blocked() {
        val s = session(blocked = setOf(blockedApp) + callPackages)

        callPackages.forEach { pkg ->
            assertFalse(
                "call path must stay available: $pkg",
                DeepFocusPolicy.shouldBlock(true, s, pkg, t0 + 1_000L, ownPackage),
            )
        }
    }

    @Test
    fun essential_system_surfaces_are_never_blocked_even_if_the_user_selected_them() {
        val essential = listOf(
            "android",
            "com.android.systemui",           // notification shade, recents, incoming-call UI
            "com.android.settings",           // system settings
            "com.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.miui.home",
        )
        val s = session(blocked = setOf(blockedApp) + essential)

        essential.forEach { pkg ->
            assertTrue(
                "essential must stay available: $pkg",
                DeepFocusPolicy.isEssentialSystemPackage(pkg, ownPackage),
            )
            assertFalse(
                DeepFocusPolicy.shouldBlock(true, s, pkg, t0 + 1_000L, ownPackage),
            )
        }
    }

    @Test
    fun launcher_suffixed_packages_are_never_blocked() {
        assertTrue(DeepFocusPolicy.isEssentialSystemPackage("com.example.custom.launcher", ownPackage))
        assertTrue(DeepFocusPolicy.isEssentialSystemPackage("org.example.home.launcher3", ownPackage))
        assertFalse(DeepFocusPolicy.isEssentialSystemPackage("com.example.launcherhelper", ownPackage))
    }

    @Test
    fun input_methods_are_never_blocked() {
        val imes = listOf(
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.example.phone.ime.flowing",
        )
        val s = session(blocked = setOf(blockedApp) + imes)

        imes.forEach { pkg ->
            assertTrue(DeepFocusPolicy.isLikelyInputMethod(pkg))
            assertFalse("keyboard must stay usable: $pkg", DeepFocusPolicy.shouldBlock(true, s, pkg, t0 + 1_000L, ownPackage))
        }
    }

    @Test
    fun this_apps_own_package_is_never_blocked() {
        val s = session(blocked = setOf(blockedApp, ownPackage))

        assertFalse(DeepFocusPolicy.shouldBlock(true, s, ownPackage, t0 + 1_000L, ownPackage))
        assertTrue(DeepFocusPolicy.isEssentialSystemPackage(ownPackage, ownPackage))
    }

    // ── Restart cleanup ─────────────────────────────────────────────────────

    @Test
    fun corrupt_session_state_cannot_produce_a_lockout() {
        val corrupt = DeepFocusSession(t0, t0, emptySet(), emptySet())

        assertNull(DeepFocusPolicy.sanitize(corrupt, t0))
        assertFalse(DeepFocusPolicy.shouldBlock(true, corrupt, blockedApp, t0, ownPackage))
        assertNotNull(DeepFocusPolicy.sanitize(session(), t0))
    }

    // ── Blocked / Always Allowed mutual exclusion (Bug B) ───────────────────

    @Test
    fun adding_to_blocked_removes_the_same_package_from_allowed() {
        val config = DeepFocusConfig(
            enabled = true,
            blockedPackages = setOf("com.a.app"),
            allowedPackages = setOf(blockedApp, "com.b.app"),
        )

        val next = DeepFocusPolicy.withBlockedPackages(config, setOf(blockedApp))

        assertEquals(setOf(blockedApp), next.blockedPackages)
        assertEquals(setOf("com.b.app"), next.allowedPackages)
    }

    @Test
    fun adding_to_allowed_removes_the_same_package_from_blocked() {
        val config = DeepFocusConfig(
            enabled = true,
            blockedPackages = setOf(blockedApp, "com.b.app"),
            allowedPackages = setOf("com.a.app"),
        )

        val next = DeepFocusPolicy.withAllowedPackages(config, setOf(blockedApp))

        assertEquals(setOf(blockedApp), next.allowedPackages)
        assertEquals(setOf("com.b.app"), next.blockedPackages)
    }

    @Test
    fun mutual_exclusion_helpers_never_produce_an_overlap() {
        val config = DeepFocusConfig(
            blockedPackages = setOf("com.a.app", "com.b.app"),
            allowedPackages = setOf("com.b.app", "com.c.app"),
        )

        val afterBlocked = DeepFocusPolicy.withBlockedPackages(config, setOf("com.c.app"))
        val afterAllowed = DeepFocusPolicy.withAllowedPackages(afterBlocked, setOf("com.a.app"))

        assertTrue((afterBlocked.blockedPackages intersect afterBlocked.allowedPackages).isEmpty())
        assertTrue((afterAllowed.blockedPackages intersect afterAllowed.allowedPackages).isEmpty())
        // Disabling/toggling one side off must not resurrect the other side.
        val toggledOff = DeepFocusPolicy.withAllowedPackages(afterAllowed, emptySet())
        assertEquals("com.c.app", toggledOff.blockedPackages.single())
    }

    @Test
    fun legacy_overlap_is_reconciled_with_allowed_winning() {
        val legacy = DeepFocusConfig(
            enabled = true,
            blockedPackages = setOf(blockedApp, "com.b.app"),
            allowedPackages = setOf(blockedApp),
        )

        val reconciled = DeepFocusPolicy.reconcileLegacyOverrides(legacy)

        assertEquals(setOf("com.b.app"), reconciled.blockedPackages)
        assertEquals(setOf(blockedApp), reconciled.allowedPackages)
        // Idempotent: reconciling a clean config changes nothing.
        assertEquals(reconciled, DeepFocusPolicy.reconcileLegacyOverrides(reconciled))
    }

    @Test
    fun legacy_session_overlap_never_blocks_the_allowed_package() {
        val legacySession = session(
            blocked = setOf(blockedApp, "com.b.app"),
            allowed = setOf(blockedApp),
        )

        val reconciled = DeepFocusPolicy.reconcileSessionOverrides(legacySession)

        assertEquals(setOf("com.b.app"), reconciled.blockedPackages)
        assertFalse(DeepFocusPolicy.shouldBlock(true, reconciled, blockedApp, t0 + 1_000L, ownPackage))
        assertTrue(DeepFocusPolicy.shouldBlock(true, reconciled, "com.b.app", t0 + 1_000L, ownPackage))
    }

    private val callPackages = listOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.systemui",
        "com.android.stk",
    )
}

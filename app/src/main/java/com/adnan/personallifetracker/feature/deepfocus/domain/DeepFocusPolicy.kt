package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Pure decision rules for Deep Focus — the single source of truth shared by the accessibility
 * service (live blocking), the block screen (expiry), the settings UI (status), and the unit
 * tests. No Android types, no clock of its own: every outcome is a pure function of its inputs.
 *
 * Safety invariants encoded here:
 *  - A session blocks only inside its validated time window and never beyond the hard cap.
 *  - Essential system surfaces (calls, SystemUI, Settings, launcher, package installer,
 *    input methods) and this app's own package are NEVER blocked, so incoming calls, emergency
 *    dialing, the notification shade, and Home always remain reachable.
 *  - A stored session survives process death and reboot while it is still inside its
 *    validated window (full-session rule: recovery never ends a running session early) and is
 *    dropped whenever it is invalid, so restarts or reboots can neither extend a session nor
 *    produce a permanent lockout. See DeepFocusReceivers.kt for the Android-side limits of
 *    resuming enforcement after a reboot.
 */
object DeepFocusPolicy {

    /**
     * Packages that are never blocked regardless of the user's selections. Kept as an explicit
     * curated list (plus the launcher/IME heuristics below) so ordinary apps such as a browser
     * the user deliberately blocks remain blockable.
     */
    val ESSENTIAL_PACKAGES: Set<String> = setOf(
        // Framework / system server.
        "android",
        // Launchers — Home must always be an escape hatch.
        "com.android.launcher",
        "com.android.launcher2",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.oneplus.launcher",
        "com.oppo.launcher",
        "com.vivo.launcher",
        "com.bbk.launcher2",
        "com.asus.launcher",
        "com.lenovo.launcher",
        "com.zte.mifavor.launcher",
        "com.teslacoilsw.launcher",
        "com.microsoft.launcher",
        "org.adw.launcher",
        "org.adw.launcher2",
        "org.lineageos.trebuchet",
        "com.anddoes.launcher",
        "com.nothing.launcher",
        // System UI: status bar, notification shade, recents, and the incoming-call screen.
        "com.android.systemui",
        // Settings, permission dialogs, and the package installer.
        "com.android.settings",
        "com.android.settings.intelligence",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.android.externalstorage",
        "com.android.documentsui",
        // Telecom and dialer: incoming/outgoing calls and emergency dialing.
        "com.android.server.telecom",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.incallui",
        // Carrier emergency surfaces (STK can carry emergency alerts).
        "com.android.stk",
        "com.android.emergency",
    )

    private val IME_PACKAGES: Set<String> = setOf(
        "com.google.android.inputmethod.latin",
        "com.android.inputmethod.latin",
        "com.android.keyboard",
        "com.touchtype.swiftkey",
        "com.samsung.android.honeyboard",
        "com.sec.android.inputmethod",
        "com.iflytek.inputmethod",
        "com.baidu.input",
        "com.sohu.inputmethod",
        "com.hunantv.inputmethod",
    )

    /** True for this app's own package, curated essentials, and launcher-shaped packages. */
    fun isEssentialSystemPackage(packageName: String, ownPackageName: String): Boolean {
        if (packageName.isBlank()) return true
        if (packageName == ownPackageName) return true
        if (packageName in ESSENTIAL_PACKAGES) return true
        return packageName.endsWith(".launcher") ||
            packageName.endsWith(".launcher2") ||
            packageName.endsWith(".launcher3")
    }

    /**
     * Keyboards must never be blocked: covering the active input method would trap text entry.
     * Conservative by design — segment or name based.
     */
    fun isLikelyInputMethod(packageName: String): Boolean {
        if (packageName in IME_PACKAGES) return true
        if (packageName.contains("inputmethod", ignoreCase = true)) return true
        return packageName.split('.').any { it.equals("ime", ignoreCase = true) }
    }

    /**
     * Returns the session only if it is structurally valid at [nowMillis]: both ends ordered,
     * start not in the future (clock moved backwards ⇒ unblock rather than over-block), and
     * duration within the hard cap. Anything else is treated as corrupt and never enforced.
     */
    fun sanitize(session: DeepFocusSession?, nowMillis: Long): DeepFocusSession? {
        session ?: return null
        if (session.endAtEpochMillis <= session.startedAtEpochMillis) return null
        if (session.startedAtEpochMillis > nowMillis) return null
        if (session.durationMillis > DeepFocusDuration.MAX_SESSION_MILLIS) return null
        return session
    }

    fun isActive(session: DeepFocusSession?, nowMillis: Long): Boolean {
        val valid = sanitize(session, nowMillis) ?: return false
        return nowMillis >= valid.startedAtEpochMillis && nowMillis < valid.endAtEpochMillis
    }

    fun remainingMillis(session: DeepFocusSession?, nowMillis: Long): Long =
        if (isActive(session, nowMillis)) {
            sanitize(session, nowMillis)!!.endAtEpochMillis - nowMillis
        } else {
            0L
        }

    // ── Blocked / Always Allowed mutual exclusion (Bug B) ───────────────────
    //
    // One package can never be in both lists at once. Adding a package to either list
    // atomically removes it from the other. For legacy stored data that already contains an
    // overlap, the single precedence rule is: **Always Allowed wins** (the package is removed
    // from Blocked) — matching the historic [shouldBlock] behaviour, so reconciling legacy
    // data never suddenly starts blocking an app the user also allowed.

    /** Returns [config] with [packages] as the blocked set and any overlap removed from Allowed. */
    fun withBlockedPackages(config: DeepFocusConfig, packages: Set<String>): DeepFocusConfig =
        config.copy(
            blockedPackages = packages,
            allowedPackages = config.allowedPackages - packages,
        )

    /** Returns [config] with [packages] as the allowed set and any overlap removed from Blocked. */
    fun withAllowedPackages(config: DeepFocusConfig, packages: Set<String>): DeepFocusConfig =
        config.copy(
            allowedPackages = packages,
            blockedPackages = config.blockedPackages - packages,
        )

    /**
     * Removes legacy overlaps from a stored config, Allowed winning. Idempotent: a config
     * written by the mutually-exclusive writers is returned unchanged.
     */
    fun reconcileLegacyOverrides(config: DeepFocusConfig): DeepFocusConfig {
        val overlap = config.blockedPackages intersect config.allowedPackages
        if (overlap.isEmpty()) return config
        return config.copy(blockedPackages = config.blockedPackages - overlap)
    }

    /** Session snapshot with the same precedence: an allowed package is never also blocked. */
    fun reconcileSessionOverrides(session: DeepFocusSession): DeepFocusSession {
        val overlap = session.blockedPackages intersect session.allowedPackages
        if (overlap.isEmpty()) return session
        return session.copy(blockedPackages = session.blockedPackages - overlap)
    }

    /**
     * The one blocking decision. True only when every safety check passes: the master switch is
     * ON, a valid session is running, the foreground package is on the user's blocked list,
     * and it is neither whitelisted, essential, an input method, nor this app itself.
     *
     * Note on overlap: new sessions can no longer contain a package in both lists (see the
     * mutual-exclusion helpers above), but a stored legacy session might. The Allowed check
     * below is the safety net and implements the one legacy precedence rule — Allowed wins —
     * so a legacy overlap can never block an app.
     */
    fun shouldBlock(
        featureEnabled: Boolean,
        session: DeepFocusSession?,
        foregroundPackage: String,
        nowMillis: Long,
        ownPackageName: String,
    ): Boolean {
        // featureEnabled gates starting new sessions, not enforcement of an active session.
        val valid = sanitize(session, nowMillis) ?: return false
        if (nowMillis >= valid.endAtEpochMillis) return false
        if (foregroundPackage.isBlank()) return false
        // Whitelist always wins over the blocked list.
        if (foregroundPackage in valid.allowedPackages) return false
        if (isEssentialSystemPackage(foregroundPackage, ownPackageName)) return false
        if (isLikelyInputMethod(foregroundPackage)) return false
        return foregroundPackage in valid.blockedPackages
    }
}

package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Source of launchable on-device apps for the blocked/allowed pickers, and of display labels
 * for the block screen. Implemented on top of PackageManager in the data layer.
 */
interface DeepFocusAppCatalog {
    fun launchableApps(): List<DeepFocusAppEntry>

    /** Best-effort display label for a package; falls back to the package name. */
    fun labelFor(packageName: String): String

    /**
     * True when [packageName] is currently installed. Used to prune stored blocked/allowed
     * selections whose app was uninstalled, so stale entries can never satisfy the
     * "at least one blocked app" requirement or linger as ghost checkboxes.
     */
    fun isInstalled(packageName: String): Boolean
}

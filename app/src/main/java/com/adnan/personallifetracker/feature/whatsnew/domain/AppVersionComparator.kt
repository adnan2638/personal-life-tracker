package com.adnan.personallifetracker.feature.whatsnew.domain

/**
 * Pure semantic-ish version parsing and comparison (`major.minor.patch[...]`).
 *
 * Strips optional build metadata (`+...`) and pre-release suffixes (`-...`) from numeric
 * segments so Android `versionName` strings such as `"0.2.0"` or `"0.2.0-debug"` compare
 * deterministically without throwing on unusual suffixes.
 */
object AppVersionComparator {

    fun parseSegments(version: String): List<Int>? {
        val cleaned = version.trim()
            .substringBefore('+')
            .substringBefore('-')
            .trim()
        if (cleaned.isEmpty()) return null

        val parts = cleaned.split('.')
        val numbers = parts.map { part ->
            val trimmed = part.trim()
            if (trimmed.isEmpty()) return null
            trimmed.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        }
        return numbers.ifEmpty { null }
    }

    /**
     * Compares [candidate] against [baseline]:
     *  - `> 0` when [candidate] is newer than [baseline]
     *  - `0` when versions represent the same numeric release (e.g. `"0.2"` == `"0.2.0"`)
     *  - `< 0` when [candidate] is older than [baseline]
     *  - `null` if either string cannot be parsed into numeric version segments
     */
    fun compare(candidate: String, baseline: String): Int? {
        val left = parseSegments(candidate) ?: return null
        val right = parseSegments(baseline) ?: return null
        val maxLen = maxOf(left.size, right.size)
        for (i in 0 until maxLen) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    /**
     * True strictly when both versions are valid numeric version strings and [candidate] > [baseline].
     */
    fun isNewer(candidate: String, baseline: String): Boolean {
        val cmp = compare(candidate, baseline) ?: return false
        return cmp > 0
    }
}

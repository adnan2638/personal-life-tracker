package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Starts a new restriction session. Requires the master switch to be ON and snapshots the
 * current blocked/allowed sets into the session. The duration is capped by construction:
 * [DeepFocusDuration.durationMillis] never exceeds [DeepFocusDuration.MAX_SESSION_MILLIS].
 *
 * There is intentionally no use case for ending a session early: a session ends only at its
 * configured completion time (or is dropped as invalid), which is what the full-session
 * requirement demands.
 */
class StartDeepFocusSessionUseCase(
    private val repository: DeepFocusRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(duration: DeepFocusDuration): DeepFocusSession {
        val config = repository.getConfig()
        require(config.enabled) { "Deep Focus is turned off." }
        require(config.blockedPackages.isNotEmpty()) {
            "Select at least one app to block before starting a session."
        }
        val start = nowMillis()
        // Snapshot defensively reconciled (Bug B): even if a legacy stored config somehow
        // contained an overlap, the running session never blocks an allowed package.
        val session = DeepFocusPolicy.reconcileSessionOverrides(
            DeepFocusSession(
                startedAtEpochMillis = start,
                endAtEpochMillis = start + duration.durationMillis,
                blockedPackages = config.blockedPackages,
                allowedPackages = config.allowedPackages,
            ),
        )
        repository.saveSession(session)
        return session
    }
}

/**
 * Recovery used after app restarts, process death, and reboots: any stored session that is no
 * longer active (expired, corrupt, or from the future) is cleared the moment the app or
 * service comes up, and an unexpired session is PRESERVED with its original end time so a
 * full session stays full — it still ends automatically at its validated end time.
 *
 * Returns true when a stale session was cleared (callers use that to drop a leftover status
 * notification), false when the stored state was already clean or a session is still running.
 */
class RevalidateDeepFocusSessionUseCase(
    private val repository: DeepFocusRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(): Boolean {
        val session = repository.getSession() ?: return false
        if (DeepFocusPolicy.isActive(session, nowMillis())) return false
        repository.clearSession()
        return true
    }
}

package com.adnan.personallifetracker.feature.deepfocus.domain

/**
 * Starts a new restriction session. Requires the master switch to be ON and snapshots the
 * current blocked/allowed sets into the session. The duration is capped by construction:
 * [DeepFocusDuration.durationMillis] never exceeds [DeepFocusDuration.MAX_SESSION_MILLIS].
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
        val session = DeepFocusSession(
            startedAtEpochMillis = start,
            endAtEpochMillis = start + duration.durationMillis,
            blockedPackages = config.blockedPackages,
            allowedPackages = config.allowedPackages,
        )
        repository.saveSession(session)
        return session
    }
}

/** Explicit emergency/manual exit: clears the session and returns the device to normal use. */
class EndDeepFocusSessionUseCase(
    private val repository: DeepFocusRepository,
) {
    suspend operator fun invoke() {
        repository.clearSession()
    }
}

/**
 * App-restart cleanup: any stored session that is no longer active (expired, corrupt, or from
 * the future) is cleared the moment the app or service comes up. An unexpired session keeps
 * running — it still ends automatically at its validated end time.
 */
class RevalidateDeepFocusSessionUseCase(
    private val repository: DeepFocusRepository,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke() {
        val session = repository.getSession() ?: return
        if (!DeepFocusPolicy.isActive(session, nowMillis())) {
            repository.clearSession()
        }
    }
}

/**
 * Reboot cleanup: sessions never survive a reboot (see [DeepFocusPolicy.sessionAfterReboot]),
 * so the device can never come back up locked. Configuration (enabled/blocked/allowed) is
 * intentionally preserved.
 */
class ClearDeepFocusSessionOnBootUseCase(
    private val repository: DeepFocusRepository,
) {
    suspend operator fun invoke() {
        repository.clearSession()
    }
}

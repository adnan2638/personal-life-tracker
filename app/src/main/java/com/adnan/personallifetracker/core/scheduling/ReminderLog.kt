package com.adnan.personallifetracker.core.scheduling

import android.util.Log

/**
 * Single log tag for the reminder pipeline.
 *
 * The tag is intentionally stable so a device log can be filtered with
 * `adb logcat -s PLTReminders` while tracing:
 * requested -> scheduled -> alarm received -> notification posted.
 */
internal object ReminderLog {
    private const val TAG = "PLTReminders"

    fun d(message: String) {
        Log.d(TAG, message)
    }

    fun w(message: String, error: Throwable? = null) {
        if (error == null) Log.w(TAG, message) else Log.w(TAG, message, error)
    }

    fun e(message: String, error: Throwable? = null) {
        if (error == null) Log.e(TAG, message) else Log.e(TAG, message, error)
    }
}
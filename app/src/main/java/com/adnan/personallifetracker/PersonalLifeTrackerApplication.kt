package com.adnan.personallifetracker

import android.app.Application
import com.adnan.personallifetracker.core.scheduling.ReminderLog
import com.adnan.personallifetracker.core.scheduling.ReminderStartupCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class PersonalLifeTrackerApplication : Application() {

    @Inject lateinit var reminderStartupCoordinator: ReminderStartupCoordinator

    override fun onCreate() {
        super.onCreate()
        // Re-derives every reminder alarm from Room and enqueues the periodic health check.
        // Reminders are derived from stored state only; nothing here infers user activity.
        ReminderLog.d("Application started; initializing reminder scheduler")
        reminderStartupCoordinator.start()
    }
}

package com.adnan.personallifetracker.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.adnan.personallifetracker.feature.pomodoro.domain.CompletePomodoroIfDueUseCase
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroAlarmScheduler
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroNotifier
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroRepository
import com.adnan.personallifetracker.feature.pomodoro.domain.PomodoroSessionType
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Singleton
class AndroidPomodoroAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : PomodoroAlarmScheduler {

    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(endAtMillis: Long, sessionType: PomodoroSessionType) {
        val manager = alarmManager ?: return
        val pi = buildPendingIntent()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        if (canExact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMillis, pi)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMillis, pi)
        }
    }

    override fun cancel() {
        alarmManager?.cancel(buildPendingIntent())
    }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(context, PomodoroAlarmReceiver::class.java).apply {
            action = ACTION_POMODORO_EXPIRED
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_POMODORO_EXPIRED = "com.adnan.personallifetracker.ACTION_POMODORO_EXPIRED"
        private const val REQUEST_CODE = 90402
    }
}

@AndroidEntryPoint
class PomodoroAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: PomodoroRepository
    @Inject lateinit var alarmScheduler: PomodoroAlarmScheduler
    @Inject lateinit var notifier: PomodoroNotifier

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AndroidPomodoroAlarmScheduler.ACTION_POMODORO_EXPIRED) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val completeIfDue = CompletePomodoroIfDueUseCase(
                    repository = repository,
                    alarmScheduler = alarmScheduler,
                    notifier = notifier,
                )
                completeIfDue(forceFromAlarm = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

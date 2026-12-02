package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.CardStorage
import com.example.data.SettingsStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val settings = SettingsStorage(appContext).load()
        if (!settings.reminderEnabled) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val cards = runCatching { CardStorage(appContext).loadAllCards() }
                    .getOrDefault(emptyList())
                ReminderNotificationHelper.showReminderNotification(
                    context = appContext,
                    isTest = false,
                    cards = cards,
                    skipWhenCompletedOverride = settings.reminderSkipWhenCompleted,
                )
                DailyReminderScheduler.scheduleDailyReminder(
                    context = appContext,
                    hour = settings.reminderHour,
                    minute = settings.reminderMinute,
                    forceTomorrow = true,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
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
        if (!settings.reminderEnabled) {
            Log.i("DailyReminderReceiver", "Reminder disabled in settings; ignoring alarm")
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val cards = runCatching { CardStorage(appContext).loadAllCards() }
                    .getOrDefault(emptyList())
                val shown = ReminderNotificationHelper.showReminderNotification(
                    context = appContext,
                    isTest = false,
                    cards = cards,
                    skipWhenCompletedOverride = settings.reminderSkipWhenCompleted,
                )
                Log.i("DailyReminderReceiver", "Reminder alarm handled (shown=$shown, cards=${cards.size})")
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

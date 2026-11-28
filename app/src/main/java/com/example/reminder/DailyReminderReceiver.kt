package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsStorage

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val settings = SettingsStorage(context).load()
        if (!settings.reminderEnabled) return

        ReminderNotificationHelper.showReminderNotification(context, isTest = false)
        DailyReminderScheduler.scheduleDailyReminder(
            context = context,
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            forceTomorrow = true,
        )
    }
}

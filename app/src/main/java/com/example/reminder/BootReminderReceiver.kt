package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsStorage

class BootReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val settings = SettingsStorage(context).load()
            if (settings.reminderEnabled) {
                DailyReminderScheduler.scheduleDailyReminder(
                    context = context,
                    hour = settings.reminderHour,
                    minute = settings.reminderMinute,
                )
            }
        }
    }
}

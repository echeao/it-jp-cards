package com.example.reminder

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.SettingsStorage

class BootReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isSupportedAction = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (!isSupportedAction) return

        val appContext = context.applicationContext
        val settings = SettingsStorage(appContext).load()
        if (settings.reminderEnabled) {
            Log.i(TAG, "Rescheduling daily reminder on $action")
            DailyReminderScheduler.scheduleDailyReminder(
                context = appContext,
                hour = settings.reminderHour,
                minute = settings.reminderMinute,
            )
        }
    }

    companion object {
        private const val TAG = "BootReminderReceiver"
    }
}

package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.AlarmManagerCompat
import com.example.MainActivity
import java.util.Calendar
import java.util.Locale

object DailyReminderScheduler {

    private const val TAG = "DailyReminderScheduler"
    private const val REQUEST_CODE = 20261
    private const val SHOW_APP_REQUEST_CODE = 20262

    internal fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        forceTomorrow: Boolean = false,
    ): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val trigger = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || !after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return trigger.timeInMillis
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.applicationContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return AlarmManagerCompat.canScheduleExactAlarms(alarmManager)
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun scheduleDailyReminder(
        context: Context,
        hour: Int,
        minute: Int,
        forceTomorrow: Boolean = false,
    ) {
        val appContext = context.applicationContext
        ReminderNotificationHelper.ensureChannel(appContext)

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return

        val pendingIntent = buildPendingIntent(appContext)
        alarmManager.cancel(pendingIntent)

        val triggerMillis = computeNextTriggerMillis(
            hour = hour,
            minute = minute,
            forceTomorrow = forceTomorrow,
        )

        if (AlarmManagerCompat.canScheduleExactAlarms(alarmManager)) {
            val scheduledExact = runCatching {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(
                    triggerMillis,
                    buildShowAppPendingIntent(appContext),
                )
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            }.onFailure { error ->
                Log.w(TAG, "setAlarmClock failed, falling back to setAndAllowWhileIdle", error)
            }.isSuccess
            if (scheduledExact) {
                Log.i(TAG, "Scheduled exact AlarmClock reminder at ${formatTime(hour, minute)} (ts=$triggerMillis)")
                return
            }
        } else {
            Log.w(TAG, "Exact alarm permission not granted; falling back to inexact setAndAllowWhileIdle")
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerMillis,
            pendingIntent,
        )
        Log.i(TAG, "Scheduled inexact reminder at ${formatTime(hour, minute)} (ts=$triggerMillis)")
    }

    fun cancelDailyReminder(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(buildPendingIntent(appContext))
        Log.i(TAG, "Cancelled daily reminder alarm")
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildShowAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            SHOW_APP_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

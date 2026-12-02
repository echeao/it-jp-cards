package com.example.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppLocaleManager
import com.example.data.CardJsonCodec
import com.example.data.SettingsStorage
import com.example.model.StudyCard
import com.example.viewmodel.StudyCardOperations
import com.example.widget.LauncherShortcutsManager

data class SmartReminderSnapshot(
    val todayTotal: Int,
    val todayMastered: Int,
    val dueCount: Int,
    val mistakeCount: Int,
    val streakDays: Int,
    val shouldSkip: Boolean,
    val opensDueReview: Boolean,
) {
    val todayPending: Int
        get() = (todayTotal - todayMastered).coerceAtLeast(0)

    val isTodayCompleted: Boolean
        get() = todayTotal > 0 && todayPending == 0
}

object ReminderNotificationHelper {

    const val CHANNEL_ID = "daily_study_reminder"
    private const val NOTIFICATION_ID = 1001

    private fun localizedContext(context: Context): Context {
        val appLanguage = runCatching { SettingsStorage(context).load().appLanguage }
            .getOrDefault(com.example.model.AppLanguage.SYSTEM)
        return AppLocaleManager.localizedContext(context, appLanguage)
    }

    /**
     * 纯函数评估每日智能提醒快照：
     * - 统计今日进度、SRS 到期张数、错题数与连续学习天数；
     * - 开启「今日达标且无到期时免打扰」且非测试通知时，若今日已有词卡全部掌握且无到期复习则静默跳过；
     * - 若存在 SRS 到期词卡，点击通知直接深链进入到期专享复习队列。
     */
    fun evaluateSmartReminder(
        cards: List<StudyCard>,
        todayDate: String = CardJsonCodec.todayDateString(),
        skipWhenCompleted: Boolean = true,
        isTest: Boolean = false,
    ): SmartReminderSnapshot {
        val todayCards = cards.filter { it.createdDate == todayDate }
        val todayTotal = todayCards.size
        val todayMastered = todayCards.count { it.isMastered }
        val dueCards = StudyCardOperations.computeDueReviewCards(cards, todayDate)
        val dueCount = dueCards.size
        val mistakeCount = cards.count { it.wrongCount > 0 }
        val weeklyStats = StudyCardOperations.computeWeeklyStats(cards, todayDate)
        val allTodayDone = todayTotal > 0 && todayMastered >= todayTotal
        val shouldSkip = !isTest && skipWhenCompleted && allTodayDone && dueCount == 0
        return SmartReminderSnapshot(
            todayTotal = todayTotal,
            todayMastered = todayMastered,
            dueCount = dueCount,
            mistakeCount = mistakeCount,
            streakDays = weeklyStats.weeklyStreakDays,
            shouldSkip = shouldSkip,
            opensDueReview = dueCount > 0,
        )
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val localized = localizedContext(context)
            val channel = NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = localized.getString(R.string.notification_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun buildNotificationContent(
        localized: Context,
        snapshot: SmartReminderSnapshot,
        isTest: Boolean,
    ): Pair<String, String> {
        val testPrefix = if (isTest) localized.getString(R.string.notification_test_prefix) else ""
        return when {
            snapshot.dueCount > 0 -> {
                val title = testPrefix + localized.getString(R.string.notification_title_due, snapshot.dueCount)
                val body = when {
                    snapshot.streakDays > 0 && snapshot.todayPending > 0 -> localized.getString(
                        R.string.notification_body_due_pending_streak,
                        snapshot.dueCount,
                        snapshot.todayPending,
                        snapshot.streakDays,
                    )
                    snapshot.streakDays > 0 -> localized.getString(
                        R.string.notification_body_due_streak,
                        snapshot.dueCount,
                        snapshot.streakDays,
                    )
                    snapshot.todayPending > 0 -> localized.getString(
                        R.string.notification_body_due_pending,
                        snapshot.dueCount,
                        snapshot.todayPending,
                    )
                    else -> localized.getString(R.string.notification_body_due, snapshot.dueCount)
                }
                title to body
            }
            snapshot.todayPending > 0 -> {
                val title = testPrefix + localized.getString(
                    R.string.notification_title_today_pending,
                    snapshot.todayPending,
                    snapshot.todayTotal,
                )
                val body = if (snapshot.streakDays > 0) {
                    localized.getString(
                        R.string.notification_body_today_pending_streak,
                        snapshot.todayPending,
                        snapshot.streakDays,
                    )
                } else {
                    localized.getString(R.string.notification_body_today_pending, snapshot.todayPending)
                }
                title to body
            }
            isTest && snapshot.isTodayCompleted -> {
                val title = localized.getString(R.string.notification_title_test)
                val body = localized.getString(
                    R.string.notification_body_completed_preview,
                    snapshot.todayMastered,
                    snapshot.todayTotal,
                )
                title to body
            }
            else -> {
                val title = localized.getString(
                    if (isTest) R.string.notification_title_test else R.string.notification_title_daily,
                )
                val body = if (snapshot.streakDays > 0) {
                    localized.getString(R.string.notification_body_daily_streak, snapshot.streakDays)
                } else {
                    localized.getString(R.string.notification_body_daily)
                }
                title to body
            }
        }
    }

    fun showReminderNotification(
        context: Context,
        isTest: Boolean = false,
        cards: List<StudyCard>? = null,
        skipWhenCompletedOverride: Boolean? = null,
    ): Boolean {
        if (!hasNotificationPermission(context)) {
            Log.w("ReminderNotification", "Skipped notification: missing POST_NOTIFICATIONS or notifications disabled")
            return false
        }

        val skipWhenCompleted = skipWhenCompletedOverride ?: runCatching {
            SettingsStorage(context).load().reminderSkipWhenCompleted
        }.getOrDefault(true)
        val snapshot = evaluateSmartReminder(
            cards = cards.orEmpty(),
            skipWhenCompleted = skipWhenCompleted,
            isTest = isTest,
        )
        if (snapshot.shouldSkip) {
            Log.i("ReminderNotification", "Silently skipped: today completed and no due cards")
            return true
        }

        ensureChannel(context)
        val localized = localizedContext(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            if (snapshot.opensDueReview) {
                action = LauncherShortcutsManager.ACTION_REMINDER_OPEN_DUE
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val requestCode = if (snapshot.opensDueReview) 1002 else 1001
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val (title, body) = buildNotificationContent(
            localized = localized,
            snapshot = snapshot,
            isTest = isTest,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_card)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrElse { false }
    }
}

package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppLocaleManager
import com.example.data.CardJsonCodec
import com.example.data.SettingsStorage
import com.example.model.StudyCard
import com.example.viewmodel.StudyCardOperations
import java.io.File

/**
 * 桌面小组件（今日一词 · 学习进度）：
 * - 零额外第三方依赖，纯原生 RemoteViews 实现
 * - 自动适配系统深/浅色（Tokyo Tech Stationery 视觉语言）
 * - 支持「换一词」原地轮播与点击直达应用内对应词卡
 */
class DailyStudyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId, advanceCard = false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_CARD) {
            val manager = AppWidgetManager.getInstance(context)
            val targetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                updateSingleWidget(context, manager, targetId, advanceCard = true)
            } else {
                val ids = manager.getAppWidgetIds(ComponentName(context, DailyStudyWidgetProvider::class.java))
                for (id in ids) {
                    updateSingleWidget(context, manager, id, advanceCard = true)
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (id in appWidgetIds) {
            editor.remove(indexKey(id))
        }
        editor.apply()
    }

    companion object {
        const val ACTION_NEXT_CARD = "com.example.widget.ACTION_NEXT_CARD"
        const val EXTRA_WIDGET_CARD_ID = "extra_widget_card_id"

        private const val CARDS_FILE_NAME = "study_cards.json"
        private const val WIDGET_PREFS = "it_jp_cards_widget_prefs"

        private fun indexKey(widgetId: Int): String = "widget_card_index_$widgetId"

        /**
         * 通知桌面所有已添加的小组件刷新最新进度与词卡内容。
         */
        fun requestWidgetUpdate(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                val component = ComponentName(appContext, DailyStudyWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                for (id in ids) {
                    updateSingleWidget(appContext, manager, id, advanceCard = false)
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            advanceCard: Boolean,
        ) {
            val allCards = loadStoredCardsSync(context)
            val settings = SettingsStorage(context).load()
            val todayDate = CardJsonCodec.todayDateString()
            val todayCards = allCards.filter { it.createdDate == todayDate }
            val todayMastered = todayCards.count { it.isMastered }
            val dueCards = StudyCardOperations.computeDueReviewCards(allCards, todayDate)

            val candidatePool = buildCandidatePool(
                allCards = allCards,
                todayCards = todayCards,
                dueCards = dueCards,
            )

            val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            val savedIndex = prefs.getInt(indexKey(appWidgetId), 0).coerceAtLeast(0)
            val nextIndex = if (candidatePool.isEmpty()) {
                0
            } else if (advanceCard) {
                (savedIndex + 1) % candidatePool.size
            } else {
                savedIndex % candidatePool.size
            }
            if (advanceCard) {
                prefs.edit().putInt(indexKey(appWidgetId), nextIndex).apply()
            }

            val featuredCard = candidatePool.getOrNull(nextIndex)
            val localized = AppLocaleManager.localizedContext(context, settings.appLanguage)
            val views = RemoteViews(context.packageName, R.layout.widget_daily_study)
            views.setTextViewText(R.id.widget_next_button, localized.getString(R.string.widget_next_card))

            // 1. 顶栏进度与到期徽章
            if (todayCards.isNotEmpty()) {
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_progress_format, todayMastered, todayCards.size),
                )
                val percent = (todayMastered * 100) / todayCards.size
                views.setProgressBar(R.id.widget_progress_bar, 100, percent, false)
            } else if (allCards.isNotEmpty()) {
                val totalMastered = allCards.count { it.isMastered }
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_total_progress_format, totalMastered, allCards.size),
                )
                val percent = (totalMastered * 100) / allCards.size
                views.setProgressBar(R.id.widget_progress_bar, 100, percent, false)
            } else {
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_default_progress),
                )
                views.setProgressBar(R.id.widget_progress_bar, 100, 0, false)
            }

            if (dueCards.isNotEmpty()) {
                views.setViewVisibility(R.id.widget_due_badge, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_due_badge,
                    localized.getString(R.string.widget_due_format, dueCards.size),
                )
            } else {
                views.setViewVisibility(R.id.widget_due_badge, View.GONE)
            }

            // 2. 精选词卡内容
            if (featuredCard != null) {
                val categoryText = when {
                    StudyCardOperations.isDueForReview(featuredCard, todayDate) ->
                        localized.getString(R.string.widget_category_due, featuredCard.category)
                    featuredCard.isMastered ->
                        localized.getString(R.string.widget_category_mastered, featuredCard.category)
                    else ->
                        localized.getString(R.string.widget_category_pending, featuredCard.category)
                }
                views.setTextViewText(R.id.widget_category, categoryText)
                views.setTextViewText(R.id.widget_term, featuredCard.targetTerm)
                if (settings.showKana && featuredCard.kanaReading.isNotBlank()) {
                    views.setViewVisibility(R.id.widget_kana, View.VISIBLE)
                    views.setTextViewText(R.id.widget_kana, featuredCard.kanaReading)
                } else {
                    views.setViewVisibility(R.id.widget_kana, View.GONE)
                }
                views.setTextViewText(R.id.widget_meaning, featuredCard.meaningCn)
                views.setViewVisibility(
                    R.id.widget_next_button,
                    if (candidatePool.size > 1) View.VISIBLE else View.GONE,
                )
            } else {
                views.setTextViewText(R.id.widget_category, localized.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_term, localized.getString(R.string.widget_empty_title))
                views.setViewVisibility(R.id.widget_kana, View.GONE)
                views.setTextViewText(R.id.widget_meaning, localized.getString(R.string.widget_empty_subtitle))
                views.setViewVisibility(R.id.widget_next_button, View.GONE)
            }

            // 3. 点击主体打开应用并直达对应词卡
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (featuredCard != null) {
                    putExtra(EXTRA_WIDGET_CARD_ID, featuredCard.id)
                }
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)

            // 4. 点击「换一词」原地切换推荐词条
            val nextIntent = Intent(context, DailyStudyWidgetProvider::class.java).apply {
                action = ACTION_NEXT_CARD
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val nextPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 2,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_next_button, nextPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        internal fun buildCandidatePool(
            allCards: List<StudyCard>,
            todayCards: List<StudyCard>,
            dueCards: List<StudyCard>,
        ): List<StudyCard> {
            val ordered = LinkedHashMap<String, StudyCard>()
            // 优先：今日待学 → 到期复习 → 今日其余 → 全部历史
            todayCards.filterNot { it.isMastered }.forEach { ordered[it.id] = it }
            dueCards.forEach { ordered.putIfAbsent(it.id, it) }
            todayCards.forEach { ordered.putIfAbsent(it.id, it) }
            if (ordered.isEmpty()) {
                allCards.take(12).forEach { ordered.putIfAbsent(it.id, it) }
            }
            return ordered.values.toList()
        }

        private fun loadStoredCardsSync(context: Context): List<StudyCard> {
            val file = File(context.applicationContext.filesDir, CARDS_FILE_NAME)
            if (!file.exists()) return emptyList()
            val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
            if (raw.isBlank()) return emptyList()
            return runCatching { CardJsonCodec.decodeStoredCards(raw) }
                .getOrElse { emptyList() }
                .sortedByDescending { it.createdAtMillis }
        }
    }
}

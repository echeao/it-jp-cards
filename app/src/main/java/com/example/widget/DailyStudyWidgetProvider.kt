package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppLocaleManager
import com.example.data.AppSettings
import com.example.data.CardJsonCodec
import com.example.data.CardStorage
import com.example.data.SettingsStorage
import com.example.data.shortLabelRes
import com.example.model.StudyCard
import com.example.viewmodel.StudyCardOperations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * 桌面小部件（Tokyo Tech Stationery × HyperOS 4 自适应学习卡）：
 * - 零新增第三方依赖，纯原生 RemoteViews 实现
 * - 单组件拖拽自适应三档布局：2×2 紧凑卡 / 4×2 黄金卡 / 4×3+ 含例句与备注沉浸大卡
 * - 支持原地「主动回忆遮罩揭晓」「一键已掌握（直写 SRS 曲线）」「星标收藏」「离线真人发音」「上下换词」
 * - 支持 Android 8.0+ 一键钉选至桌面（requestPinAppWidget）及成功回调广播
 */
class DailyStudyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val nowMillis = System.currentTimeMillis()
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(
                context = context,
                appWidgetManager = appWidgetManager,
                appWidgetId = appWidgetId,
                step = 0,
                allowAutoRotate = true,
                nowMillis = nowMillis,
            )
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidget(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetId = appWidgetId,
            step = 0,
            allowAutoRotate = false,
            overrideOptions = newOptions,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val manager = AppWidgetManager.getInstance(context) ?: return
        val targetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val targetCardId = intent.getStringExtra(EXTRA_WIDGET_CARD_ID).orEmpty().trim()

        when (action) {
            ACTION_NEXT_CARD -> {
                applyToTargets(context, manager, targetId) { id ->
                    updateSingleWidget(
                        context = context,
                        appWidgetManager = manager,
                        appWidgetId = id,
                        step = 1,
                        resetReveal = true,
                        markRotatedNow = true,
                    )
                }
            }

            ACTION_PREV_CARD -> {
                applyToTargets(context, manager, targetId) { id ->
                    updateSingleWidget(
                        context = context,
                        appWidgetManager = manager,
                        appWidgetId = id,
                        step = -1,
                        resetReveal = true,
                        markRotatedNow = true,
                    )
                }
            }

            ACTION_REVEAL_MEANING -> {
                applyToTargets(context, manager, targetId) { id ->
                    val current = WidgetStateStore.loadInstanceState(context, id)
                    WidgetStateStore.saveInstanceState(
                        context,
                        id,
                        current.copy(isMeaningRevealed = true),
                    )
                    updateSingleWidget(
                        context = context,
                        appWidgetManager = manager,
                        appWidgetId = id,
                        step = 0,
                    )
                }
            }

            ACTION_TOGGLE_MASTERED -> {
                if (targetCardId.isEmpty()) return
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val todayDate = CardJsonCodec.todayDateString()
                        val storage = CardStorage(context)
                        var didMutate = false
                        var becameMastered = false
                        storage.mutateCardsAtomically { cards ->
                            val idx = cards.indexOfFirst { it.id == targetCardId }
                            if (idx < 0) return@mutateCardsAtomically cards to false
                            val old = cards[idx]
                            val updatedCard = if (!old.isMastered) {
                                becameMastered = true
                                StudyCardOperations.scheduleOnMastered(old, todayDate)
                            } else {
                                StudyCardOperations.scheduleOnPendingOrWrong(
                                    card = old,
                                    todayDate = todayDate,
                                    incrementWrong = false,
                                )
                            }
                            didMutate = true
                            val nextList = cards.toMutableList().apply { set(idx, updatedCard) }
                            nextList to true
                        }
                        if (didMutate) {
                            SettingsStorage(context).bumpWidgetCardsMutationSeq()
                            if (becameMastered && targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                val prev = WidgetStateStore.loadInstanceState(context, targetId)
                                WidgetStateStore.saveInstanceState(
                                    context,
                                    targetId,
                                    prev.copy(
                                        currentCardId = "",
                                        isMeaningRevealed = false,
                                        lastAutoRotateAtMillis = System.currentTimeMillis(),
                                    ),
                                )
                            }
                            requestWidgetUpdate(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_TOGGLE_FAVORITE -> {
                if (targetCardId.isEmpty()) return
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val storage = CardStorage(context)
                        var didMutate = false
                        storage.mutateCardsAtomically { cards ->
                            val idx = cards.indexOfFirst { it.id == targetCardId }
                            if (idx < 0) return@mutateCardsAtomically cards to false
                            val old = cards[idx]
                            val updatedCard = old.copy(
                                isFavorite = !old.isFavorite,
                                updatedAtMillis = System.currentTimeMillis(),
                            )
                            didMutate = true
                            val nextList = cards.toMutableList().apply { set(idx, updatedCard) }
                            nextList to true
                        }
                        if (didMutate) {
                            SettingsStorage(context).bumpWidgetCardsMutationSeq()
                            requestWidgetUpdate(context)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_SPEAK_CARD -> {
                val termText = intent.getStringExtra(EXTRA_WIDGET_SPEAK_TEXT).orEmpty().trim()
                if (termText.isEmpty()) return
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val playedOffline = WidgetAudioPlayer.playOfflineOrStop(context, termText)
                        if (!playedOffline) {
                            // 本地未命中离线音频包时，平滑打开 App 对应词卡以便使用云端语音
                            val fallbackIntent = Intent(context, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                                if (targetCardId.isNotEmpty()) {
                                    putExtra(EXTRA_WIDGET_CARD_ID, targetCardId)
                                }
                            }
                            runCatching { context.startActivity(fallbackIntent) }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_WIDGET_PINNED -> {
                _pinSuccessEvents.tryEmit(Unit)
                requestWidgetUpdate(context)
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetStateStore.clearDeletedWidgets(context, appWidgetIds)
    }

    private fun applyToTargets(
        context: Context,
        manager: AppWidgetManager,
        targetId: Int,
        block: (Int) -> Unit,
    ) {
        if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            block(targetId)
        } else {
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyStudyWidgetProvider::class.java))
            for (id in ids) {
                block(id)
            }
        }
    }

    companion object {
        const val ACTION_NEXT_CARD = "com.example.widget.ACTION_NEXT_CARD"
        const val ACTION_PREV_CARD = "com.example.widget.ACTION_PREV_CARD"
        const val ACTION_REVEAL_MEANING = "com.example.widget.ACTION_REVEAL_MEANING"
        const val ACTION_TOGGLE_MASTERED = "com.example.widget.ACTION_TOGGLE_MASTERED"
        const val ACTION_TOGGLE_FAVORITE = "com.example.widget.ACTION_TOGGLE_FAVORITE"
        const val ACTION_SPEAK_CARD = "com.example.widget.ACTION_SPEAK_CARD"
        const val ACTION_WIDGET_PINNED = "com.example.widget.ACTION_WIDGET_PINNED"

        const val EXTRA_WIDGET_CARD_ID = "extra_widget_card_id"
        const val EXTRA_WIDGET_SPEAK_TEXT = "extra_widget_speak_text"

        private const val CARDS_FILE_NAME = "study_cards.json"
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val _pinSuccessEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val pinSuccessEvents: SharedFlow<Unit> = _pinSuccessEvents.asSharedFlow()

        /**
         * 返回当前已在桌面上添加的小部件实例数量。
         */
        fun getActiveWidgetCount(context: Context): Int = runCatching {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return 0
            manager.getAppWidgetIds(ComponentName(appContext, DailyStudyWidgetProvider::class.java)).size
        }.getOrDefault(0)

        /**
         * 检测当前系统及默认桌面是否支持通过应用内直接固定小部件（Android 8.0+）。
         */
        fun canRequestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return runCatching {
                val manager = AppWidgetManager.getInstance(context.applicationContext) ?: return false
                manager.isRequestPinAppWidgetSupported
            }.getOrDefault(false)
        }

        /**
         * 向系统桌面发起一键添加小部件请求，并绑定成功回调广播。
         * @return true 表示系统已受理固定请求（通常会弹出系统确认弹窗）；false 表示当前桌面不支持。
         */
        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return false
                if (!manager.isRequestPinAppWidgetSupported) return false
                val provider = ComponentName(appContext, DailyStudyWidgetProvider::class.java)
                val callbackIntent = Intent(appContext, DailyStudyWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_PINNED
                }
                val successCallback = PendingIntent.getBroadcast(
                    appContext,
                    9001,
                    callbackIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                manager.requestPinAppWidget(provider, null, successCallback)
            }.getOrDefault(false)
        }

        /**
         * 通知桌面所有已添加的小部件刷新最新进度、外观质感与词卡内容。
         */
        fun requestWidgetUpdate(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                val component = ComponentName(appContext, DailyStudyWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                for (id in ids) {
                    updateSingleWidget(
                        context = appContext,
                        appWidgetManager = manager,
                        appWidgetId = id,
                        step = 0,
                        allowAutoRotate = false,
                    )
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            step: Int,
            resetReveal: Boolean = false,
            allowAutoRotate: Boolean = false,
            markRotatedNow: Boolean = false,
            nowMillis: Long = System.currentTimeMillis(),
            overrideOptions: Bundle? = null,
        ) {
            val allCards = loadStoredCardsSync(context)
            val settings = SettingsStorage(context).load()
            val todayDate = CardJsonCodec.todayDateString()
            val todayCards = allCards.filter { it.createdDate == todayDate }
            val todayMastered = todayCards.count { it.isMastered }
            val dueCards = StudyCardOperations.computeDueReviewCards(allCards, todayDate)

            val candidatePool = WidgetStateStore.buildCandidatePool(
                allCards = allCards,
                todayCards = todayCards,
                dueCards = dueCards,
                feedMode = settings.widgetFeedMode,
            )

            val savedState = WidgetStateStore.loadInstanceState(context, appWidgetId)
            val effectiveStep = when {
                step != 0 -> step
                allowAutoRotate && WidgetStateStore.shouldAutoRotate(
                    lastRotateAtMillis = savedState.lastAutoRotateAtMillis,
                    nowMillis = nowMillis,
                    autoRotateEnabled = settings.widgetAutoRotateEnabled,
                    poolSize = candidatePool.size,
                ) -> 1
                else -> 0
            }

            val nextIndex = WidgetStateStore.resolveTargetIndex(
                pool = candidatePool,
                savedState = savedState,
                step = effectiveStep,
            )
            val featuredCard = candidatePool.getOrNull(nextIndex)
            val cardChanged = featuredCard?.id != savedState.currentCardId
            val nextRevealed = when {
                resetReveal || effectiveStep != 0 || cardChanged -> false
                else -> savedState.isMeaningRevealed
            }
            val nextRotateTime = when {
                markRotatedNow || effectiveStep != 0 || savedState.lastAutoRotateAtMillis == 0L -> nowMillis
                else -> savedState.lastAutoRotateAtMillis
            }

            WidgetStateStore.saveInstanceState(
                context = context,
                widgetId = appWidgetId,
                state = WidgetInstanceState(
                    currentCardId = featuredCard?.id.orEmpty(),
                    cardIndex = nextIndex,
                    isMeaningRevealed = nextRevealed,
                    lastAutoRotateAtMillis = nextRotateTime,
                ),
            )

            val localized = AppLocaleManager.localizedContext(context, settings.appLanguage)
            val renderModel = WidgetRenderSnapshot(
                appWidgetId = appWidgetId,
                settings = settings,
                allCardsCount = allCards.size,
                totalMasteredCount = allCards.count { it.isMastered },
                todayTotalCount = todayCards.size,
                todayMasteredCount = todayMastered,
                dueCount = dueCards.size,
                poolSize = candidatePool.size,
                todayDate = todayDate,
                featuredCard = featuredCard,
                isMeaningRevealed = nextRevealed,
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val compactView = buildRemoteViewsForTier(context, localized, renderModel, WidgetSizeTier.COMPACT)
                val mediumView = buildRemoteViewsForTier(context, localized, renderModel, WidgetSizeTier.MEDIUM)
                val largeView = buildRemoteViewsForTier(context, localized, renderModel, WidgetSizeTier.LARGE)
                val responsiveViews = RemoteViews(
                    mapOf(
                        SizeF(130f, 110f) to compactView,
                        SizeF(230f, 110f) to mediumView,
                        SizeF(230f, 195f) to largeView,
                    ),
                )
                appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
            } else {
                val options = overrideOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                val tier = WidgetStateStore.resolveSizeTier(minW, minH)
                val views = buildRemoteViewsForTier(context, localized, renderModel, tier)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private data class WidgetRenderSnapshot(
            val appWidgetId: Int,
            val settings: AppSettings,
            val allCardsCount: Int,
            val totalMasteredCount: Int,
            val todayTotalCount: Int,
            val todayMasteredCount: Int,
            val dueCount: Int,
            val poolSize: Int,
            val todayDate: String,
            val featuredCard: StudyCard?,
            val isMeaningRevealed: Boolean,
        )

        private fun buildRemoteViewsForTier(
            context: Context,
            localized: Context,
            model: WidgetRenderSnapshot,
            tier: WidgetSizeTier,
        ): RemoteViews {
            val layoutRes = when (tier) {
                WidgetSizeTier.COMPACT -> R.layout.widget_daily_study_compact
                WidgetSizeTier.MEDIUM -> R.layout.widget_daily_study
                WidgetSizeTier.LARGE -> R.layout.widget_daily_study_large
            }
            val views = RemoteViews(context.packageName, layoutRes)

            // 视觉质感背景（和纸微光 / 轻透磨砂 / 纯净高对比）
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                WidgetStateStore.resolveBackgroundDrawableRes(model.settings.widgetVisualStyle),
            )

            // 1. 顶栏进度与到期徽章
            if (model.todayTotalCount > 0) {
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_progress_format, model.todayMasteredCount, model.todayTotalCount),
                )
                val percent = (model.todayMasteredCount * 100) / model.todayTotalCount
                views.setProgressBar(R.id.widget_progress_bar, 100, percent, false)
            } else if (model.allCardsCount > 0) {
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_total_progress_format, model.totalMasteredCount, model.allCardsCount),
                )
                val percent = (model.totalMasteredCount * 100) / model.allCardsCount
                views.setProgressBar(R.id.widget_progress_bar, 100, percent, false)
            } else {
                views.setTextViewText(
                    R.id.widget_progress_badge,
                    localized.getString(R.string.widget_default_progress),
                )
                views.setProgressBar(R.id.widget_progress_bar, 100, 0, false)
            }

            if (model.dueCount > 0) {
                views.setViewVisibility(R.id.widget_due_badge, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_due_badge,
                    localized.getString(R.string.widget_due_format, model.dueCount),
                )
            } else {
                views.setViewVisibility(R.id.widget_due_badge, View.GONE)
            }

            if (tier == WidgetSizeTier.LARGE) {
                views.setTextViewText(
                    R.id.widget_feed_badge,
                    "· ${localized.getString(model.settings.widgetFeedMode.shortLabelRes())}",
                )
            }

            // 2. 精选词卡内容与主动回忆遮罩
            val card = model.featuredCard
            val shouldMaskMeaning = card != null &&
                model.settings.widgetRecallMaskEnabled &&
                !model.isMeaningRevealed

            views.setTextViewText(R.id.widget_next_button, localized.getString(R.string.widget_next_card))
            if (tier == WidgetSizeTier.LARGE) {
                views.setTextViewText(R.id.widget_prev_button, localized.getString(R.string.widget_prev_card))
            }

            if (card != null) {
                views.setImageViewResource(
                    R.id.widget_scenario_dot,
                    WidgetStateStore.resolveScenarioDotDrawableRes(card.category),
                )
                val categoryText = when {
                    StudyCardOperations.isDueForReview(card, model.todayDate) ->
                        localized.getString(R.string.widget_category_due, card.category)
                    card.isMastered ->
                        localized.getString(R.string.widget_category_mastered, card.category)
                    else ->
                        localized.getString(R.string.widget_category_pending, card.category)
                }
                views.setTextViewText(R.id.widget_category, categoryText)
                views.setTextViewText(R.id.widget_term, card.targetTerm)

                if (model.settings.widgetShowKana && card.kanaReading.isNotBlank()) {
                    views.setViewVisibility(R.id.widget_kana, View.VISIBLE)
                    views.setTextViewText(R.id.widget_kana, card.kanaReading)
                } else {
                    views.setViewVisibility(R.id.widget_kana, View.GONE)
                }

                if (shouldMaskMeaning) {
                    views.setViewVisibility(R.id.widget_meaning, View.GONE)
                    views.setViewVisibility(R.id.widget_reveal_pill, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_reveal_pill,
                        localized.getString(
                            if (tier == WidgetSizeTier.COMPACT) {
                                R.string.widget_tap_reveal_short
                            } else {
                                R.string.widget_tap_reveal_meaning
                            },
                        ),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_reveal_pill,
                        broadcastPendingIntent(
                            context = context,
                            requestCode = model.appWidgetId * 100 + 3,
                            action = ACTION_REVEAL_MEANING,
                            appWidgetId = model.appWidgetId,
                            cardId = card.id,
                        ),
                    )
                } else {
                    views.setViewVisibility(R.id.widget_meaning, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_reveal_pill, View.GONE)
                    views.setTextViewText(R.id.widget_meaning, card.meaningCn)
                }

                // 4×3+ 沉浸大卡：展示职场例句与个人项目备注
                if (tier == WidgetSizeTier.LARGE) {
                    if (card.exampleSentence.isNotBlank()) {
                        views.setViewVisibility(R.id.widget_example_container, View.VISIBLE)
                        views.setTextViewText(R.id.widget_example_jp, card.exampleSentence)
                        if (!shouldMaskMeaning && card.exampleTranslation.isNotBlank()) {
                            views.setViewVisibility(R.id.widget_example_cn, View.VISIBLE)
                            views.setTextViewText(R.id.widget_example_cn, card.exampleTranslation)
                        } else {
                            views.setViewVisibility(R.id.widget_example_cn, View.GONE)
                        }
                    } else {
                        views.setViewVisibility(R.id.widget_example_container, View.GONE)
                    }

                    if (card.personalNote.isNotBlank()) {
                        views.setViewVisibility(R.id.widget_note_text, View.VISIBLE)
                        views.setTextViewText(
                            R.id.widget_note_text,
                            localized.getString(R.string.widget_note_prefix, card.personalNote),
                        )
                    } else {
                        views.setViewVisibility(R.id.widget_note_text, View.GONE)
                    }
                }

                // 收藏星标 & 离线发音 & 原地已掌握
                views.setViewVisibility(R.id.widget_speak_button, View.VISIBLE)
                views.setOnClickPendingIntent(
                    R.id.widget_speak_button,
                    broadcastPendingIntent(
                        context = context,
                        requestCode = model.appWidgetId * 100 + 6,
                        action = ACTION_SPEAK_CARD,
                        appWidgetId = model.appWidgetId,
                        cardId = card.id,
                        speakText = card.targetTerm,
                    ),
                )

                if (tier != WidgetSizeTier.COMPACT) {
                    views.setViewVisibility(R.id.widget_star_button, View.VISIBLE)
                    views.setImageViewResource(
                        R.id.widget_star_button,
                        if (card.isFavorite) R.drawable.ic_widget_star_filled else R.drawable.ic_widget_star_outline,
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_star_button,
                        broadcastPendingIntent(
                            context = context,
                            requestCode = model.appWidgetId * 100 + 5,
                            action = ACTION_TOGGLE_FAVORITE,
                            appWidgetId = model.appWidgetId,
                            cardId = card.id,
                        ),
                    )

                    views.setViewVisibility(R.id.widget_mastered_button, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_open_cta, View.GONE)
                    views.setTextViewText(
                        R.id.widget_mastered_button,
                        localized.getString(
                            if (card.isMastered) R.string.widget_action_mastered_done else R.string.widget_action_mark_mastered,
                        ),
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_mastered_button,
                        broadcastPendingIntent(
                            context = context,
                            requestCode = model.appWidgetId * 100 + 4,
                            action = ACTION_TOGGLE_MASTERED,
                            appWidgetId = model.appWidgetId,
                            cardId = card.id,
                        ),
                    )
                }

                val hasMultiple = model.poolSize > 1
                views.setViewVisibility(R.id.widget_next_button, if (hasMultiple) View.VISIBLE else View.GONE)
                if (tier == WidgetSizeTier.LARGE) {
                    views.setViewVisibility(R.id.widget_prev_button, if (hasMultiple) View.VISIBLE else View.GONE)
                }
            } else {
                // 空态：直达今日页并拉起抽卡弹窗
                views.setImageViewResource(R.id.widget_scenario_dot, R.drawable.ic_widget_dot_spec)
                views.setTextViewText(R.id.widget_category, localized.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_term, localized.getString(R.string.widget_empty_title))
                views.setViewVisibility(R.id.widget_kana, View.GONE)
                views.setViewVisibility(R.id.widget_meaning, View.VISIBLE)
                views.setViewVisibility(R.id.widget_reveal_pill, View.GONE)
                views.setTextViewText(R.id.widget_meaning, localized.getString(R.string.widget_empty_subtitle))
                views.setViewVisibility(R.id.widget_speak_button, View.GONE)
                views.setViewVisibility(R.id.widget_next_button, View.GONE)

                if (tier != WidgetSizeTier.COMPACT) {
                    views.setViewVisibility(R.id.widget_star_button, View.GONE)
                    views.setViewVisibility(R.id.widget_mastered_button, View.GONE)
                    views.setViewVisibility(R.id.widget_open_cta, View.VISIBLE)
                    views.setTextViewText(R.id.widget_open_cta, localized.getString(R.string.widget_empty_draw_cta))
                    views.setOnClickPendingIntent(
                        R.id.widget_open_cta,
                        openGeneratorPendingIntent(context, model.appWidgetId * 100 + 8),
                    )
                }
                if (tier == WidgetSizeTier.LARGE) {
                    views.setViewVisibility(R.id.widget_example_container, View.GONE)
                    views.setViewVisibility(R.id.widget_note_text, View.GONE)
                    views.setViewVisibility(R.id.widget_prev_button, View.GONE)
                }
            }

            // 3. 点击卡片主体：有卡直达对应闪卡，无卡直达今日抽卡弹窗
            val rootPendingIntent = if (card != null) {
                openCardPendingIntent(context, model.appWidgetId * 100 + 1, card.id)
            } else {
                openGeneratorPendingIntent(context, model.appWidgetId * 100 + 1)
            }
            views.setOnClickPendingIntent(R.id.widget_root, rootPendingIntent)

            // 4. 换一词 / 上一词广播绑定
            views.setOnClickPendingIntent(
                R.id.widget_next_button,
                broadcastPendingIntent(
                    context = context,
                    requestCode = model.appWidgetId * 100 + 2,
                    action = ACTION_NEXT_CARD,
                    appWidgetId = model.appWidgetId,
                ),
            )
            if (tier == WidgetSizeTier.LARGE) {
                views.setOnClickPendingIntent(
                    R.id.widget_prev_button,
                    broadcastPendingIntent(
                        context = context,
                        requestCode = model.appWidgetId * 100 + 7,
                        action = ACTION_PREV_CARD,
                        appWidgetId = model.appWidgetId,
                    ),
                )
            }

            return views
        }

        private fun openCardPendingIntent(
            context: Context,
            requestCode: Int,
            cardId: String,
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_WIDGET_CARD_ID, cardId)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun openGeneratorPendingIntent(
            context: Context,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(LauncherShortcutsManager.EXTRA_WIDGET_OPEN_GENERATOR, true)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun broadcastPendingIntent(
            context: Context,
            requestCode: Int,
            action: String,
            appWidgetId: Int,
            cardId: String = "",
            speakText: String = "",
        ): PendingIntent {
            val intent = Intent(context, DailyStudyWidgetProvider::class.java).apply {
                this.action = action
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                if (cardId.isNotEmpty()) putExtra(EXTRA_WIDGET_CARD_ID, cardId)
                if (speakText.isNotEmpty()) putExtra(EXTRA_WIDGET_SPEAK_TEXT, speakText)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        internal fun buildCandidatePool(
            allCards: List<StudyCard>,
            todayCards: List<StudyCard>,
            dueCards: List<StudyCard>,
        ): List<StudyCard> = WidgetStateStore.buildCandidatePool(
            allCards = allCards,
            todayCards = todayCards,
            dueCards = dueCards,
        )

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

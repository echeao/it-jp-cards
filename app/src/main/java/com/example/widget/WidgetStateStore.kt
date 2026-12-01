package com.example.widget

import android.content.Context
import androidx.annotation.DrawableRes
import com.example.R
import com.example.model.StudyCard
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle

internal enum class WidgetSizeTier {
    COMPACT,
    MEDIUM,
    LARGE,
}

internal data class WidgetInstanceState(
    val currentCardId: String = "",
    val cardIndex: Int = 0,
    val isMeaningRevealed: Boolean = false,
    val lastAutoRotateAtMillis: Long = 0L,
)

/**
 * 桌面小部件单实例状态存储、三档尺寸分类、四种词源候选池筛选与场景语义色解析。
 */
internal object WidgetStateStore {

    private const val WIDGET_PREFS = "it_jp_cards_widget_prefs"
    private const val AUTO_ROTATE_MIN_INTERVAL_MS = 25L * 60L * 1000L

    private fun cardIdKey(widgetId: Int): String = "widget_card_id_$widgetId"
    private fun indexKey(widgetId: Int): String = "widget_card_index_$widgetId"
    private fun revealKey(widgetId: Int): String = "widget_revealed_$widgetId"
    private fun rotateTimeKey(widgetId: Int): String = "widget_last_rotate_$widgetId"

    fun loadInstanceState(context: Context, widgetId: Int): WidgetInstanceState {
        val prefs = context.applicationContext.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        return WidgetInstanceState(
            currentCardId = prefs.getString(cardIdKey(widgetId), "").orEmpty(),
            cardIndex = prefs.getInt(indexKey(widgetId), 0).coerceAtLeast(0),
            isMeaningRevealed = prefs.getBoolean(revealKey(widgetId), false),
            lastAutoRotateAtMillis = prefs.getLong(rotateTimeKey(widgetId), 0L).coerceAtLeast(0L),
        )
    }

    fun saveInstanceState(
        context: Context,
        widgetId: Int,
        state: WidgetInstanceState,
    ) {
        val prefs = context.applicationContext.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(cardIdKey(widgetId), state.currentCardId)
            .putInt(indexKey(widgetId), state.cardIndex.coerceAtLeast(0))
            .putBoolean(revealKey(widgetId), state.isMeaningRevealed)
            .putLong(rotateTimeKey(widgetId), state.lastAutoRotateAtMillis.coerceAtLeast(0L))
            .apply()
    }

    fun clearDeletedWidgets(context: Context, widgetIds: IntArray) {
        val prefs = context.applicationContext.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (id in widgetIds) {
            editor.remove(cardIdKey(id))
            editor.remove(indexKey(id))
            editor.remove(revealKey(id))
            editor.remove(rotateTimeKey(id))
        }
        editor.apply()
    }

    fun shouldAutoRotate(
        lastRotateAtMillis: Long,
        nowMillis: Long,
        autoRotateEnabled: Boolean,
        poolSize: Int,
    ): Boolean {
        if (!autoRotateEnabled || poolSize <= 1) return false
        if (lastRotateAtMillis <= 0L) return false
        return (nowMillis - lastRotateAtMillis) >= AUTO_ROTATE_MIN_INTERVAL_MS
    }

    fun resolveSizeTier(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier {
        return when {
            minWidthDp in 1..219 -> WidgetSizeTier.COMPACT
            minHeightDp >= 190 -> WidgetSizeTier.LARGE
            else -> WidgetSizeTier.MEDIUM
        }
    }

    @DrawableRes
    fun resolveBackgroundDrawableRes(style: WidgetVisualStyle): Int = when (style) {
        WidgetVisualStyle.STATIONERY -> R.drawable.bg_widget_card
        WidgetVisualStyle.HYPER_GLASS -> R.drawable.bg_widget_card_glass
        WidgetVisualStyle.HIGH_CONTRAST -> R.drawable.bg_widget_card_contrast
    }

    @DrawableRes
    fun resolveScenarioDotDrawableRes(category: String): Int {
        val lower = category.lowercase()
        return when {
            category.contains("障害") || category.contains("原因") || lower.contains("bug") || lower.contains("incident") ->
                R.drawable.ic_widget_dot_incident
            category.contains("コード") || category.contains("設計") || category.contains("注释") || lower.contains("code") ->
                R.drawable.ic_widget_dot_code
            lower.contains("teams") || category.contains("確認") || lower.contains("slack") ->
                R.drawable.ic_widget_dot_teams
            else -> R.drawable.ic_widget_dot_spec
        }
    }

    /**
     * 按用户所选词源策略构造候选轮播队列，确保不重复且在专项池为空时优雅回退。
     */
    fun buildCandidatePool(
        allCards: List<StudyCard>,
        todayCards: List<StudyCard>,
        dueCards: List<StudyCard>,
        feedMode: WidgetFeedMode = WidgetFeedMode.SMART_PRIORITY,
    ): List<StudyCard> {
        if (allCards.isEmpty()) return emptyList()
        val ordered = LinkedHashMap<String, StudyCard>()

        when (feedMode) {
            WidgetFeedMode.SMART_PRIORITY -> {
                // 优先：今日待学 → SRS 到期 → 收藏待复习 → 今日其余 → 最近历史
                todayCards.filterNot { it.isMastered }.forEach { ordered[it.id] = it }
                dueCards.forEach { ordered.putIfAbsent(it.id, it) }
                allCards.filter { it.isFavorite && !it.isMastered }.forEach { ordered.putIfAbsent(it.id, it) }
                todayCards.forEach { ordered.putIfAbsent(it.id, it) }
                if (ordered.isEmpty()) {
                    allCards.take(16).forEach { ordered.putIfAbsent(it.id, it) }
                }
            }

            WidgetFeedMode.DUE_ONLY -> {
                dueCards.forEach { ordered[it.id] = it }
                if (ordered.isEmpty()) {
                    todayCards.filterNot { it.isMastered }.forEach { ordered.putIfAbsent(it.id, it) }
                }
                if (ordered.isEmpty()) {
                    allCards.filterNot { it.isMastered }.take(16).forEach { ordered.putIfAbsent(it.id, it) }
                }
                if (ordered.isEmpty()) {
                    allCards.take(12).forEach { ordered.putIfAbsent(it.id, it) }
                }
            }

            WidgetFeedMode.FAVORITES_ONLY -> {
                allCards.filter { it.isFavorite && !it.isMastered }.forEach { ordered[it.id] = it }
                allCards.filter { it.isFavorite && it.isMastered }.forEach { ordered.putIfAbsent(it.id, it) }
                if (ordered.isEmpty()) {
                    todayCards.forEach { ordered.putIfAbsent(it.id, it) }
                }
                if (ordered.isEmpty()) {
                    allCards.take(12).forEach { ordered.putIfAbsent(it.id, it) }
                }
            }

            WidgetFeedMode.MISTAKES_ONLY -> {
                allCards
                    .filter { it.wrongCount > 0 }
                    .sortedWith(
                        compareByDescending<StudyCard> { it.wrongCount }
                            .thenBy { it.isMastered }
                            .thenByDescending { it.createdAtMillis },
                    )
                    .forEach { ordered[it.id] = it }
                if (ordered.isEmpty()) {
                    dueCards.forEach { ordered.putIfAbsent(it.id, it) }
                }
                if (ordered.isEmpty()) {
                    todayCards.forEach { ordered.putIfAbsent(it.id, it) }
                }
                if (ordered.isEmpty()) {
                    allCards.take(12).forEach { ordered.putIfAbsent(it.id, it) }
                }
            }
        }
        return ordered.values.toList()
    }

    /**
     * 解析本次渲染目标索引：
     * - 翻页操作（step != 0）时按当前位置循环前后移动；
     * - 静态刷新（step == 0）时优先按保存的 currentCardId 锁定，避免池内顺序微调导致跳卡。
     */
    fun resolveTargetIndex(
        pool: List<StudyCard>,
        savedState: WidgetInstanceState,
        step: Int,
    ): Int {
        if (pool.isEmpty()) return 0
        val currentIdx = if (savedState.currentCardId.isNotBlank()) {
            pool.indexOfFirst { it.id == savedState.currentCardId }
                .takeIf { it >= 0 }
                ?: (savedState.cardIndex % pool.size)
        } else {
            savedState.cardIndex % pool.size
        }
        return if (step == 0) {
            currentIdx
        } else {
            Math.floorMod(currentIdx + step, pool.size)
        }
    }
}

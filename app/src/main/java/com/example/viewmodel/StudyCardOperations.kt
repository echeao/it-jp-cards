package com.example.viewmodel

import com.example.data.CardJsonCodec
import com.example.data.OfflineCardRepository
import com.example.model.DailyLearningStat
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.HistoryFilter
import com.example.model.ImportSummary
import com.example.model.StudyCard
import com.example.model.StudyScenario
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class WeeklyStatsSnapshot(
    val lastSevenDaysStats: List<DailyLearningStat>,
    val weeklyMasteredCount: Int,
    val weeklyStreakDays: Int,
)

/**
 * 纯函数集合：负责词卡去重合并、过滤检索、7 日趋势统计与摘要指纹计算。
 * 与 Android/协程解耦，便于单元测试和 ViewModel/UiState 复用。
 */
internal object StudyCardOperations {

    private val WEEKDAY_LABELS = mapOf(
        Calendar.SUNDAY to "日",
        Calendar.MONDAY to "一",
        Calendar.TUESDAY to "二",
        Calendar.WEDNESDAY to "三",
        Calendar.THURSDAY to "四",
        Calendar.FRIDAY to "五",
        Calendar.SATURDAY to "六",
    )

    fun normalizeTermKey(term: String): String = CardJsonCodec.normalizeTermKey(term)

    fun mergeCardsWithoutDuplicates(
        existing: List<StudyCard>,
        incoming: List<StudyCard>,
    ): Pair<List<StudyCard>, Int> {
        val (merged, summary) = mergeCardsWithSummary(existing = existing, incoming = incoming)
        return merged to summary.addedCount
    }

    fun mergeCardsWithSummary(
        existing: List<StudyCard>,
        incoming: List<StudyCard>,
    ): Pair<List<StudyCard>, ImportSummary> {
        val existingIds = existing.map { it.id }.toMutableSet()
        val existingTerms = existing.map { normalizeTermKey(it.targetTerm) }.toMutableSet()
        val toAdd = mutableListOf<StudyCard>()
        var skippedCount = 0

        for (card in incoming) {
            val key = normalizeTermKey(card.targetTerm)
            if (card.id !in existingIds && key !in existingTerms) {
                existingIds.add(card.id)
                existingTerms.add(key)
                toAdd.add(card)
            } else {
                skippedCount++
            }
        }

        val merged = if (toAdd.isEmpty()) {
            existing
        } else {
            (existing + toAdd).sortedByDescending { it.createdAtMillis }
        }
        return merged to ImportSummary(
            addedCount = toAdd.size,
            skippedCount = skippedCount,
            totalAfterImport = merged.size,
        )
    }

    fun filterStudyCards(
        cards: List<StudyCard>,
        rawQuery: String,
        filter: HistoryFilter,
    ): List<StudyCard> {
        val query = rawQuery.trim().lowercase()
        if (filter == HistoryFilter.ALL && query.isEmpty()) return cards
        return cards.filter { card ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.PENDING -> !card.isMastered
                HistoryFilter.MASTERED -> card.isMastered
            }
            if (!matchesFilter) return@filter false
            if (query.isEmpty()) return@filter true
            card.targetTerm.lowercase().contains(query) ||
                card.kanaReading.lowercase().contains(query) ||
                card.meaningCn.lowercase().contains(query) ||
                card.logicBreakdown.lowercase().contains(query) ||
                card.exampleSentence.lowercase().contains(query) ||
                card.category.lowercase().contains(query)
        }
    }

    fun resolveFavoriteReviewCards(
        allCards: List<StudyCard>,
        reviewCardIds: List<String>,
    ): List<StudyCard> {
        if (reviewCardIds.isEmpty()) return emptyList()
        val byId = allCards.associateBy { it.id }
        return reviewCardIds.mapNotNull { byId[it] }
    }

    fun filterDeckEntries(
        entries: List<DeckCatalogEntry>,
        rawQuery: String,
        sourceFilter: DeckSourceFilter,
        statusFilter: DeckStudyStatusFilter,
        scenarioFilter: StudyScenario,
    ): List<DeckCatalogEntry> {
        val query = rawQuery.trim().lowercase()
        if (
            sourceFilter == DeckSourceFilter.ALL &&
            statusFilter == DeckStudyStatusFilter.ALL &&
            scenarioFilter == StudyScenario.MIXED &&
            query.isEmpty()
        ) {
            return entries
        }
        return entries.filter { entry ->
            val matchesSource = when (sourceFilter) {
                DeckSourceFilter.ALL -> true
                DeckSourceFilter.BUILTIN -> entry.origin == DeckOrigin.BUILTIN
                DeckSourceFilter.CUSTOM -> entry.origin == DeckOrigin.CUSTOM
                DeckSourceFilter.PREFETCH -> entry.origin == DeckOrigin.PREFETCH
                DeckSourceFilter.PERSONAL -> entry.origin == DeckOrigin.PERSONAL
            }
            if (!matchesSource) return@filter false

            val matchesStatus = when (statusFilter) {
                DeckStudyStatusFilter.ALL -> true
                DeckStudyStatusFilter.UNLEARNED -> !entry.isLearned
                DeckStudyStatusFilter.LEARNED -> entry.isLearned
            }
            if (!matchesStatus) return@filter false

            if (!OfflineCardRepository.matchesScenarioCategory(entry.card.category, scenarioFilter)) {
                return@filter false
            }

            if (query.isEmpty()) return@filter true
            val card = entry.card
            card.targetTerm.lowercase().contains(query) ||
                card.kanaReading.lowercase().contains(query) ||
                card.meaningCn.lowercase().contains(query) ||
                card.exampleSentence.lowercase().contains(query) ||
                card.logicBreakdown.lowercase().contains(query) ||
                card.category.lowercase().contains(query)
        }
    }

    fun computeWeeklyStats(
        allCards: List<StudyCard>,
        todayDate: String,
    ): WeeklyStatsSnapshot {
        val groupedByDate = allCards.groupBy { it.createdDate }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDateFormat = SimpleDateFormat("MM/dd", Locale.US)
        val baseCalendar = Calendar.getInstance().apply {
            runCatching { dateFormat.parse(todayDate) }.getOrNull()?.let { time = it }
        }
        val stats = (-6..0).map { offset ->
            val dayCal = (baseCalendar.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dateKey = dateFormat.format(dayCal.time)
            val dayCards = groupedByDate[dateKey].orEmpty()
            val mastered = dayCards.count { it.isMastered }
            val isToday = offset == 0
            DailyLearningStat(
                dateKey = dateKey,
                weekdayLabel = if (isToday) "今" else WEEKDAY_LABELS[dayCal.get(Calendar.DAY_OF_WEEK)].orEmpty(),
                shortDate = shortDateFormat.format(dayCal.time),
                totalCount = dayCards.size,
                masteredCount = mastered,
                isToday = isToday,
            )
        }

        val masteredSum = stats.sumOf { it.masteredCount }
        var streak = 0
        // 连续天数从今天开始回溯；若今天尚未掌握卡片，则从昨天开始统计，避免当天清零体验挫败
        val startIndex = if ((stats.lastOrNull()?.masteredCount ?: 0) > 0) {
            stats.lastIndex
        } else {
            stats.lastIndex - 1
        }
        for (i in startIndex downTo 0) {
            if (stats[i].masteredCount > 0) {
                streak++
            } else {
                break
            }
        }
        return WeeklyStatsSnapshot(
            lastSevenDaysStats = stats,
            weeklyMasteredCount = masteredSum,
            weeklyStreakDays = streak,
        )
    }

    fun buildSummaryFingerprint(todayCards: List<StudyCard>): String =
        todayCards.joinToString("|") { "${it.id}:${it.isMastered}" }
}

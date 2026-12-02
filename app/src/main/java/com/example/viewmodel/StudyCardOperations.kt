package com.example.viewmodel

import com.example.data.CardJsonCodec
import com.example.data.OfflineCardRepository
import com.example.model.DailyLearningStat
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.ForecastDueDayStat
import com.example.model.GeminiModelOptions
import com.example.model.HistoryFilter
import com.example.model.ImportSummary
import com.example.model.LearningInsightsSnapshot
import com.example.model.ReadingFontScale
import com.example.model.ResolvedAppLanguage
import com.example.model.ScenarioMasteryStat
import com.example.model.StudyCard
import com.example.model.StudyScenario
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class BatchSplitResult(
    val immediateCards: List<StudyCard>,
    val overflowPrefetchCards: List<StudyCard>,
    val skippedDuplicateCount: Int,
)

internal data class WeeklyStatsSnapshot(
    val lastSevenDaysStats: List<DailyLearningStat>,
    val weeklyMasteredCount: Int,
    val weeklyStreakDays: Int,
)

internal data class HistoryDateSection(
    val dateKey: String,
    val displayLabel: String,
    val cards: List<StudyCard>,
)

internal enum class HistorySrsStatusType {
    DUE,
    SCHEDULED,
    PENDING,
}

internal data class HistorySrsBadgeInfo(
    val label: String,
    val type: HistorySrsStatusType,
)

/**
 * 纯函数集合：负责词卡去重合并、批量分流、过滤检索、7 日趋势统计与摘要指纹计算。
 * 与 Android/协程解耦，便于单元测试和 ViewModel/UiState 复用。
 */
internal object StudyCardOperations {

    private val WEEKDAY_LABELS_ZH = mapOf(
        Calendar.SUNDAY to "日",
        Calendar.MONDAY to "一",
        Calendar.TUESDAY to "二",
        Calendar.WEDNESDAY to "三",
        Calendar.THURSDAY to "四",
        Calendar.FRIDAY to "五",
        Calendar.SATURDAY to "六",
    )

    private val WEEKDAY_LABELS_JA = mapOf(
        Calendar.SUNDAY to "日",
        Calendar.MONDAY to "月",
        Calendar.TUESDAY to "火",
        Calendar.WEDNESDAY to "水",
        Calendar.THURSDAY to "木",
        Calendar.FRIDAY to "金",
        Calendar.SATURDAY to "土",
    )

    fun normalizeTermKey(term: String): String = CardJsonCodec.normalizeTermKey(term)

    /**
     * 对单次 AI 批量生成的词卡做组内 + 跨池（已学主库 + AI 缓冲池）去重，
     * 并按 [immediateLimit]（默认 5 张）拆分为：首批直接加入今日学习 + 其余自动沉淀进 AI 缓冲池。
     */
    fun deduplicateBatchAndSplit(
        generatedCards: List<StudyCard>,
        existingAllCards: List<StudyCard>,
        existingPrefetchQueue: List<StudyCard>,
        immediateLimit: Int = GeminiModelOptions.TODAY_AI_IMMEDIATE_LIMIT,
    ): BatchSplitResult {
        val seenTerms = HashSet<String>(existingAllCards.size + existingPrefetchQueue.size + generatedCards.size)
        for (card in existingAllCards) {
            val key = normalizeTermKey(card.targetTerm)
            if (key.isNotEmpty()) seenTerms.add(key)
        }
        for (card in existingPrefetchQueue) {
            val key = normalizeTermKey(card.targetTerm)
            if (key.isNotEmpty()) seenTerms.add(key)
        }

        val uniqueFresh = ArrayList<StudyCard>(generatedCards.size)
        var skipped = 0
        for (card in generatedCards) {
            val key = normalizeTermKey(card.targetTerm)
            if (key.isEmpty() || !seenTerms.add(key)) {
                skipped++
            } else {
                uniqueFresh.add(card)
            }
        }

        val safeLimit = immediateLimit.coerceAtLeast(1)
        val immediate = uniqueFresh.take(safeLimit)
        val overflow = if (uniqueFresh.size > safeLimit) {
            uniqueFresh.drop(safeLimit)
        } else {
            emptyList()
        }
        return BatchSplitResult(
            immediateCards = immediate,
            overflowPrefetchCards = overflow,
            skippedDuplicateCount = skipped,
        )
    }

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

    private val SRS_INTERVAL_DAYS = listOf(1, 3, 7, 14, 30, 60)

    /**
     * 基于间隔重复曲线计算下一次复习时间（1 → 3 → 7 → 14 → 30 → 60 天）。
     */
    fun scheduleOnMastered(
        card: StudyCard,
        todayDate: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): StudyCard {
        val nextReviewCount = (card.reviewCount + 1).coerceAtLeast(1)
        val intervalDays = SRS_INTERVAL_DAYS[(nextReviewCount - 1).coerceIn(0, SRS_INTERVAL_DAYS.lastIndex)]
        return card.copy(
            isMastered = true,
            reviewCount = nextReviewCount,
            lastReviewedDate = todayDate,
            nextReviewDate = addDaysToDate(todayDate, intervalDays),
            updatedAtMillis = nowMillis,
        )
    }

    /**
     * SRS 柔和降级策略，避免已练至 14/30/60 天的熟练词卡因偶发答错或手滑退回第 0 档：
     * - 随堂测验答错（isWrongAnswer = true）：步长折半（如 5→2 再次掌握即恢复 7 天，6→3 恢复 14 天，1→0）；
     * - 手动标记待复习 / 左划重看（isWrongAnswer = false）：温和回退 1 档（如 5→4，1→0）。
     */
    fun computeSoftBackoffReviewCount(
        currentReviewCount: Int,
        isWrongAnswer: Boolean,
    ): Int {
        val current = currentReviewCount.coerceAtLeast(0)
        if (current <= 1) return 0
        return if (isWrongAnswer) {
            (current / 2).coerceAtMost(current - 1).coerceAtLeast(0)
        } else {
            (current - 1).coerceAtLeast(0)
        }
    }

    /**
     * 答错或手动打回待复习时：置为今日立即到期，并采用柔和 SRS 降级保留长期记忆基底；
     * 答错场景下同步累计错题次数。
     */
    fun scheduleOnPendingOrWrong(
        card: StudyCard,
        todayDate: String,
        incrementWrong: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): StudyCard {
        val backedOffCount = computeSoftBackoffReviewCount(
            currentReviewCount = card.reviewCount,
            isWrongAnswer = incrementWrong,
        )
        return card.copy(
            isMastered = false,
            reviewCount = backedOffCount,
            wrongCount = if (incrementWrong) card.wrongCount + 1 else card.wrongCount,
            lastReviewedDate = todayDate,
            nextReviewDate = todayDate,
            updatedAtMillis = nowMillis,
        )
    }

    /**
     * 判断卡片是否到达复习节点：
     * 1) 已排期且 nextReviewDate <= todayDate；
     * 2) 兼容旧数据：尚未排期、处于待复习态且非今日新建的历史词卡自动归入到期复习队列。
     */
    fun isDueForReview(card: StudyCard, todayDate: String): Boolean {
        if (card.nextReviewDate.isNotBlank()) {
            return card.nextReviewDate <= todayDate
        }
        return !card.isMastered && card.createdDate < todayDate
    }

    /**
     * 返回到期复习优先级排序列表：错题优先、最早到期优先。
     */
    fun computeDueReviewCards(cards: List<StudyCard>, todayDate: String): List<StudyCard> {
        return cards
            .filter { isDueForReview(it, todayDate) }
            .sortedWith(
                compareByDescending<StudyCard> { it.wrongCount }
                    .thenBy { it.nextReviewDate.ifBlank { it.createdDate } }
                    .thenByDescending { it.createdAtMillis },
            )
    }

    fun addDaysToDate(dateStr: String, days: Int): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            runCatching { format.parse(dateStr) }.getOrNull()?.let { time = it }
            add(Calendar.DAY_OF_YEAR, days)
        }
        return format.format(cal.time)
    }

    /**
     * 计算两个 yyyy-MM-dd 日期字符串之间的自然日差值（toDate - fromDate）。
     * 统一在 UTC 午夜解析，避免夏令时切换导致的 23h/25h 偏移。
     */
    fun daysBetweenDates(fromDate: String, toDate: String): Int {
        if (fromDate.isBlank() || toDate.isBlank()) return 0
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val fromMillis = runCatching { format.parse(fromDate)?.time }.getOrNull() ?: return 0
        val toMillis = runCatching { format.parse(toDate)?.time }.getOrNull() ?: return 0
        return ((toMillis - fromMillis) / 86_400_000L).toInt()
    }

    fun formatShortMonthDay(dateStr: String): String {
        val parts = dateStr.split("-")
        return if (parts.size == 3) "${parts[1]}·${parts[2]}" else dateStr
    }

    /**
     * 将已过滤的历史卡片按学习日期分组（保持输入顺序，自动格式化今天/昨天/YYYY·MM·DD）。
     */
    fun groupHistoryCardsByDate(
        cards: List<StudyCard>,
        todayDate: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): List<HistoryDateSection> {
        if (cards.isEmpty()) return emptyList()
        val yesterdayDate = addDaysToDate(todayDate, -1)
        val grouped = LinkedHashMap<String, MutableList<StudyCard>>()
        cards.forEach { card ->
            val key = card.createdDate.ifBlank { todayDate }
            grouped.getOrPut(key) { mutableListOf() }.add(card)
        }
        val todayLabel = if (language == ResolvedAppLanguage.JA) "今日" else "今天"
        val yesterdayLabel = if (language == ResolvedAppLanguage.JA) "昨日" else "昨天"
        return grouped.map { (dateKey, sectionCards) ->
            val displayLabel = when (dateKey) {
                todayDate -> "$todayLabel · ${formatShortMonthDay(dateKey)}"
                yesterdayDate -> "$yesterdayLabel · ${formatShortMonthDay(dateKey)}"
                else -> dateKey.replace("-", "·")
            }
            HistoryDateSection(
                dateKey = dateKey,
                displayLabel = displayLabel,
                cards = sectionCards,
            )
        }
    }

    /**
     * 为历史列表单卡生成低干扰的 SRS 复习排期足标文案与语义类型。
     */
    fun buildSrsStatusInfo(
        card: StudyCard,
        todayDate: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): HistorySrsBadgeInfo {
        val isJa = language == ResolvedAppLanguage.JA
        if (isDueForReview(card, todayDate)) {
            val reviewSuffix = if (card.reviewCount > 0) {
                if (isJa) " · 復習${card.reviewCount}回" else " · 已复习 ${card.reviewCount} 次"
            } else {
                ""
            }
            val label = if (card.nextReviewDate.isNotBlank()) {
                val overdueDays = daysBetweenDates(card.nextReviewDate, todayDate)
                if (overdueDays > 0) {
                    if (isJa) "${overdueDays}日超過$reviewSuffix" else "已逾期 $overdueDays 天$reviewSuffix"
                } else {
                    if (isJa) "本日まで$reviewSuffix" else "今日到期$reviewSuffix"
                }
            } else {
                if (isJa) "復習待ち · 本日まで" else "待巩固 · 今日到期"
            }
            return HistorySrsBadgeInfo(label = label, type = HistorySrsStatusType.DUE)
        }

        if (card.isMastered && card.nextReviewDate.isNotBlank()) {
            val daysUntil = daysBetweenDates(todayDate, card.nextReviewDate).coerceAtLeast(1)
            val shortDate = formatShortMonthDay(card.nextReviewDate)
            val label = if (isJa) "${daysUntil}日後に復習 · $shortDate" else "$daysUntil 天后复习 · $shortDate"
            return HistorySrsBadgeInfo(label = label, type = HistorySrsStatusType.SCHEDULED)
        }

        if (card.isMastered) {
            return HistorySrsBadgeInfo(
                label = if (isJa) "習得済" else "已掌握",
                type = HistorySrsStatusType.SCHEDULED,
            )
        }

        return HistorySrsBadgeInfo(
            label = if (isJa) "未習得" else "待首次掌握",
            type = HistorySrsStatusType.PENDING,
        )
    }

    fun filterStudyCards(
        cards: List<StudyCard>,
        rawQuery: String,
        filter: HistoryFilter,
        scenarioFilter: StudyScenario = StudyScenario.MIXED,
        todayDate: String = CardJsonCodec.todayDateString(),
    ): List<StudyCard> {
        val query = rawQuery.trim().lowercase()
        if (
            filter == HistoryFilter.ALL &&
            scenarioFilter == StudyScenario.MIXED &&
            query.isEmpty()
        ) {
            return cards
        }
        val filtered = cards.filter { card ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.DUE -> isDueForReview(card, todayDate)
                HistoryFilter.MISTAKES -> card.wrongCount > 0
                HistoryFilter.PENDING -> !card.isMastered
                HistoryFilter.MASTERED -> card.isMastered
            }
            if (!matchesFilter) return@filter false
            if (!OfflineCardRepository.matchesScenarioCategory(card.category, scenarioFilter)) {
                return@filter false
            }
            if (query.isEmpty()) return@filter true
            card.targetTerm.lowercase().contains(query) ||
                card.kanaReading.lowercase().contains(query) ||
                card.meaningCn.lowercase().contains(query) ||
                card.logicBreakdown.lowercase().contains(query) ||
                card.exampleSentence.lowercase().contains(query) ||
                card.category.lowercase().contains(query) ||
                card.personalNote.lowercase().contains(query)
        }
        return when (filter) {
            HistoryFilter.DUE -> filtered.sortedWith(
                compareByDescending<StudyCard> { it.wrongCount }
                    .thenBy { it.nextReviewDate.ifBlank { it.createdDate } },
            )
            HistoryFilter.MISTAKES -> filtered.sortedByDescending { it.wrongCount }
            else -> filtered
        }
    }

    fun resolveReviewCardsByIds(
        allCards: List<StudyCard>,
        reviewCardIds: List<String>,
    ): List<StudyCard> {
        if (reviewCardIds.isEmpty()) return emptyList()
        val byId = allCards.associateBy { it.id }
        return reviewCardIds.mapNotNull { byId[it] }
    }

    fun resolveFavoriteReviewCards(
        allCards: List<StudyCard>,
        reviewCardIds: List<String>,
    ): List<StudyCard> = resolveReviewCardsByIds(allCards, reviewCardIds)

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
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): WeeklyStatsSnapshot {
        val groupedByDate = allCards.groupBy { it.createdDate }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDateFormat = SimpleDateFormat("MM/dd", Locale.US)
        val weekdayMap = if (language == ResolvedAppLanguage.JA) WEEKDAY_LABELS_JA else WEEKDAY_LABELS_ZH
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
                weekdayLabel = if (isToday) "今" else weekdayMap[dayCal.get(Calendar.DAY_OF_WEEK)].orEmpty(),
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

    /**
     * 计算「学习洞察」全局快照：
     * - 累计词卡、总掌握率、累计活跃学习天数；
     * - 四大 IT 职场场景掌握占比与到期分布；
     * - 未来 7 天（含今日当前到期+逾期）SRS 复习负荷预告；
     * - 高频易错词 Top 5 排行。
     */
    fun computeLearningInsights(
        allCards: List<StudyCard>,
        todayDate: String,
        language: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): LearningInsightsSnapshot {
        val totalLearned = allCards.size
        val totalMastered = allCards.count { it.isMastered }
        val activeDates = HashSet<String>(allCards.size)
        for (card in allCards) {
            if (card.createdDate.isNotBlank()) activeDates.add(card.createdDate)
            if (card.lastReviewedDate.isNotBlank()) activeDates.add(card.lastReviewedDate)
        }

        val concreteScenarios = listOf(
            StudyScenario.SPEC_READING,
            StudyScenario.CODE_COMMENT,
            StudyScenario.INCIDENT_REPORT,
            StudyScenario.TEAMS_CONFIRM,
        )
        val scenarioStats = concreteScenarios.map { scenario ->
            var scTotal = 0
            var scMastered = 0
            var scDue = 0
            for (card in allCards) {
                if (OfflineCardRepository.matchesScenarioCategory(card.category, scenario)) {
                    scTotal++
                    if (card.isMastered) scMastered++
                    if (isDueForReview(card, todayDate)) scDue++
                }
            }
            ScenarioMasteryStat(
                scenario = scenario,
                totalCount = scTotal,
                masteredCount = scMastered,
                dueCount = scDue,
            )
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortDateFormat = SimpleDateFormat("MM/dd", Locale.US)
        val weekdayMap = if (language == ResolvedAppLanguage.JA) WEEKDAY_LABELS_JA else WEEKDAY_LABELS_ZH
        val baseCalendar = Calendar.getInstance().apply {
            runCatching { dateFormat.parse(todayDate) }.getOrNull()?.let { time = it }
        }
        val todayDueCount = allCards.count { isDueForReview(it, todayDate) }
        val futureDueByDate = HashMap<String, Int>()
        for (card in allCards) {
            if (card.nextReviewDate.isNotBlank() && card.nextReviewDate > todayDate) {
                futureDueByDate[card.nextReviewDate] = (futureDueByDate[card.nextReviewDate] ?: 0) + 1
            }
        }
        val upcomingDue = (0..6).map { offset ->
            val dayCal = (baseCalendar.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dateKey = dateFormat.format(dayCal.time)
            val isToday = offset == 0
            ForecastDueDayStat(
                dateKey = dateKey,
                weekdayLabel = if (isToday) "今" else weekdayMap[dayCal.get(Calendar.DAY_OF_WEEK)].orEmpty(),
                shortDate = shortDateFormat.format(dayCal.time),
                dueCount = if (isToday) todayDueCount else (futureDueByDate[dateKey] ?: 0),
                isToday = isToday,
            )
        }

        val topMistakes = allCards
            .asSequence()
            .filter { it.wrongCount > 0 }
            .sortedWith(
                compareByDescending<StudyCard> { it.wrongCount }
                    .thenBy { it.isMastered }
                    .thenByDescending { it.effectiveUpdatedAtMillis },
            )
            .take(5)
            .toList()

        return LearningInsightsSnapshot(
            totalLearnedCount = totalLearned,
            totalMasteredCount = totalMastered,
            activeLearningDays = activeDates.size,
            scenarioStats = scenarioStats,
            upcomingSevenDaysDue = upcomingDue,
            topMistakeCards = topMistakes,
        )
    }

    fun buildSummaryFingerprint(todayCards: List<StudyCard>): String =
        todayCards.joinToString("|") { "${it.id}:${it.isMastered}" }
}

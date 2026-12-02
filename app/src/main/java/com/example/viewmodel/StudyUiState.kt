package com.example.viewmodel

import com.example.data.AiQuotaLedger
import com.example.data.AiQuotaTracker
import com.example.data.CardJsonCodec
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AppLanguage
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.AudioPackPrecacheProgress
import com.example.model.CommuteAutoPlayConfig
import com.example.model.DailyLearningStat
import com.example.model.DailySummaryResult
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.FolderSyncStatus
import com.example.model.GeminiModelBatchProfile
import com.example.model.GeminiModelDescriptor
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.HistoryFilter
import com.example.model.LearningInsightsSnapshot
import com.example.model.ReadingFontScale
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.TopicAudioPackSummary
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle

data class SnackbarNotification(
    val message: String,
    val actionLabel: String? = null,
    val undoDeletedCard: StudyCard? = null,
    val undoUnfavoriteCardId: String? = null,
)

/**
 * 按输入依赖分桶的不可变衍生缓存。
 * 每次状态更新仅重算输入发生变化的桶；无关字段（如粘贴文本框、趋势折叠开关等）变更时，
 * 直接复用原集合引用，避免高频输入触发全量列表重过滤与无意义重组。
 */
class StudyDerivedMemo internal constructor(
    internal val todayBucket: TodayBucket? = null,
    internal val historyBucket: HistoryBucket? = null,
    internal val historyDueReviewBucket: ReviewListBucket? = null,
    internal val favoritesBucket: FavoritesBucket? = null,
    internal val filteredFavoritesBucket: FilteredFavoritesBucket? = null,
    internal val favoriteReviewBucket: ReviewListBucket? = null,
    internal val deckTotalsBucket: DeckTotalsBucket? = null,
    internal val filteredDeckBucket: FilteredDeckBucket? = null,
) {
    /** 缓存桶不参与状态值语义比较，避免相同状态因缓存填充差异影响等价性判断。 */
    override fun equals(other: Any?): Boolean = other is StudyDerivedMemo

    override fun hashCode(): Int = 0

    internal class TodayBucket(
        val allCardsRef: List<StudyCard>,
        val todayDate: String,
        val todayCards: List<StudyCard>,
        val todayMasteredCount: Int,
        val totalMasteredCount: Int,
        val totalPendingCount: Int,
        val dueReviewCards: List<StudyCard>,
        val dueReviewCount: Int,
        val mistakeCount: Int,
    ) {
        fun matches(allCards: List<StudyCard>, date: String): Boolean =
            allCardsRef === allCards && todayDate == date
    }

    internal class HistoryBucket(
        val allCardsRef: List<StudyCard>,
        val query: String,
        val filter: HistoryFilter,
        val scenarioFilter: StudyScenario,
        val todayDate: String,
        val filteredCards: List<StudyCard>,
    ) {
        fun matches(
            allCards: List<StudyCard>,
            q: String,
            f: HistoryFilter,
            scenario: StudyScenario,
            date: String,
        ): Boolean =
            allCardsRef === allCards &&
                query == q &&
                filter == f &&
                scenarioFilter == scenario &&
                todayDate == date
    }

    internal class FavoritesBucket(
        val allCardsRef: List<StudyCard>,
        val favoriteCards: List<StudyCard>,
        val favoriteMasteredCount: Int,
        val favoritePendingCount: Int,
    ) {
        fun matches(allCards: List<StudyCard>): Boolean = allCardsRef === allCards
    }

    internal class FilteredFavoritesBucket(
        val favoriteCardsRef: List<StudyCard>,
        val query: String,
        val filter: HistoryFilter,
        val todayDate: String,
        val filteredCards: List<StudyCard>,
    ) {
        fun matches(favorites: List<StudyCard>, q: String, f: HistoryFilter, date: String): Boolean =
            favoriteCardsRef === favorites && query == q && filter == f && todayDate == date
    }

    internal class ReviewListBucket(
        val allCardsRef: List<StudyCard>,
        val reviewIdsRef: List<String>,
        val activeReviewCards: List<StudyCard>,
    ) {
        fun matches(allCards: List<StudyCard>, reviewIds: List<String>): Boolean =
            allCardsRef === allCards && reviewIdsRef === reviewIds
    }

    internal class DeckTotalsBucket(
        val entriesRef: List<DeckCatalogEntry>,
        val learnedCount: Int,
        val unlearnedCount: Int,
        val builtInCount: Int,
        val customCount: Int,
        val prefetchCount: Int,
        val personalCount: Int,
    ) {
        fun matches(entries: List<DeckCatalogEntry>): Boolean = entriesRef === entries
    }

    internal class FilteredDeckBucket(
        val entriesRef: List<DeckCatalogEntry>,
        val query: String,
        val sourceFilter: DeckSourceFilter,
        val statusFilter: DeckStudyStatusFilter,
        val scenarioFilter: StudyScenario,
        val filteredEntries: List<DeckCatalogEntry>,
    ) {
        fun matches(
            entries: List<DeckCatalogEntry>,
            q: String,
            source: DeckSourceFilter,
            status: DeckStudyStatusFilter,
            scenario: StudyScenario,
        ): Boolean =
            entriesRef === entries &&
                query == q &&
                sourceFilter == source &&
                statusFilter == status &&
                scenarioFilter == scenario
    }

    companion object {
        val EMPTY = StudyDerivedMemo()
    }
}

data class StudyUiState(
    val isLoadingInitial: Boolean = true,
    val currentTab: AppTab = AppTab.TODAY,
    val allCards: List<StudyCard> = emptyList(),
    val todayDate: String = CardJsonCodec.todayDateString(),
    val showKana: Boolean = true,
    val isRecallMaskEnabled: Boolean = false,
    val selectedScenario: StudyScenario = StudyScenario.MIXED,
    val dailyBatchCount: Int = GeminiModelOptions.DEFAULT_BATCH_COUNT,
    val apiKey: String = "",
    val modelName: String = GeminiModelOptions.DEFAULT_MODEL,
    val liveAvailableModels: List<GeminiModelDescriptor> = emptyList(),
    val isFetchingModels: Boolean = false,
    val aiQuotaLedger: AiQuotaLedger = AiQuotaLedger.empty(),
    val quotaDatePt: String = AiQuotaTracker.currentPacificDateString(),
    val isGeneratorExpanded: Boolean = false,
    val isGenerating: Boolean = false,
    val isGeneratingFromPaste: Boolean = false,
    val isGeneratingFromImage: Boolean = false,
    val reviewingHistoryCardId: String? = null,
    val quizSelections: Map<String, Int> = emptyMap(),
    val historySearchQuery: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val historyScenarioFilter: StudyScenario = StudyScenario.MIXED,
    val historyDueReviewCardIds: List<String> = emptyList(),
    val historyDueReviewInitialIndex: Int = 0,
    val favoritesSearchQuery: String = "",
    val favoritesFilter: HistoryFilter = HistoryFilter.ALL,
    val favoriteReviewCardIds: List<String> = emptyList(),
    val favoriteReviewInitialIndex: Int = 0,
    val pagerJumpVersion: Int = 0,
    val consumedPagerJumpVersion: Int = 0,
    val pagerTargetCardId: String? = null,
    val todayActiveCardId: String? = null,
    val todayActivePageFallback: Int = 0,
    val isSummaryDialogVisible: Boolean = false,
    val isGeneratingSummary: Boolean = false,
    val dailySummary: DailySummaryResult? = null,
    val dailySummaryError: String? = null,
    val dailySummaryFingerprint: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSkipWhenCompleted: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontScale: ReadingFontScale = ReadingFontScale.STANDARD,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val ttsSpeechSpeed: TtsSpeechSpeed = TtsSpeechSpeed.NATURAL,
    val ttsPreferredVoiceId: String = "",
    val ttsPlaybackMode: TtsPlaybackMode = TtsPlaybackMode.AUTO,
    val geminiTtsVoice: GeminiTtsVoice = GeminiTtsVoice.KORE,
    val isTrendExpanded: Boolean = false,
    val isQuickSwipeMarkEnabled: Boolean = true,
    val isOnline: Boolean = true,
    val prefetchQueueCount: Int = 0,
    val availableCustomDeckCount: Int = 0,
    val totalCustomDeckCount: Int = 0,
    val availableBuiltInCount: Int = 0,
    val totalBuiltInDeckCount: Int = 0,
    val isPrefetchingOffline: Boolean = false,
    val pasteSourceText: String = "",
    val autoFavoritePastedCards: Boolean = true,
    val pasteModeRequestVersion: Int = 0,
    val offlineDrawModeRequestVersion: Int = 0,
    val widgetSheetRequestVersion: Int = 0,
    val widgetFeedMode: WidgetFeedMode = WidgetFeedMode.SMART_PRIORITY,
    val widgetVisualStyle: WidgetVisualStyle = WidgetVisualStyle.STATIONERY,
    val widgetRecallMaskEnabled: Boolean = false,
    val widgetShowKana: Boolean = true,
    val widgetAutoRotateEnabled: Boolean = true,
    val activeWidgetCount: Int = 0,
    val pendingParsedCards: List<StudyCard> = emptyList(),
    val selectedParsedCardIds: Set<String> = emptySet(),
    val parsedDuplicateTermKeys: Set<String> = emptySet(),
    val isDeckBrowserOpen: Boolean = false,
    val isDeckCatalogLoading: Boolean = false,
    val deckCatalogEntries: List<DeckCatalogEntry> = emptyList(),
    val deckSearchQuery: String = "",
    val deckSourceFilter: DeckSourceFilter = DeckSourceFilter.ALL,
    val deckStatusFilter: DeckStudyStatusFilter = DeckStudyStatusFilter.ALL,
    val deckScenarioFilter: StudyScenario = StudyScenario.MIXED,
    val previewingDeckKey: String? = null,
    val folderSyncTreeUri: String = "",
    val folderSyncDisplayName: String = "",
    val folderSyncAutoEnabled: Boolean = true,
    val folderSyncStatus: FolderSyncStatus = FolderSyncStatus.UNBOUND,
    val folderSyncLastSyncedAtMillis: Long = 0L,
    val folderSyncErrorMessage: String? = null,
    // Batch 2: 通勤盲听偏好、AI 单卡重生成状态与 5 个后增专题包按需预缓进度
    val commuteAutoPlayConfig: CommuteAutoPlayConfig = CommuteAutoPlayConfig(),
    val isRegeneratingCardExample: Boolean = false,
    val topicAudioPacks: List<TopicAudioPackSummary> = emptyList(),
    val isLoadingTopicAudioPacks: Boolean = false,
    val audioPackPrecache: AudioPackPrecacheProgress? = null,
    // 预计算的 7 日学习趋势、本周掌握数、连续学习天数与学习洞察（仅在 allCards 或 todayDate 变化时更新）
    val lastSevenDaysStats: List<DailyLearningStat> = emptyList(),
    val weeklyMasteredCount: Int = 0,
    val weeklyStreakDays: Int = 0,
    val learningInsights: LearningInsightsSnapshot = LearningInsightsSnapshot(),
    val derivedMemo: StudyDerivedMemo = StudyDerivedMemo.EMPTY,
) {
    val isFolderSyncBound: Boolean
        get() = folderSyncTreeUri.isNotBlank()

    val hasPendingTodayPagerJump: Boolean
        get() = pagerJumpVersion > consumedPagerJumpVersion

    /**
     * 解析今日卡片翻页器的当前有效索引：
     * 1. 若有未消费的显式跳转指令（抽卡、AI 制卡、原文入库、小组件直达），优先定位目标页；
     * 2. 否则优先按上次停留的 todayActiveCardId 查找（即使期间新插入卡片也不会错位）；
     * 3. 若原卡片被删除，安全回落至 todayActivePageFallback。
     */
    fun resolveTodayPagerIndex(): Int {
        val cards = todayCards
        if (cards.isEmpty()) return 0
        if (hasPendingTodayPagerJump) {
            return pagerTargetCardId
                ?.let { id -> cards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                ?: 0
        }
        val indexById = todayActiveCardId
            ?.let { id -> cards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        if (indexById != null) return indexById
        return todayActivePageFallback.coerceIn(0, cards.lastIndex)
    }

    val activeModelProfile: GeminiModelBatchProfile
        get() = GeminiModelOptions.resolveBatchProfile(modelName, liveAvailableModels)

    val effectiveBatchOptions: List<Int>
        get() = activeModelProfile.batchOptions

    val effectiveBatchCount: Int
        get() = GeminiModelOptions.normalizeBatchCount(dailyBatchCount, activeModelProfile)

    val effectivePrefetchCount: Int
        get() = activeModelProfile.maxBatchCount

    val hasPendingParsedReview: Boolean
        get() = pendingParsedCards.isNotEmpty()

    val selectedParsedCount: Int
        get() = pendingParsedCards.count { it.id in selectedParsedCardIds }

    val totalOfflineAvailableCount: Int
        get() = prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount

    val currentModelQuota: AiModelQuotaSnapshot
        get() = aiQuotaLedger.snapshotFor(modelName, quotaDatePt)

    fun quotaSnapshotFor(targetModel: String): AiModelQuotaSnapshot =
        aiQuotaLedger.snapshotFor(GeminiModelOptions.sanitizeModelName(targetModel), quotaDatePt)

    val todayCards: List<StudyCard>
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.todayCards
            ?: allCards.filter { it.createdDate == todayDate }

    val todayMasteredCount: Int
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.todayMasteredCount
            ?: todayCards.count { it.isMastered }

    val reviewingHistoryCard: StudyCard?
        get() = reviewingHistoryCardId?.let { id -> allCards.firstOrNull { it.id == id } }

    val totalMasteredCount: Int
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.totalMasteredCount
            ?: allCards.count { it.isMastered }

    val totalPendingCount: Int
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.totalPendingCount
            ?: allCards.count { !it.isMastered }

    val dueReviewCards: List<StudyCard>
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.dueReviewCards
            ?: StudyCardOperations.computeDueReviewCards(allCards, todayDate)

    val dueReviewCount: Int
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.dueReviewCount
            ?: dueReviewCards.size

    val mistakeCount: Int
        get() = derivedMemo.todayBucket?.takeIf { it.matches(allCards, todayDate) }?.mistakeCount
            ?: allCards.count { it.wrongCount > 0 }

    val filteredHistoryCards: List<StudyCard>
        get() = derivedMemo.historyBucket
            ?.takeIf { it.matches(allCards, historySearchQuery, historyFilter, historyScenarioFilter, todayDate) }
            ?.filteredCards
            ?: StudyCardOperations.filterStudyCards(
                cards = allCards,
                rawQuery = historySearchQuery,
                filter = historyFilter,
                scenarioFilter = historyScenarioFilter,
                todayDate = todayDate,
            )

    val activeHistoryDueReviewCards: List<StudyCard>
        get() = derivedMemo.historyDueReviewBucket
            ?.takeIf { it.matches(allCards, historyDueReviewCardIds) }
            ?.activeReviewCards
            ?: StudyCardOperations.resolveReviewCardsByIds(allCards, historyDueReviewCardIds)

    val isReviewingHistoryDue: Boolean
        get() = activeHistoryDueReviewCards.isNotEmpty()

    val favoriteCards: List<StudyCard>
        get() = derivedMemo.favoritesBucket?.takeIf { it.matches(allCards) }?.favoriteCards
            ?: allCards.filter { it.isFavorite }

    val favoriteMasteredCount: Int
        get() = derivedMemo.favoritesBucket?.takeIf { it.matches(allCards) }?.favoriteMasteredCount
            ?: favoriteCards.count { it.isMastered }

    val favoritePendingCount: Int
        get() = derivedMemo.favoritesBucket?.takeIf { it.matches(allCards) }?.favoritePendingCount
            ?: favoriteCards.count { !it.isMastered }

    val filteredFavoriteCards: List<StudyCard>
        get() {
            val favs = favoriteCards
            return derivedMemo.filteredFavoritesBucket
                ?.takeIf { it.matches(favs, favoritesSearchQuery, favoritesFilter, todayDate) }
                ?.filteredCards
                ?: StudyCardOperations.filterStudyCards(
                    cards = favs,
                    rawQuery = favoritesSearchQuery,
                    filter = favoritesFilter,
                    todayDate = todayDate,
                )
        }

    val activeFavoriteReviewCards: List<StudyCard>
        get() = derivedMemo.favoriteReviewBucket
            ?.takeIf { it.matches(allCards, favoriteReviewCardIds) }
            ?.activeReviewCards
            ?: StudyCardOperations.resolveReviewCardsByIds(allCards, favoriteReviewCardIds)

    val isReviewingFavorites: Boolean
        get() = activeFavoriteReviewCards.isNotEmpty()

    val deckTotalCount: Int
        get() = deckCatalogEntries.size

    val deckLearnedCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.learnedCount
            ?: deckCatalogEntries.count { it.isLearned }

    val deckUnlearnedCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.unlearnedCount
            ?: deckCatalogEntries.count { !it.isLearned }

    val deckBuiltInCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.builtInCount
            ?: deckCatalogEntries.count { it.origin == DeckOrigin.BUILTIN }

    val deckCustomCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.customCount
            ?: deckCatalogEntries.count { it.origin == DeckOrigin.CUSTOM }

    val deckPrefetchCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.prefetchCount
            ?: deckCatalogEntries.count { it.origin == DeckOrigin.PREFETCH }

    val deckPersonalCount: Int
        get() = derivedMemo.deckTotalsBucket?.takeIf { it.matches(deckCatalogEntries) }?.personalCount
            ?: deckCatalogEntries.count { it.origin == DeckOrigin.PERSONAL }

    val previewingDeckEntry: DeckCatalogEntry?
        get() = previewingDeckKey?.let { key -> deckCatalogEntries.firstOrNull { it.normalizedKey == key } }

    val filteredDeckEntries: List<DeckCatalogEntry>
        get() = derivedMemo.filteredDeckBucket
            ?.takeIf {
                it.matches(
                    entries = deckCatalogEntries,
                    q = deckSearchQuery,
                    source = deckSourceFilter,
                    status = deckStatusFilter,
                    scenario = deckScenarioFilter,
                )
            }
            ?.filteredEntries
            ?: StudyCardOperations.filterDeckEntries(
                entries = deckCatalogEntries,
                rawQuery = deckSearchQuery,
                sourceFilter = deckSourceFilter,
                statusFilter = deckStatusFilter,
                scenarioFilter = deckScenarioFilter,
            )

    /**
     * 基于当前卡片集合与今日日期重新计算 7 日趋势、本周掌握总量与连续学习天数。
     */
    fun withComputedWeeklyStats(
        resolvedLanguage: ResolvedAppLanguage = ResolvedAppLanguage.ZH,
    ): StudyUiState {
        val snapshot = StudyCardOperations.computeWeeklyStats(
            allCards = allCards,
            todayDate = todayDate,
            language = resolvedLanguage,
        )
        val insights = StudyCardOperations.computeLearningInsights(
            allCards = allCards,
            todayDate = todayDate,
            language = resolvedLanguage,
        )
        return copy(
            lastSevenDaysStats = snapshot.lastSevenDaysStats,
            weeklyMasteredCount = snapshot.weeklyMasteredCount,
            weeklyStreakDays = snapshot.weeklyStreakDays,
            learningInsights = insights,
        )
    }

    /**
     * 仅重建输入依赖发生变化的缓存桶，无关字段更新时零开销复用全部集合引用。
     */
    internal fun withRefreshedMemo(): StudyUiState {
        val prev = derivedMemo

        val nextToday = if (prev.todayBucket?.matches(allCards, todayDate) == true) {
            prev.todayBucket
        } else {
            val todayList = allCards.filter { it.createdDate == todayDate }
            var totalMastered = 0
            var mistakes = 0
            for (card in allCards) {
                if (card.isMastered) totalMastered++
                if (card.wrongCount > 0) mistakes++
            }
            val dueList = StudyCardOperations.computeDueReviewCards(allCards, todayDate)
            StudyDerivedMemo.TodayBucket(
                allCardsRef = allCards,
                todayDate = todayDate,
                todayCards = todayList,
                todayMasteredCount = todayList.count { it.isMastered },
                totalMasteredCount = totalMastered,
                totalPendingCount = allCards.size - totalMastered,
                dueReviewCards = dueList,
                dueReviewCount = dueList.size,
                mistakeCount = mistakes,
            )
        }

        val nextHistory = if (
            prev.historyBucket?.matches(
                allCards = allCards,
                q = historySearchQuery,
                f = historyFilter,
                scenario = historyScenarioFilter,
                date = todayDate,
            ) == true
        ) {
            prev.historyBucket
        } else {
            StudyDerivedMemo.HistoryBucket(
                allCardsRef = allCards,
                query = historySearchQuery,
                filter = historyFilter,
                scenarioFilter = historyScenarioFilter,
                todayDate = todayDate,
                filteredCards = StudyCardOperations.filterStudyCards(
                    cards = allCards,
                    rawQuery = historySearchQuery,
                    filter = historyFilter,
                    scenarioFilter = historyScenarioFilter,
                    todayDate = todayDate,
                ),
            )
        }

        val nextHistoryDueReview = if (
            prev.historyDueReviewBucket?.matches(allCards, historyDueReviewCardIds) == true
        ) {
            prev.historyDueReviewBucket
        } else {
            StudyDerivedMemo.ReviewListBucket(
                allCardsRef = allCards,
                reviewIdsRef = historyDueReviewCardIds,
                activeReviewCards = StudyCardOperations.resolveReviewCardsByIds(allCards, historyDueReviewCardIds),
            )
        }

        val nextFavorites = if (prev.favoritesBucket?.matches(allCards) == true) {
            prev.favoritesBucket
        } else {
            val favs = allCards.filter { it.isFavorite }
            val favMastered = favs.count { it.isMastered }
            StudyDerivedMemo.FavoritesBucket(
                allCardsRef = allCards,
                favoriteCards = favs,
                favoriteMasteredCount = favMastered,
                favoritePendingCount = favs.size - favMastered,
            )
        }

        val nextFilteredFavorites = if (
            prev.filteredFavoritesBucket?.matches(
                favorites = nextFavorites.favoriteCards,
                q = favoritesSearchQuery,
                f = favoritesFilter,
                date = todayDate,
            ) == true
        ) {
            prev.filteredFavoritesBucket
        } else {
            StudyDerivedMemo.FilteredFavoritesBucket(
                favoriteCardsRef = nextFavorites.favoriteCards,
                query = favoritesSearchQuery,
                filter = favoritesFilter,
                todayDate = todayDate,
                filteredCards = StudyCardOperations.filterStudyCards(
                    cards = nextFavorites.favoriteCards,
                    rawQuery = favoritesSearchQuery,
                    filter = favoritesFilter,
                    todayDate = todayDate,
                ),
            )
        }

        val nextFavoriteReview = if (
            prev.favoriteReviewBucket?.matches(allCards, favoriteReviewCardIds) == true
        ) {
            prev.favoriteReviewBucket
        } else {
            StudyDerivedMemo.ReviewListBucket(
                allCardsRef = allCards,
                reviewIdsRef = favoriteReviewCardIds,
                activeReviewCards = StudyCardOperations.resolveReviewCardsByIds(allCards, favoriteReviewCardIds),
            )
        }

        val nextDeckTotals = if (prev.deckTotalsBucket?.matches(deckCatalogEntries) == true) {
            prev.deckTotalsBucket
        } else {
            var learned = 0
            var builtIn = 0
            var custom = 0
            var prefetch = 0
            var personal = 0
            for (entry in deckCatalogEntries) {
                if (entry.isLearned) learned++
                when (entry.origin) {
                    DeckOrigin.BUILTIN -> builtIn++
                    DeckOrigin.CUSTOM -> custom++
                    DeckOrigin.PREFETCH -> prefetch++
                    DeckOrigin.PERSONAL -> personal++
                }
            }
            StudyDerivedMemo.DeckTotalsBucket(
                entriesRef = deckCatalogEntries,
                learnedCount = learned,
                unlearnedCount = deckCatalogEntries.size - learned,
                builtInCount = builtIn,
                customCount = custom,
                prefetchCount = prefetch,
                personalCount = personal,
            )
        }

        val nextFilteredDeck = if (
            prev.filteredDeckBucket?.matches(
                entries = deckCatalogEntries,
                q = deckSearchQuery,
                source = deckSourceFilter,
                status = deckStatusFilter,
                scenario = deckScenarioFilter,
            ) == true
        ) {
            prev.filteredDeckBucket
        } else {
            StudyDerivedMemo.FilteredDeckBucket(
                entriesRef = deckCatalogEntries,
                query = deckSearchQuery,
                sourceFilter = deckSourceFilter,
                statusFilter = deckStatusFilter,
                scenarioFilter = deckScenarioFilter,
                filteredEntries = StudyCardOperations.filterDeckEntries(
                    entries = deckCatalogEntries,
                    rawQuery = deckSearchQuery,
                    sourceFilter = deckSourceFilter,
                    statusFilter = deckStatusFilter,
                    scenarioFilter = deckScenarioFilter,
                ),
            )
        }

        if (
            nextToday === prev.todayBucket &&
            nextHistory === prev.historyBucket &&
            nextHistoryDueReview === prev.historyDueReviewBucket &&
            nextFavorites === prev.favoritesBucket &&
            nextFilteredFavorites === prev.filteredFavoritesBucket &&
            nextFavoriteReview === prev.favoriteReviewBucket &&
            nextDeckTotals === prev.deckTotalsBucket &&
            nextFilteredDeck === prev.filteredDeckBucket
        ) {
            return this
        }

        return copy(
            derivedMemo = StudyDerivedMemo(
                todayBucket = nextToday,
                historyBucket = nextHistory,
                historyDueReviewBucket = nextHistoryDueReview,
                favoritesBucket = nextFavorites,
                filteredFavoritesBucket = nextFilteredFavorites,
                favoriteReviewBucket = nextFavoriteReview,
                deckTotalsBucket = nextDeckTotals,
                filteredDeckBucket = nextFilteredDeck,
            ),
        )
    }
}

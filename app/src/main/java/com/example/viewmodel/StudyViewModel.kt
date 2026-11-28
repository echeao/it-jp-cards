package com.example.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CardJsonCodec
import com.example.data.CardStorage
import com.example.data.GeminiApiClient
import com.example.data.NetworkMonitor
import com.example.data.OfflineCardRepository
import com.example.data.SampleTestDataProvider
import com.example.data.SettingsStorage
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.DailyLearningStat
import com.example.model.DailySummaryResult
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.HistoryFilter
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SnackbarNotification(
    val message: String,
    val actionLabel: String? = null,
    val undoDeletedCard: StudyCard? = null,
    val undoUnfavoriteCardId: String? = null,
)

data class StudyUiState(
    val isLoadingInitial: Boolean = true,
    val currentTab: AppTab = AppTab.TODAY,
    val allCards: List<StudyCard> = emptyList(),
    val todayDate: String = CardJsonCodec.todayDateString(),
    val showKana: Boolean = true,
    val selectedScenario: StudyScenario = StudyScenario.MIXED,
    val dailyBatchCount: Int = 3,
    val apiKey: String = "",
    val modelName: String = GeminiModelOptions.DEFAULT_MODEL,
    val isGeneratorExpanded: Boolean = true,
    val isGenerating: Boolean = false,
    val reviewingHistoryCardId: String? = null,
    val quizSelections: Map<String, Int> = emptyMap(),
    val historySearchQuery: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val favoritesSearchQuery: String = "",
    val favoritesFilter: HistoryFilter = HistoryFilter.ALL,
    val favoriteReviewCardIds: List<String> = emptyList(),
    val favoriteReviewInitialIndex: Int = 0,
    val pagerJumpVersion: Int = 0,
    val isSummaryDialogVisible: Boolean = false,
    val isGeneratingSummary: Boolean = false,
    val dailySummary: DailySummaryResult? = null,
    val dailySummaryError: String? = null,
    val dailySummaryFingerprint: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val fontScale: ReadingFontScale = ReadingFontScale.STANDARD,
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
    val isDeckBrowserOpen: Boolean = false,
    val isDeckCatalogLoading: Boolean = false,
    val deckCatalogEntries: List<DeckCatalogEntry> = emptyList(),
    val deckSearchQuery: String = "",
    val deckSourceFilter: DeckSourceFilter = DeckSourceFilter.ALL,
    val deckStatusFilter: DeckStudyStatusFilter = DeckStudyStatusFilter.ALL,
    val deckScenarioFilter: StudyScenario = StudyScenario.MIXED,
    val previewingDeckKey: String? = null,
    // 预计算的 7 日学习趋势、本周掌握数与连续学习天数（仅在 allCards 或 todayDate 变化时更新）
    val lastSevenDaysStats: List<DailyLearningStat> = emptyList(),
    val weeklyMasteredCount: Int = 0,
    val weeklyStreakDays: Int = 0,
) {
    val totalOfflineAvailableCount: Int
        get() = prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount

    val todayCards: List<StudyCard> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        allCards.filter { it.createdDate == todayDate }
    }

    val todayMasteredCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        todayCards.count { it.isMastered }
    }

    val reviewingHistoryCard: StudyCard?
        get() = reviewingHistoryCardId?.let { id -> allCards.firstOrNull { it.id == id } }

    val totalMasteredCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        allCards.count { it.isMastered }
    }

    val totalPendingCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        allCards.count { !it.isMastered }
    }

    val filteredHistoryCards: List<StudyCard> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val query = historySearchQuery.trim().lowercase()
        allCards.filter { card ->
            val matchesFilter = when (historyFilter) {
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

    val favoriteCards: List<StudyCard> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        allCards.filter { it.isFavorite }
    }

    val favoriteMasteredCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        favoriteCards.count { it.isMastered }
    }

    val favoritePendingCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        favoriteCards.count { !it.isMastered }
    }

    val filteredFavoriteCards: List<StudyCard> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val query = favoritesSearchQuery.trim().lowercase()
        favoriteCards.filter { card ->
            val matchesFilter = when (favoritesFilter) {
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

    val activeFavoriteReviewCards: List<StudyCard> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (favoriteReviewCardIds.isEmpty()) {
            emptyList()
        } else {
            val byId = allCards.associateBy { it.id }
            favoriteReviewCardIds.mapNotNull { byId[it] }
        }
    }

    val isReviewingFavorites: Boolean
        get() = activeFavoriteReviewCards.isNotEmpty()

    val deckTotalCount: Int
        get() = deckCatalogEntries.size

    val deckLearnedCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { it.isLearned }
    }

    val deckUnlearnedCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { !it.isLearned }
    }

    val deckBuiltInCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { it.origin == DeckOrigin.BUILTIN }
    }

    val deckCustomCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { it.origin == DeckOrigin.CUSTOM }
    }

    val deckPrefetchCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { it.origin == DeckOrigin.PREFETCH }
    }

    val deckPersonalCount: Int by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deckCatalogEntries.count { it.origin == DeckOrigin.PERSONAL }
    }

    val previewingDeckEntry: DeckCatalogEntry?
        get() = previewingDeckKey?.let { key -> deckCatalogEntries.firstOrNull { it.normalizedKey == key } }

    val filteredDeckEntries: List<DeckCatalogEntry> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val query = deckSearchQuery.trim().lowercase()
        deckCatalogEntries.filter { entry ->
            val matchesSource = when (deckSourceFilter) {
                DeckSourceFilter.ALL -> true
                DeckSourceFilter.BUILTIN -> entry.origin == DeckOrigin.BUILTIN
                DeckSourceFilter.CUSTOM -> entry.origin == DeckOrigin.CUSTOM
                DeckSourceFilter.PREFETCH -> entry.origin == DeckOrigin.PREFETCH
                DeckSourceFilter.PERSONAL -> entry.origin == DeckOrigin.PERSONAL
            }
            if (!matchesSource) return@filter false

            val matchesStatus = when (deckStatusFilter) {
                DeckStudyStatusFilter.ALL -> true
                DeckStudyStatusFilter.UNLEARNED -> !entry.isLearned
                DeckStudyStatusFilter.LEARNED -> entry.isLearned
            }
            if (!matchesStatus) return@filter false

            if (!OfflineCardRepository.matchesScenarioCategory(entry.card.category, deckScenarioFilter)) {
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

    /**
     * 基于当前卡片集合与今日日期重新计算 7 日趋势、本周掌握总量与连续学习天数。
     */
    fun withComputedWeeklyStats(): StudyUiState {
        val stats = computeLastSevenDaysStats(allCards = allCards, todayDate = todayDate)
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
        return copy(
            lastSevenDaysStats = stats,
            weeklyMasteredCount = masteredSum,
            weeklyStreakDays = streak,
        )
    }

    companion object {
        private val WEEKDAY_LABELS = mapOf(
            Calendar.SUNDAY to "日",
            Calendar.MONDAY to "一",
            Calendar.TUESDAY to "二",
            Calendar.WEDNESDAY to "三",
            Calendar.THURSDAY to "四",
            Calendar.FRIDAY to "五",
            Calendar.SATURDAY to "六",
        )

        private fun computeLastSevenDaysStats(
            allCards: List<StudyCard>,
            todayDate: String,
        ): List<DailyLearningStat> {
            val groupedByDate = allCards.groupBy { it.createdDate }
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val shortDateFormat = SimpleDateFormat("MM/dd", Locale.US)
            val baseCalendar = Calendar.getInstance().apply {
                runCatching { dateFormat.parse(todayDate) }.getOrNull()?.let { time = it }
            }
            return (-6..0).map { offset ->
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
        }
    }
}

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStorage = SettingsStorage(application)
    private val cardStorage = CardStorage(application)
    private val geminiApiClient = GeminiApiClient()
    private val networkMonitor = NetworkMonitor(application)
    private val offlineRepository = OfflineCardRepository(application)

    /** 串行化主卡片库合并与落盘操作，防止快速连续操作时旧快照覆写新状态。 */
    private val cardPersistMutex = Mutex()

    private val _uiState = MutableStateFlow(StudyUiState().withComputedWeeklyStats())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarNotification>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<SnackbarNotification> = _snackbarEvents.asSharedFlow()

    init {
        networkMonitor.start()
        observeConnectivity()
        loadInitialData()
    }

    override fun onCleared() {
        networkMonitor.stop()
        super.onCleared()
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
    }

    private fun loadInitialData() {
        val settings = settingsStorage.load()
        val today = CardJsonCodec.todayDateString()
        _uiState.update {
            it.copy(
                todayDate = today,
                showKana = settings.showKana,
                selectedScenario = settings.selectedScenario,
                dailyBatchCount = settings.dailyBatchCount,
                apiKey = settings.apiKey,
                modelName = settings.modelName,
                reminderEnabled = settings.reminderEnabled,
                reminderHour = settings.reminderHour,
                reminderMinute = settings.reminderMinute,
                themeMode = settings.themeMode,
                fontScale = settings.fontScale,
                ttsSpeechSpeed = settings.ttsSpeechSpeed,
                ttsPreferredVoiceId = settings.ttsPreferredVoiceId,
                ttsPlaybackMode = settings.ttsPlaybackMode,
                geminiTtsVoice = settings.geminiTtsVoice,
                isOnline = networkMonitor.isOnline.value,
            )
        }

        if (settings.reminderEnabled) {
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = settings.reminderHour,
                minute = settings.reminderMinute,
            )
        }

        viewModelScope.launch {
            var loadedCards = cardStorage.loadAllCards()
            if (!settings.demoDataSeeded) {
                val (merged, addedCount) = mergeCardsWithoutDuplicates(
                    existing = loadedCards,
                    incoming = SampleTestDataProvider.buildSampleCards(),
                )
                if (addedCount > 0) {
                    cardStorage.saveAllCards(merged)
                    loadedCards = merged
                }
                settingsStorage.markDemoDataSeeded()
            }
            val queuedCards = offlineRepository.loadPrefetchQueue()
            val customDeck = offlineRepository.loadCustomOfflineDeck()
            val builtInDeck = offlineRepository.loadBuiltInDeck()
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(loadedCards)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(loadedCards)
            val hasTodayCards = loadedCards.any { it.createdDate == today }
            _uiState.update {
                it.copy(
                    isLoadingInitial = false,
                    allCards = loadedCards,
                    isGeneratorExpanded = !hasTodayCards,
                    isTrendExpanded = false,
                    prefetchQueueCount = queuedCards.size,
                    availableCustomDeckCount = customRemaining,
                    totalCustomDeckCount = customDeck.size,
                    availableBuiltInCount = builtInRemaining,
                    totalBuiltInDeckCount = builtInDeck.size,
                ).withComputedWeeklyStats()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { state ->
            if (tab == AppTab.FAVORITES && state.currentTab == AppTab.FAVORITES && state.isReviewingFavorites) {
                state.copy(
                    favoriteReviewCardIds = emptyList(),
                    favoriteReviewInitialIndex = 0,
                )
            } else {
                state.copy(currentTab = tab)
            }
        }
    }

    fun toggleGlobalKana() {
        val next = !_uiState.value.showKana
        settingsStorage.saveShowKana(next)
        _uiState.update { it.copy(showKana = next) }
    }

    fun toggleGeneratorExpanded() {
        _uiState.update { it.copy(isGeneratorExpanded = !it.isGeneratorExpanded) }
    }

    fun toggleTrendExpanded() {
        _uiState.update { it.copy(isTrendExpanded = !it.isTrendExpanded) }
    }

    fun toggleQuickSwipeMark() {
        val next = !_uiState.value.isQuickSwipeMarkEnabled
        _uiState.update { it.copy(isQuickSwipeMarkEnabled = next) }
        emitMessage(if (next) "已开启左右滑动快速标记" else "已切换为自由滑动切卡")
    }

    fun selectThemeMode(mode: AppThemeMode) {
        settingsStorage.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun selectFontScale(scale: ReadingFontScale) {
        settingsStorage.saveFontScale(scale)
        _uiState.update { it.copy(fontScale = scale) }
    }

    fun selectTtsSpeechSpeed(speed: TtsSpeechSpeed) {
        settingsStorage.saveTtsSpeechSpeed(speed)
        _uiState.update { it.copy(ttsSpeechSpeed = speed) }
    }

    fun selectTtsPreferredVoice(voiceId: String) {
        val cleaned = voiceId.trim()
        settingsStorage.saveTtsPreferredVoiceId(cleaned)
        _uiState.update { it.copy(ttsPreferredVoiceId = cleaned) }
    }

    fun selectTtsPlaybackMode(mode: TtsPlaybackMode) {
        settingsStorage.saveTtsPlaybackMode(mode)
        _uiState.update { it.copy(ttsPlaybackMode = mode) }
    }

    fun selectGeminiTtsVoice(voice: GeminiTtsVoice) {
        settingsStorage.saveGeminiTtsVoice(voice)
        _uiState.update { it.copy(geminiTtsVoice = voice) }
    }

    fun selectScenario(scenario: StudyScenario) {
        settingsStorage.saveSelectedScenario(scenario)
        _uiState.update { it.copy(selectedScenario = scenario) }
    }

    fun selectBatchCount(count: Int) {
        settingsStorage.saveBatchCount(count)
        _uiState.update { it.copy(dailyBatchCount = count) }
    }

    fun saveApiSettings(apiKey: String, modelName: String) {
        val trimmedKey = apiKey.trim()
        settingsStorage.saveApiConfig(trimmedKey, modelName)
        _uiState.update {
            it.copy(
                apiKey = trimmedKey,
                modelName = modelName,
            )
        }
        emitMessage("已保存 API 与模型配置（$modelName）")
    }

    fun generateTodayCards() {
        val state = _uiState.value
        if (state.isGenerating) return

        if (!state.isOnline) {
            drawOfflineCards()
            return
        }

        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage("尚未配置 Gemini API Key，请先前往「设置 / 备份」填写，或直接使用「离线抽卡」")
            return
        }

        val today = CardJsonCodec.todayDateString()
        val recentTerms = state.allCards
            .take(30)
            .map { it.targetTerm }
            .distinct()

        _uiState.update { it.copy(isGenerating = true, todayDate = today) }

        viewModelScope.launch {
            val result = geminiApiClient.generateCards(
                apiKey = trimmedKey,
                modelName = state.modelName,
                scenario = state.selectedScenario,
                batchCount = state.dailyBatchCount,
                recentLearnedTerms = recentTerms,
            )

            result.onSuccess { generatedCards ->
                val updatedList = cardPersistMutex.withLock {
                    val latest = _uiState.value.allCards
                    (generatedCards + latest).sortedByDescending { it.createdAtMillis }
                        .also { cardStorage.saveAllCards(it) }
                }
                val customRemaining = offlineRepository.countAvailableCustomDeckCards(updatedList)
                val builtInRemaining = offlineRepository.countAvailableBuiltInCards(updatedList)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        allCards = updatedList,
                        todayDate = today,
                        isGeneratorExpanded = false,
                        reviewingHistoryCardId = null,
                        pagerJumpVersion = it.pagerJumpVersion + 1,
                        availableCustomDeckCount = customRemaining,
                        availableBuiltInCount = builtInRemaining,
                    ).withComputedWeeklyStats()
                }
                emitMessage("成功生成 ${generatedCards.size} 张新卡片")
            }.onFailure { error ->
                _uiState.update { it.copy(isGenerating = false) }
                emitMessage(error.message ?: "生成失败，请检查网络或 API Key")
            }
        }
    }

    fun updatePasteSourceText(text: String) {
        _uiState.update { it.copy(pasteSourceText = text) }
    }

    fun setAutoFavoritePastedCards(enabled: Boolean) {
        _uiState.update { it.copy(autoFavoritePastedCards = enabled) }
    }

    fun generateCardsFromPastedText() {
        val state = _uiState.value
        if (state.isGenerating) return

        val sourceText = state.pasteSourceText.trim()
        if (sourceText.isEmpty()) {
            emitMessage("请先粘贴需要解析的日语原文、仕様書片段或生词")
            return
        }
        if (!state.isOnline) {
            emitMessage("当前处于离线状态，原文精准解析需要连接网络调用 Gemini API")
            return
        }
        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage("尚未配置 Gemini API Key，请先前往「设置 / 备份」填写后再解析原文")
            return
        }

        val today = CardJsonCodec.todayDateString()
        val recentTerms = state.allCards.take(30).map { it.targetTerm }.distinct()
        val autoStar = state.autoFavoritePastedCards

        _uiState.update { it.copy(isGenerating = true, todayDate = today) }

        viewModelScope.launch {
            val result = geminiApiClient.generateCardsFromSourceText(
                apiKey = trimmedKey,
                modelName = state.modelName,
                sourceText = sourceText,
                scenario = state.selectedScenario,
                maxCards = state.dailyBatchCount,
                recentLearnedTerms = recentTerms,
            )

            result.onSuccess { extractedCards ->
                val stamped = extractedCards.map { card ->
                    if (autoStar) card.copy(isFavorite = true) else card
                }
                val (finalList, addedCount) = cardPersistMutex.withLock {
                    val latest = _uiState.value.allCards
                    val (merged, added) = mergeCardsWithoutDuplicates(
                        existing = latest,
                        incoming = stamped,
                    )
                    val resolved = if (added > 0) {
                        merged
                    } else {
                        // 若用户粘贴已学过的词条，仍允许额外入库本次语境定制卡片
                        (stamped + latest).sortedByDescending { it.createdAtMillis }
                    }
                    cardStorage.saveAllCards(resolved)
                    resolved to added
                }
                val customRemaining = offlineRepository.countAvailableCustomDeckCards(finalList)
                val builtInRemaining = offlineRepository.countAvailableBuiltInCards(finalList)
                val effectiveCount = if (addedCount > 0) addedCount else stamped.size
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        allCards = finalList,
                        todayDate = today,
                        isGeneratorExpanded = false,
                        pasteSourceText = "",
                        reviewingHistoryCardId = null,
                        pagerJumpVersion = it.pagerJumpVersion + 1,
                        availableCustomDeckCount = customRemaining,
                        availableBuiltInCount = builtInRemaining,
                    ).withComputedWeeklyStats()
                }
                val favHint = if (autoStar) "并已自动加入收藏夹" else ""
                emitMessage("已从原文精准解析并入库 $effectiveCount 张新词卡$favHint")
            }.onFailure { error ->
                _uiState.update { it.copy(isGenerating = false) }
                emitMessage(error.message ?: "原文解析失败，请检查网络或 API Key")
            }
        }
    }

    fun drawOfflineCards() {
        val state = _uiState.value
        if (state.isGenerating) return

        val today = CardJsonCodec.todayDateString()
        viewModelScope.launch {
            val (drawResult, updatedList) = cardPersistMutex.withLock {
                val latest = _uiState.value.allCards
                val currentQueue = offlineRepository.loadPrefetchQueue()
                val drawn = offlineRepository.drawOfflineCards(
                    scenario = state.selectedScenario,
                    batchCount = state.dailyBatchCount,
                    existingCards = latest,
                    currentQueue = currentQueue,
                    todayDate = today,
                )
                val nextList = if (drawn.cards.isEmpty()) {
                    latest
                } else {
                    (drawn.cards + latest).sortedByDescending { it.createdAtMillis }
                        .also { cardStorage.saveAllCards(it) }
                }
                drawn to nextList
            }

            if (drawResult.cards.isEmpty()) {
                _uiState.update {
                    it.copy(
                        prefetchQueueCount = drawResult.remainingPrefetchQueue.size,
                        availableCustomDeckCount = 0,
                        availableBuiltInCount = 0,
                    )
                }
                emitMessage("当前离线词库已全部学完，可在设置页导入 500+ 离线词库包或预缓存新卡片")
                return@launch
            }

            val customRemaining = offlineRepository.countAvailableCustomDeckCards(updatedList)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(updatedList)

            _uiState.update {
                it.copy(
                    allCards = updatedList,
                    todayDate = today,
                    isGeneratorExpanded = false,
                    reviewingHistoryCardId = null,
                    pagerJumpVersion = it.pagerJumpVersion + 1,
                    prefetchQueueCount = drawResult.remainingPrefetchQueue.size,
                    availableCustomDeckCount = customRemaining,
                    availableBuiltInCount = builtInRemaining,
                ).withComputedWeeklyStats()
            }

            val sourceParts = buildList {
                if (drawResult.fromPrefetchCount > 0) add("缓冲池 ${drawResult.fromPrefetchCount} 张")
                if (drawResult.fromCustomDeckCount > 0) add("自建词库 ${drawResult.fromCustomDeckCount} 张")
                if (drawResult.fromBuiltInCount > 0) add("内置精选库 ${drawResult.fromBuiltInCount} 张")
            }
            emitMessage("离线抽取成功：${sourceParts.joinToString(" + ")}")
        }
    }

    fun importCustomOfflineDeckFromUri(contentResolver: ContentResolver, uri: Uri) {
        val existingLearned = _uiState.value.allCards
        viewModelScope.launch {
            val result = runCatching {
                val jsonText = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选词库文件")
                }
                val summary = offlineRepository.importCustomOfflineDeck(jsonText)
                val remaining = offlineRepository.countAvailableCustomDeckCards(existingLearned)
                summary to remaining
            }
            result.onSuccess { (summary, remaining) ->
                _uiState.update {
                    it.copy(
                        totalCustomDeckCount = summary.totalAfterImport,
                        availableCustomDeckCount = remaining,
                    )
                }
                emitMessage(
                    "离线词库导入完成：新增 ${summary.addedCount} 张，跳过重复 ${summary.skippedCount} 张（自建库共 ${summary.totalAfterImport} 张，待学 $remaining 张）",
                )
            }.onFailure { error ->
                emitMessage("离线词库导入失败：${error.message ?: "JSON 格式无效"}")
            }
        }
    }

    fun clearCustomOfflineDeck() {
        viewModelScope.launch {
            offlineRepository.clearCustomOfflineDeck()
            _uiState.update {
                it.copy(
                    totalCustomDeckCount = 0,
                    availableCustomDeckCount = 0,
                )
            }
            emitMessage("已清空自建离线词库")
        }
    }

    fun prefetchOfflineCards(count: Int = 5) {
        val state = _uiState.value
        if (state.isPrefetchingOffline) return

        if (!state.isOnline) {
            emitMessage("当前处于离线状态，请在有网络时预缓存 AI 离线卡片")
            return
        }

        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage("请先填写并保存 Gemini API Key 后再预缓存离线包")
            return
        }

        _uiState.update { it.copy(isPrefetchingOffline = true) }

        viewModelScope.launch {
            val currentQueue = offlineRepository.loadPrefetchQueue()
            val learnedNormalized = state.allCards.map { it.targetTerm.trim().lowercase() }.toSet()
            val avoidTerms = (currentQueue.map { it.targetTerm } + state.allCards.map { it.targetTerm })
                .distinct()
                .take(30)

            val result = geminiApiClient.generateCards(
                apiKey = trimmedKey,
                modelName = state.modelName,
                scenario = state.selectedScenario,
                batchCount = count,
                recentLearnedTerms = avoidTerms,
            )

            result.onSuccess { generated ->
                val updatedQueue = offlineRepository.appendToPrefetchQueue(
                    existingQueue = currentQueue,
                    newCards = generated,
                    learnedTerms = learnedNormalized,
                )
                val added = (updatedQueue.size - currentQueue.size).coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        isPrefetchingOffline = false,
                        prefetchQueueCount = updatedQueue.size,
                    )
                }
                emitMessage("已预缓存 $added 张 AI 离线卡片（缓冲池共 ${updatedQueue.size} 张）")
            }.onFailure { error ->
                _uiState.update { it.copy(isPrefetchingOffline = false) }
                emitMessage("预缓存失败：${error.message ?: "请检查网络或 API Key"}")
            }
        }
    }

    fun clearPrefetchQueue() {
        viewModelScope.launch {
            offlineRepository.clearPrefetchQueue()
            _uiState.update { it.copy(prefetchQueueCount = 0) }
            emitMessage("已清空 AI 通勤缓冲池")
        }
    }

    fun selectQuizOption(cardId: String, optionIndex: Int) {
        val card = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        val isCorrect = optionIndex == card.quiz.correctIndex

        _uiState.update { state ->
            val nextSelections = state.quizSelections + (cardId to optionIndex)
            val nextCards = if (isCorrect && !card.isMastered) {
                state.allCards.map { item ->
                    if (item.id == cardId) item.copy(isMastered = true) else item
                }
            } else {
                state.allCards
            }
            val updatedState = state.copy(
                quizSelections = nextSelections,
                allCards = nextCards,
            )
            if (isCorrect && !card.isMastered) updatedState.withComputedWeeklyStats() else updatedState
        }

        if (isCorrect && !card.isMastered) {
            persistCurrentCards(refreshOfflineCounts = false)
        }
    }

    fun resetQuizSelection(cardId: String) {
        _uiState.update { state ->
            state.copy(quizSelections = state.quizSelections - cardId)
        }
    }

    fun toggleMastered(cardId: String) {
        _uiState.update { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isMastered = !item.isMastered) else item
            }
            state.copy(allCards = nextCards).withComputedWeeklyStats()
        }
        persistCurrentCards(refreshOfflineCounts = false)
    }

    fun setCardMastered(cardId: String, mastered: Boolean) {
        val card = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (card.isMastered != mastered) {
            _uiState.update { state ->
                val nextCards = state.allCards.map { item ->
                    if (item.id == cardId) item.copy(isMastered = mastered) else item
                }
                state.copy(allCards = nextCards).withComputedWeeklyStats()
            }
            persistCurrentCards(refreshOfflineCounts = false)
        }
        emitMessage(
            if (mastered) "「${card.targetTerm}」已标记为已掌握"
            else "「${card.targetTerm}」已标记为待复习",
        )
    }

    fun toggleFavorite(cardId: String, allowUndoSnackbar: Boolean = false) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        val nextFavorite = !target.isFavorite
        _uiState.update { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isFavorite = nextFavorite) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
        if (nextFavorite) {
            emitMessage("已收藏「${target.targetTerm}」")
        } else if (allowUndoSnackbar) {
            _snackbarEvents.tryEmit(
                SnackbarNotification(
                    message = "已取消收藏「${target.targetTerm}」",
                    actionLabel = "撤销",
                    undoUnfavoriteCardId = target.id,
                ),
            )
        } else {
            emitMessage("已取消收藏「${target.targetTerm}」")
        }
    }

    fun restoreFavorite(cardId: String) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (target.isFavorite) return
        _uiState.update { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isFavorite = true) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
    }

    fun updateFavoritesSearchQuery(query: String) {
        _uiState.update { it.copy(favoritesSearchQuery = query) }
    }

    fun selectFavoritesFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(favoritesFilter = filter) }
    }

    fun resetFavoritesFilters() {
        _uiState.update {
            it.copy(
                favoritesSearchQuery = "",
                favoritesFilter = HistoryFilter.ALL,
            )
        }
    }

    fun startFavoritesReview(startCardId: String? = null) {
        val state = _uiState.value
        val deck = state.filteredFavoriteCards.ifEmpty { state.favoriteCards }
        if (deck.isEmpty()) {
            emitMessage("收藏夹中暂无可复习的词条")
            return
        }
        val startIndex = startCardId
            ?.let { id -> deck.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: 0
        _uiState.update {
            it.copy(
                currentTab = AppTab.FAVORITES,
                favoriteReviewCardIds = deck.map { card -> card.id },
                favoriteReviewInitialIndex = startIndex,
            )
        }
    }

    fun exitFavoritesReview() {
        _uiState.update {
            it.copy(
                favoriteReviewCardIds = emptyList(),
                favoriteReviewInitialIndex = 0,
            )
        }
    }

    fun updateHistorySearchQuery(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    /**
     * Opens a history card inside the Today tab's review mode without modifying timestamps
     * or reordering the underlying history list.
     */
    fun openHistoryCardForReview(cardId: String) {
        _uiState.update {
            it.copy(
                reviewingHistoryCardId = cardId,
                currentTab = AppTab.TODAY,
            )
        }
    }

    fun exitHistoryReview() {
        _uiState.update { it.copy(reviewingHistoryCardId = null) }
    }

    fun deleteCard(cardId: String) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        _uiState.update { state ->
            val remaining = state.allCards.filterNot { it.id == cardId }
            val nextReviewId = if (state.reviewingHistoryCardId == cardId) null else state.reviewingHistoryCardId
            val nextFavoriteReviewIds = state.favoriteReviewCardIds.filterNot { it == cardId }
            val hasTodayCards = remaining.any { it.createdDate == state.todayDate }
            state.copy(
                allCards = remaining,
                reviewingHistoryCardId = nextReviewId,
                favoriteReviewCardIds = nextFavoriteReviewIds,
                favoriteReviewInitialIndex = if (nextFavoriteReviewIds.isEmpty()) 0 else {
                    state.favoriteReviewInitialIndex.coerceAtMost(nextFavoriteReviewIds.lastIndex)
                },
                quizSelections = state.quizSelections - cardId,
                isGeneratorExpanded = if (!hasTodayCards) true else state.isGeneratorExpanded,
            ).withComputedWeeklyStats()
        }
        persistCurrentCards(refreshOfflineCounts = true)
        _snackbarEvents.tryEmit(
            SnackbarNotification(
                message = "已删除「${target.targetTerm}」",
                actionLabel = "撤销",
                undoDeletedCard = target,
            ),
        )
    }

    fun restoreDeletedCard(card: StudyCard) {
        _uiState.update { state ->
            if (state.allCards.any { it.id == card.id }) return@update state
            val restored = (state.allCards + card).sortedByDescending { it.createdAtMillis }
            state.copy(allCards = restored).withComputedWeeklyStats()
        }
        persistCurrentCards(refreshOfflineCounts = true)
    }

    fun openDeckBrowser(
        initialSource: DeckSourceFilter = DeckSourceFilter.ALL,
        initialQuery: String = "",
    ) {
        _uiState.update {
            it.copy(
                isDeckBrowserOpen = true,
                isDeckCatalogLoading = it.deckCatalogEntries.isEmpty(),
                deckSourceFilter = initialSource,
                deckStatusFilter = DeckStudyStatusFilter.ALL,
                deckScenarioFilter = StudyScenario.MIXED,
                deckSearchQuery = initialQuery,
                previewingDeckKey = null,
            )
        }
        reloadDeckCatalog()
    }

    fun closeDeckBrowser() {
        _uiState.update {
            it.copy(
                isDeckBrowserOpen = false,
                previewingDeckKey = null,
            )
        }
    }

    fun updateDeckSearchQuery(query: String) {
        _uiState.update { it.copy(deckSearchQuery = query) }
    }

    fun selectDeckSourceFilter(filter: DeckSourceFilter) {
        _uiState.update { it.copy(deckSourceFilter = filter) }
    }

    fun selectDeckStatusFilter(filter: DeckStudyStatusFilter) {
        _uiState.update { it.copy(deckStatusFilter = filter) }
    }

    fun selectDeckScenarioFilter(scenario: StudyScenario) {
        _uiState.update { it.copy(deckScenarioFilter = scenario) }
    }

    fun resetDeckBrowserFilters() {
        _uiState.update {
            it.copy(
                deckSearchQuery = "",
                deckSourceFilter = DeckSourceFilter.ALL,
                deckStatusFilter = DeckStudyStatusFilter.ALL,
                deckScenarioFilter = StudyScenario.MIXED,
            )
        }
    }

    fun openDeckEntryPreview(normalizedKey: String) {
        _uiState.update { it.copy(previewingDeckKey = normalizedKey) }
    }

    fun closeDeckEntryPreview() {
        _uiState.update { it.copy(previewingDeckKey = null) }
    }

    fun addDeckEntryToToday(normalizedKey: String, markFavorite: Boolean = false) {
        val state = _uiState.value
        val entry = state.deckCatalogEntries.firstOrNull { it.normalizedKey == normalizedKey } ?: return
        if (entry.isLearned) {
            if (markFavorite && !entry.isFavorite && entry.learnedCardId != null) {
                toggleFavorite(entry.learnedCardId)
            } else {
                emitMessage("「${entry.card.targetTerm}」已在你的学习库中")
            }
            return
        }

        val today = CardJsonCodec.todayDateString()
        val stamped = entry.card.copy(
            id = UUID.randomUUID().toString(),
            createdDate = today,
            createdAtMillis = System.currentTimeMillis(),
            isMastered = false,
            isFavorite = markFavorite,
        )

        viewModelScope.launch {
            val addedResult = cardPersistMutex.withLock {
                val latest = _uiState.value.allCards
                if (latest.any { normalizeTermKey(it.targetTerm) == normalizedKey }) {
                    null
                } else {
                    val nextList = (listOf(stamped) + latest).sortedByDescending { it.createdAtMillis }
                    cardStorage.saveAllCards(nextList)
                    nextList
                }
            }
            if (addedResult == null) {
                emitMessage("「${entry.card.targetTerm}」已在你的学习库中")
                return@launch
            }

            if (entry.origin == DeckOrigin.PREFETCH) {
                offlineRepository.removeCardFromPrefetchQueue(normalizedKey)
            }

            val queued = offlineRepository.loadPrefetchQueue()
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(addedResult)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(addedResult)
            val catalog = offlineRepository.buildUnifiedCatalog(addedResult)

            _uiState.update {
                it.copy(
                    allCards = addedResult,
                    todayDate = today,
                    prefetchQueueCount = queued.size,
                    availableCustomDeckCount = customRemaining,
                    availableBuiltInCount = builtInRemaining,
                    deckCatalogEntries = catalog,
                ).withComputedWeeklyStats()
            }

            val favSuffix = if (markFavorite) "并加入收藏夹" else ""
            emitMessage("已将「${stamped.targetTerm}」加入今日学习$favSuffix")
        }
    }

    fun removeUnlearnedDeckEntry(normalizedKey: String) {
        val entry = _uiState.value.deckCatalogEntries.firstOrNull { it.normalizedKey == normalizedKey } ?: return
        if (entry.isLearned) return

        viewModelScope.launch {
            val removed = when (entry.origin) {
                DeckOrigin.CUSTOM -> offlineRepository.removeCardFromCustomDeck(normalizedKey)
                DeckOrigin.PREFETCH -> offlineRepository.removeCardFromPrefetchQueue(normalizedKey)
                else -> false
            }
            if (!removed) return@launch

            val snapshot = _uiState.value.allCards
            val queued = offlineRepository.loadPrefetchQueue()
            val customDeck = offlineRepository.loadCustomOfflineDeck()
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(snapshot)
            val catalog = offlineRepository.buildUnifiedCatalog(snapshot)

            _uiState.update {
                it.copy(
                    prefetchQueueCount = queued.size,
                    totalCustomDeckCount = customDeck.size,
                    availableCustomDeckCount = customRemaining,
                    deckCatalogEntries = catalog,
                    previewingDeckKey = if (it.previewingDeckKey == normalizedKey) null else it.previewingDeckKey,
                )
            }
            emitMessage("已从${entry.origin.label}移除「${entry.card.targetTerm}」")
        }
    }

    fun jumpToAiPasteWithTerm(term: String) {
        val cleaned = term.trim()
        _uiState.update {
            it.copy(
                isDeckBrowserOpen = false,
                previewingDeckKey = null,
                currentTab = AppTab.TODAY,
                reviewingHistoryCardId = null,
                isGeneratorExpanded = true,
                pasteSourceText = cleaned,
                pasteModeRequestVersion = it.pasteModeRequestVersion + 1,
            )
        }
    }

    private fun reloadDeckCatalog() {
        val snapshot = _uiState.value.allCards
        viewModelScope.launch {
            val catalog = offlineRepository.buildUnifiedCatalog(snapshot)
            _uiState.update {
                it.copy(
                    isDeckCatalogLoading = false,
                    deckCatalogEntries = catalog,
                )
            }
        }
    }

    fun exportBackupToUri(contentResolver: ContentResolver, uri: Uri) {
        val cardsSnapshot = _uiState.value.allCards
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val json = cardStorage.exportCardsJson(cardsSnapshot)
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IllegalStateException("无法写入目标文件")
                }
            }
            result.onSuccess {
                emitMessage("已导出 ${cardsSnapshot.size} 张卡片至 JSON 文件")
            }.onFailure { error ->
                emitMessage("导出失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun importBackupFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val jsonText = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选文件")
                }
                cardPersistMutex.withLock {
                    val latest = _uiState.value.allCards
                    val (merged, summary) = cardStorage.mergeImportedJson(latest, jsonText)
                    cardStorage.saveAllCards(merged)
                    merged to summary
                }
            }
            result.onSuccess { (merged, summary) ->
                val today = CardJsonCodec.todayDateString()
                val hasTodayCards = merged.any { it.createdDate == today }
                val customRemaining = offlineRepository.countAvailableCustomDeckCards(merged)
                val builtInRemaining = offlineRepository.countAvailableBuiltInCards(merged)
                _uiState.update { state ->
                    state.copy(
                        allCards = merged,
                        todayDate = today,
                        isGeneratorExpanded = if (hasTodayCards) false else state.isGeneratorExpanded,
                        availableCustomDeckCount = customRemaining,
                        availableBuiltInCount = builtInRemaining,
                    ).withComputedWeeklyStats()
                }
                emitMessage(
                    "导入完成：新增 ${summary.addedCount} 张，跳过重复 ${summary.skippedCount} 张（共 ${summary.totalAfterImport} 张）",
                )
            }.onFailure { error ->
                emitMessage("导入失败：${error.message ?: "JSON 格式无效"}")
            }
        }
    }

    fun loadSampleTestData() {
        val today = CardJsonCodec.todayDateString()
        viewModelScope.launch {
            val sampleCards = SampleTestDataProvider.buildSampleCards()
            val (merged, addedCount) = cardPersistMutex.withLock {
                val latest = _uiState.value.allCards
                val (next, added) = mergeCardsWithoutDuplicates(
                    existing = latest,
                    incoming = sampleCards,
                )
                if (added > 0) {
                    cardStorage.saveAllCards(next)
                }
                next to added
            }
            if (addedCount == 0) {
                emitMessage("16 张测试词卡均已在本地列表中，可直接前往「今日卡片」与「历史复习」测试")
                return@launch
            }
            settingsStorage.markDemoDataSeeded()
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(merged)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(merged)
            val todayCount = merged.count { it.createdDate == today }
            _uiState.update { state ->
                state.copy(
                    allCards = merged,
                    todayDate = today,
                    isGeneratorExpanded = if (todayCount > 0) false else state.isGeneratorExpanded,
                    reviewingHistoryCardId = null,
                    pagerJumpVersion = state.pagerJumpVersion + 1,
                    availableCustomDeckCount = customRemaining,
                    availableBuiltInCount = builtInRemaining,
                    dailySummary = null,
                    dailySummaryFingerprint = "",
                ).withComputedWeeklyStats()
            }
            emitMessage("已载入 $addedCount 张 IT 日语测试词卡（今日 $todayCount 张，历史共 ${merged.size} 张）")
        }
    }

    fun clearAllCards() {
        viewModelScope.launch {
            cardPersistMutex.withLock {
                cardStorage.saveAllCards(emptyList())
            }
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(emptyList())
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(emptyList())
            _uiState.update { state ->
                state.copy(
                    allCards = emptyList(),
                    reviewingHistoryCardId = null,
                    favoriteReviewCardIds = emptyList(),
                    favoriteReviewInitialIndex = 0,
                    quizSelections = emptyMap(),
                    isGeneratorExpanded = true,
                    dailySummary = null,
                    dailySummaryError = null,
                    dailySummaryFingerprint = "",
                    availableCustomDeckCount = customRemaining,
                    availableBuiltInCount = builtInRemaining,
                ).withComputedWeeklyStats()
            }
            emitMessage("已清空全部本地卡片")
        }
    }

    private fun mergeCardsWithoutDuplicates(
        existing: List<StudyCard>,
        incoming: List<StudyCard>,
    ): Pair<List<StudyCard>, Int> {
        val existingIds = existing.map { it.id }.toMutableSet()
        val existingTerms = existing.map { normalizeTermKey(it.targetTerm) }.toMutableSet()
        val toAdd = mutableListOf<StudyCard>()
        for (card in incoming) {
            val key = normalizeTermKey(card.targetTerm)
            if (card.id !in existingIds && key !in existingTerms) {
                existingIds.add(card.id)
                existingTerms.add(key)
                toAdd.add(card)
            }
        }
        val merged = (existing + toAdd).sortedByDescending { it.createdAtMillis }
        return merged to toAdd.size
    }

    private fun normalizeTermKey(term: String): String = CardJsonCodec.normalizeTermKey(term)

    fun openDailySummary() {
        val state = _uiState.value
        val todayCards = state.todayCards
        if (todayCards.isEmpty()) {
            emitMessage("今日尚无学习卡片，先生成卡片后再查看小结")
            return
        }

        val currentFingerprint = buildSummaryFingerprint(todayCards)
        val hasFreshCache = state.dailySummary != null && state.dailySummaryFingerprint == currentFingerprint

        _uiState.update {
            it.copy(
                isSummaryDialogVisible = true,
                dailySummaryError = when {
                    hasFreshCache -> null
                    !state.isOnline -> "当前处于离线模式，以下展示今日重点词条清单；联网后可点击「重试生成」获取 AI 点评"
                    else -> it.dailySummaryError
                },
            )
        }

        if (!hasFreshCache && state.isOnline && state.apiKey.isNotBlank() && !state.isGeneratingSummary) {
            fetchDailySummary(todayCards, currentFingerprint)
        }
    }

    fun refreshDailySummary() {
        val state = _uiState.value
        val todayCards = state.todayCards
        if (todayCards.isEmpty() || state.isGeneratingSummary) return
        fetchDailySummary(todayCards, buildSummaryFingerprint(todayCards))
    }

    fun dismissDailySummary() {
        _uiState.update { it.copy(isSummaryDialogVisible = false) }
    }

    private fun fetchDailySummary(todayCards: List<StudyCard>, fingerprint: String) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isGeneratingSummary = true,
                dailySummaryError = null,
            )
        }

        viewModelScope.launch {
            val result = geminiApiClient.generateDailySummary(
                apiKey = state.apiKey,
                modelName = state.modelName,
                todayCards = todayCards,
            )
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummary = summary,
                        dailySummaryError = null,
                        dailySummaryFingerprint = fingerprint,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummaryError = error.message ?: "生成今日小结失败，请重试",
                    )
                }
            }
        }
    }

    private fun buildSummaryFingerprint(todayCards: List<StudyCard>): String =
        todayCards.joinToString("|") { "${it.id}:${it.isMastered}" }

    fun setReminderEnabled(enabled: Boolean) {
        val state = _uiState.value
        settingsStorage.saveReminderEnabled(enabled)
        _uiState.update { it.copy(reminderEnabled = enabled) }

        if (enabled) {
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = state.reminderHour,
                minute = state.reminderMinute,
            )
            val timeText = DailyReminderScheduler.formatTime(state.reminderHour, state.reminderMinute)
            emitMessage("已开启每日 $timeText 学习提醒")
        } else {
            DailyReminderScheduler.cancelDailyReminder(getApplication())
            emitMessage("已关闭每日学习提醒")
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        settingsStorage.saveReminderTime(safeHour, safeMinute)
        _uiState.update {
            it.copy(
                reminderHour = safeHour,
                reminderMinute = safeMinute,
            )
        }

        val timeText = DailyReminderScheduler.formatTime(safeHour, safeMinute)
        if (_uiState.value.reminderEnabled) {
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = safeHour,
                minute = safeMinute,
            )
            emitMessage("每日学习提醒时间已更新为 $timeText")
        } else {
            emitMessage("已设定提醒时间为 $timeText（开启开关后生效）")
        }
    }

    fun sendTestReminderNotification() {
        val sent = ReminderNotificationHelper.showReminderNotification(
            context = getApplication(),
            isTest = true,
        )
        if (sent) {
            emitMessage("已发送一条测试提醒通知，请查看系统通知栏")
        } else {
            emitMessage("未能发送通知，请先授予应用通知权限")
        }
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    /**
     * 当应用从后台切回前台时检查本地日期是否已跨过午夜 00:00，
     * 若日期变化则刷新今日列表、7 日趋势统计并重置过期小结。
     */
    fun refreshTodayDateIfNeeded() {
        val currentDate = CardJsonCodec.todayDateString()
        val state = _uiState.value
        if (state.todayDate == currentDate) return
        val hasTodayCards = state.allCards.any { it.createdDate == currentDate }
        _uiState.update { prev ->
            prev.copy(
                todayDate = currentDate,
                isGeneratorExpanded = if (!hasTodayCards) true else prev.isGeneratorExpanded,
                dailySummary = null,
                dailySummaryError = null,
                dailySummaryFingerprint = "",
            ).withComputedWeeklyStats()
        }
    }

    /**
     * 在互斥锁内串行化持久化当前最新卡片列表，避免并发修改造成旧快照覆写新数据。
     *
     * @param refreshOfflineCounts 仅在发生卡片增删时重新统计离线词库剩余数；状态切换无需重算
     */
    private fun persistCurrentCards(refreshOfflineCounts: Boolean = false) {
        viewModelScope.launch {
            val savedSnapshot = cardPersistMutex.withLock {
                val latest = _uiState.value.allCards
                runCatching { cardStorage.saveAllCards(latest) }
                    .onFailure { emitMessage("本地保存失败：${it.message}") }
                latest
            }
            val customRemaining = if (refreshOfflineCounts) {
                offlineRepository.countAvailableCustomDeckCards(savedSnapshot)
            } else {
                _uiState.value.availableCustomDeckCount
            }
            val builtInRemaining = if (refreshOfflineCounts) {
                offlineRepository.countAvailableBuiltInCards(savedSnapshot)
            } else {
                _uiState.value.availableBuiltInCount
            }
            val updatedCatalog = if (_uiState.value.isDeckBrowserOpen) {
                offlineRepository.buildUnifiedCatalog(savedSnapshot)
            } else {
                _uiState.value.deckCatalogEntries
            }
            _uiState.update {
                it.copy(
                    availableCustomDeckCount = customRemaining,
                    availableBuiltInCount = builtInRemaining,
                    deckCatalogEntries = updatedCatalog,
                )
            }
        }
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(SnackbarNotification(message = message))
    }
}

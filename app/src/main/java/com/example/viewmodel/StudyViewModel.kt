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
import com.example.model.GeminiModelOptions
import com.example.model.HistoryFilter
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SnackbarNotification(
    val message: String,
    val actionLabel: String? = null,
    val undoDeletedCard: StudyCard? = null,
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
    val isTrendExpanded: Boolean = false,
    val isQuickSwipeMarkEnabled: Boolean = true,
    val isOnline: Boolean = true,
    val prefetchQueueCount: Int = 0,
    val availableBuiltInCount: Int = 0,
    val isPrefetchingOffline: Boolean = false,
) {
    val todayCards: List<StudyCard>
        get() = allCards.filter { it.createdDate == todayDate }

    val todayMasteredCount: Int
        get() = todayCards.count { it.isMastered }

    val reviewingHistoryCard: StudyCard?
        get() = reviewingHistoryCardId?.let { id -> allCards.firstOrNull { it.id == id } }

    val totalMasteredCount: Int
        get() = allCards.count { it.isMastered }

    val totalPendingCount: Int
        get() = allCards.count { !it.isMastered }

    val lastSevenDaysStats: List<DailyLearningStat>
        get() {
            val groupedByDate = allCards.groupBy { it.createdDate }
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val shortDateFormat = SimpleDateFormat("MM/dd", Locale.US)
            val baseCalendar = Calendar.getInstance().apply {
                runCatching { dateFormat.parse(todayDate) }.getOrNull()?.let { time = it }
            }
            val weekdayLabels = mapOf(
                Calendar.SUNDAY to "日",
                Calendar.MONDAY to "一",
                Calendar.TUESDAY to "二",
                Calendar.WEDNESDAY to "三",
                Calendar.THURSDAY to "四",
                Calendar.FRIDAY to "五",
                Calendar.SATURDAY to "六",
            )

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
                    weekdayLabel = if (isToday) "今" else weekdayLabels[dayCal.get(Calendar.DAY_OF_WEEK)].orEmpty(),
                    shortDate = shortDateFormat.format(dayCal.time),
                    totalCount = dayCards.size,
                    masteredCount = mastered,
                    isToday = isToday,
                )
            }
        }

    val weeklyMasteredCount: Int
        get() = lastSevenDaysStats.sumOf { it.masteredCount }

    val weeklyStreakDays: Int
        get() {
            val stats = lastSevenDaysStats
            var streak = 0
            // Count consecutive days with at least 1 mastered card ending today (or yesterday if today hasn't started yet)
            val startIndex = if (stats.lastOrNull()?.masteredCount ?: 0 > 0) {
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
            return streak
        }

    val filteredHistoryCards: List<StudyCard>
        get() {
            val query = historySearchQuery.trim().lowercase()
            return allCards.filter { card ->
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
}

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStorage = SettingsStorage(application)
    private val cardStorage = CardStorage(application)
    private val geminiApiClient = GeminiApiClient()
    private val networkMonitor = NetworkMonitor(application)
    private val offlineRepository = OfflineCardRepository(application)

    private val _uiState = MutableStateFlow(StudyUiState())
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
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(loadedCards)
            val hasTodayCards = loadedCards.any { it.createdDate == today }
            _uiState.update {
                it.copy(
                    isLoadingInitial = false,
                    allCards = loadedCards,
                    isGeneratorExpanded = !hasTodayCards,
                    isTrendExpanded = false,
                    prefetchQueueCount = queuedCards.size,
                    availableBuiltInCount = builtInRemaining,
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(currentTab = tab) }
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
                val updatedList = (generatedCards + _uiState.value.allCards)
                    .sortedByDescending { it.createdAtMillis }
                cardStorage.saveAllCards(updatedList)
                val builtInRemaining = offlineRepository.countAvailableBuiltInCards(updatedList)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        allCards = updatedList,
                        todayDate = today,
                        isGeneratorExpanded = false,
                        reviewingHistoryCardId = null,
                        pagerJumpVersion = it.pagerJumpVersion + 1,
                        availableBuiltInCount = builtInRemaining,
                    )
                }
                emitMessage("成功生成 ${generatedCards.size} 张新卡片")
            }.onFailure { error ->
                _uiState.update { it.copy(isGenerating = false) }
                emitMessage(error.message ?: "生成失败，请检查网络或 API Key")
            }
        }
    }

    fun drawOfflineCards() {
        val state = _uiState.value
        if (state.isGenerating) return

        val today = CardJsonCodec.todayDateString()
        viewModelScope.launch {
            val currentQueue = offlineRepository.loadPrefetchQueue()
            val drawResult = offlineRepository.drawOfflineCards(
                scenario = state.selectedScenario,
                batchCount = state.dailyBatchCount,
                existingCards = state.allCards,
                currentQueue = currentQueue,
                todayDate = today,
            )

            if (drawResult.cards.isEmpty()) {
                _uiState.update {
                    it.copy(
                        prefetchQueueCount = drawResult.remainingPrefetchQueue.size,
                        availableBuiltInCount = 0,
                    )
                }
                emitMessage("离线缓冲池与内置精选库已全部学完，联网后可在设置页预缓存新的 AI 离线包")
                return@launch
            }

            val updatedList = (drawResult.cards + _uiState.value.allCards)
                .sortedByDescending { it.createdAtMillis }
            cardStorage.saveAllCards(updatedList)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(updatedList)

            _uiState.update {
                it.copy(
                    allCards = updatedList,
                    todayDate = today,
                    isGeneratorExpanded = false,
                    reviewingHistoryCardId = null,
                    pagerJumpVersion = it.pagerJumpVersion + 1,
                    prefetchQueueCount = drawResult.remainingPrefetchQueue.size,
                    availableBuiltInCount = builtInRemaining,
                )
            }

            val sourceHint = when {
                drawResult.fromPrefetchCount > 0 && drawResult.fromBuiltInCount > 0 ->
                    "缓冲池 ${drawResult.fromPrefetchCount} 张 + 内置精选库 ${drawResult.fromBuiltInCount} 张"
                drawResult.fromPrefetchCount > 0 ->
                    "AI 通勤缓冲池 ${drawResult.fromPrefetchCount} 张"
                else ->
                    "内置 IT 日语精选库 ${drawResult.fromBuiltInCount} 张"
            }
            emitMessage("离线抽取成功：$sourceHint")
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
            state.copy(
                quizSelections = nextSelections,
                allCards = nextCards,
            )
        }

        if (isCorrect && !card.isMastered) {
            persistCurrentCards()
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
            state.copy(allCards = nextCards)
        }
        persistCurrentCards()
    }

    fun setCardMastered(cardId: String, mastered: Boolean) {
        val card = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (card.isMastered != mastered) {
            _uiState.update { state ->
                val nextCards = state.allCards.map { item ->
                    if (item.id == cardId) item.copy(isMastered = mastered) else item
                }
                state.copy(allCards = nextCards)
            }
            persistCurrentCards()
        }
        emitMessage(
            if (mastered) "「${card.targetTerm}」已标记为已掌握"
            else "「${card.targetTerm}」已标记为待复习",
        )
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
            val hasTodayCards = remaining.any { it.createdDate == state.todayDate }
            state.copy(
                allCards = remaining,
                reviewingHistoryCardId = nextReviewId,
                quizSelections = state.quizSelections - cardId,
                isGeneratorExpanded = if (!hasTodayCards) true else state.isGeneratorExpanded,
            )
        }
        persistCurrentCards()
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
            state.copy(allCards = restored)
        }
        persistCurrentCards()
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
        val existingSnapshot = _uiState.value.allCards
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val jsonText = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选文件")
                    val (merged, summary) = cardStorage.mergeImportedJson(existingSnapshot, jsonText)
                    cardStorage.saveAllCards(merged)
                    merged to summary
                }
            }
            result.onSuccess { (merged, summary) ->
                val today = CardJsonCodec.todayDateString()
                val hasTodayCards = merged.any { it.createdDate == today }
                val builtInRemaining = offlineRepository.countAvailableBuiltInCards(merged)
                _uiState.update { state ->
                    state.copy(
                        allCards = merged,
                        todayDate = today,
                        isGeneratorExpanded = if (hasTodayCards) false else state.isGeneratorExpanded,
                        availableBuiltInCount = builtInRemaining,
                    )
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
        val existingSnapshot = _uiState.value.allCards
        val today = CardJsonCodec.todayDateString()
        viewModelScope.launch {
            val sampleCards = SampleTestDataProvider.buildSampleCards()
            val (merged, addedCount) = mergeCardsWithoutDuplicates(
                existing = existingSnapshot,
                incoming = sampleCards,
            )
            if (addedCount == 0) {
                emitMessage("16 张测试词卡均已在本地列表中，可直接前往「今日卡片」与「历史复习」测试")
                return@launch
            }
            cardStorage.saveAllCards(merged)
            settingsStorage.markDemoDataSeeded()
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(merged)
            val todayCount = merged.count { it.createdDate == today }
            _uiState.update { state ->
                state.copy(
                    allCards = merged,
                    todayDate = today,
                    isGeneratorExpanded = if (todayCount > 0) false else state.isGeneratorExpanded,
                    reviewingHistoryCardId = null,
                    pagerJumpVersion = state.pagerJumpVersion + 1,
                    availableBuiltInCount = builtInRemaining,
                    dailySummary = null,
                    dailySummaryFingerprint = "",
                )
            }
            emitMessage("已载入 $addedCount 张 IT 日语测试词卡（今日 $todayCount 张，历史共 ${merged.size} 张）")
        }
    }

    fun clearAllCards() {
        viewModelScope.launch {
            cardStorage.saveAllCards(emptyList())
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(emptyList())
            _uiState.update { state ->
                state.copy(
                    allCards = emptyList(),
                    reviewingHistoryCardId = null,
                    quizSelections = emptyMap(),
                    isGeneratorExpanded = true,
                    dailySummary = null,
                    dailySummaryError = null,
                    dailySummaryFingerprint = "",
                    availableBuiltInCount = builtInRemaining,
                )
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

    private fun normalizeTermKey(term: String): String =
        term.trim().replace(Regex("\\s+"), " ").lowercase()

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

    private fun persistCurrentCards() {
        val snapshot = _uiState.value.allCards
        viewModelScope.launch {
            runCatching { cardStorage.saveAllCards(snapshot) }
                .onFailure { emitMessage("本地保存失败：${it.message}") }
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(snapshot)
            _uiState.update { it.copy(availableBuiltInCount = builtInRemaining) }
        }
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(SnackbarNotification(message = message))
    }
}

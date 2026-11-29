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
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.HistoryFilter
import com.example.model.ImportSummary
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import com.example.widget.DailyStudyWidgetProvider
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStorage = SettingsStorage(application)
    private val cardStorage = CardStorage(application)
    private val geminiApiClient = GeminiApiClient()
    private val networkMonitor = NetworkMonitor(application)
    private val offlineRepository = OfflineCardRepository(application)

    /** 串行化主卡片库的原子合并与落盘，确保异步写入期间用户的并发点赞/掌握操作绝不被旧快照覆盖。 */
    private val cardPersistMutex = Mutex()

    private val _uiState = MutableStateFlow(StudyUiState().withComputedWeeklyStats().withRefreshedMemo())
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

    private inline fun updateState(crossinline transform: (StudyUiState) -> StudyUiState) {
        _uiState.update { transform(it).withRefreshedMemo() }
    }

    private inline fun updateStateAndGet(crossinline transform: (StudyUiState) -> StudyUiState): StudyUiState {
        return _uiState.updateAndGet { transform(it).withRefreshedMemo() }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                updateState { it.copy(isOnline = online) }
            }
        }
    }

    private fun loadInitialData() {
        val settings = settingsStorage.load()
        val today = CardJsonCodec.todayDateString()
        updateState {
            it.copy(
                todayDate = today,
                showKana = settings.showKana,
                isRecallMaskEnabled = settings.isRecallMaskEnabled,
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
            val committedCards = cardPersistMutex.withLock {
                var loadedCards = cardStorage.loadAllCards()
                if (!settings.demoDataSeeded) {
                    val (merged, addedCount) = StudyCardOperations.mergeCardsWithoutDuplicates(
                        existing = loadedCards,
                        incoming = SampleTestDataProvider.buildSampleCards(),
                    )
                    if (addedCount > 0) {
                        cardStorage.saveAllCards(merged)
                        loadedCards = merged
                    }
                    settingsStorage.markDemoDataSeeded()
                }
                val hasTodayCards = loadedCards.any { it.createdDate == today }
                val updated = updateStateAndGet { state ->
                    val mergedWithLive = if (state.allCards.isEmpty()) {
                        loadedCards
                    } else {
                        StudyCardOperations.mergeCardsWithoutDuplicates(
                            existing = state.allCards,
                            incoming = loadedCards,
                        ).first
                    }
                    state.copy(
                        isLoadingInitial = false,
                        allCards = mergedWithLive,
                        isGeneratorExpanded = false,
                        isTrendExpanded = false,
                    ).withComputedWeeklyStats()
                }
                if (updated.allCards !== loadedCards) {
                    cardStorage.saveAllCards(updated.allCards)
                }
                updated.allCards
            }

            val queuedCards = offlineRepository.loadPrefetchQueue()
            val customDeck = offlineRepository.loadCustomOfflineDeck()
            val builtInDeck = offlineRepository.loadBuiltInDeck()
            val customRemaining = offlineRepository.countAvailableCustomDeckCards(committedCards)
            val builtInRemaining = offlineRepository.countAvailableBuiltInCards(committedCards)
            updateState {
                it.copy(
                    prefetchQueueCount = queuedCards.size,
                    availableCustomDeckCount = customRemaining,
                    totalCustomDeckCount = customDeck.size,
                    availableBuiltInCount = builtInRemaining,
                    totalBuiltInDeckCount = builtInDeck.size,
                )
            }
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
        }
    }

    fun selectTab(tab: AppTab) {
        updateState { state ->
            when {
                tab == AppTab.FAVORITES && state.currentTab == AppTab.FAVORITES && state.isReviewingFavorites -> {
                    state.copy(
                        favoriteReviewCardIds = emptyList(),
                        favoriteReviewInitialIndex = 0,
                    )
                }
                tab == AppTab.HISTORY && state.currentTab == AppTab.HISTORY && state.isReviewingHistoryDue -> {
                    state.copy(
                        historyDueReviewCardIds = emptyList(),
                        historyDueReviewInitialIndex = 0,
                    )
                }
                else -> state.copy(currentTab = tab)
            }
        }
    }

    fun toggleGlobalKana() {
        val next = !_uiState.value.showKana
        settingsStorage.saveShowKana(next)
        updateState { it.copy(showKana = next) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun toggleRecallMask() {
        val next = !_uiState.value.isRecallMaskEnabled
        settingsStorage.saveRecallMaskEnabled(next)
        updateState { it.copy(isRecallMaskEnabled = next) }
        emitMessage(if (next) "已开启主动回忆遮罩：先想意思再点击揭晓" else "已关闭主动回忆遮罩")
    }

    fun toggleGeneratorExpanded() {
        updateState { it.copy(isGeneratorExpanded = !it.isGeneratorExpanded) }
    }

    fun toggleTrendExpanded() {
        updateState { it.copy(isTrendExpanded = !it.isTrendExpanded) }
    }

    fun toggleQuickSwipeMark() {
        val next = !_uiState.value.isQuickSwipeMarkEnabled
        updateState { it.copy(isQuickSwipeMarkEnabled = next) }
        emitMessage(if (next) "已开启左右滑动快速标记" else "已切换为自由滑动切卡")
    }

    fun selectThemeMode(mode: AppThemeMode) {
        settingsStorage.saveThemeMode(mode)
        updateState { it.copy(themeMode = mode) }
    }

    fun selectFontScale(scale: ReadingFontScale) {
        settingsStorage.saveFontScale(scale)
        updateState { it.copy(fontScale = scale) }
    }

    fun selectTtsSpeechSpeed(speed: TtsSpeechSpeed) {
        settingsStorage.saveTtsSpeechSpeed(speed)
        updateState { it.copy(ttsSpeechSpeed = speed) }
    }

    fun selectTtsPreferredVoice(voiceId: String) {
        val cleaned = voiceId.trim()
        settingsStorage.saveTtsPreferredVoiceId(cleaned)
        updateState { it.copy(ttsPreferredVoiceId = cleaned) }
    }

    fun selectTtsPlaybackMode(mode: TtsPlaybackMode) {
        settingsStorage.saveTtsPlaybackMode(mode)
        updateState { it.copy(ttsPlaybackMode = mode) }
    }

    fun selectGeminiTtsVoice(voice: GeminiTtsVoice) {
        settingsStorage.saveGeminiTtsVoice(voice)
        updateState { it.copy(geminiTtsVoice = voice) }
    }

    fun selectScenario(scenario: StudyScenario) {
        settingsStorage.saveSelectedScenario(scenario)
        updateState { it.copy(selectedScenario = scenario) }
    }

    fun selectBatchCount(count: Int) {
        settingsStorage.saveBatchCount(count)
        updateState { it.copy(dailyBatchCount = count) }
    }

    fun saveApiSettings(apiKey: String, modelName: String) {
        val trimmedKey = apiKey.trim()
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelName)
        settingsStorage.saveApiConfig(trimmedKey, normalizedModel)
        updateState {
            it.copy(
                apiKey = trimmedKey,
                modelName = normalizedModel,
            )
        }
        emitMessage("已保存 API 与模型配置（$normalizedModel）")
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

        updateState { it.copy(isGenerating = true, todayDate = today) }

        viewModelScope.launch {
            val result = geminiApiClient.generateCards(
                apiKey = trimmedKey,
                modelName = state.modelName,
                scenario = state.selectedScenario,
                batchCount = state.dailyBatchCount,
                recentLearnedTerms = recentTerms,
            )

            result.onSuccess { generatedCards ->
                cardPersistMutex.withLock {
                    val committed = updateStateAndGet { prev ->
                        val nextList = (generatedCards + prev.allCards).sortedByDescending { it.createdAtMillis }
                        prev.copy(
                            isGenerating = false,
                            allCards = nextList,
                            todayDate = today,
                            isGeneratorExpanded = false,
                            reviewingHistoryCardId = null,
                            pagerTargetCardId = null,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                        ).withComputedWeeklyStats()
                    }
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage("本地保存失败：${it.message}") }
                }
                DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
                emitMessage("成功生成 ${generatedCards.size} 张新卡片")
            }.onFailure { error ->
                updateState { it.copy(isGenerating = false) }
                emitMessage(error.message ?: "生成失败，请检查网络或 API Key")
            }
        }
    }

    fun updatePasteSourceText(text: String) {
        updateState { it.copy(pasteSourceText = text) }
    }

    fun setAutoFavoritePastedCards(enabled: Boolean) {
        updateState { it.copy(autoFavoritePastedCards = enabled) }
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

        updateState { it.copy(isGenerating = true, todayDate = today) }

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
                var addedCount = 0
                cardPersistMutex.withLock {
                    val committed = updateStateAndGet { prev ->
                        val (merged, added) = StudyCardOperations.mergeCardsWithoutDuplicates(
                            existing = prev.allCards,
                            incoming = stamped,
                        )
                        addedCount = added
                        val resolved = if (added > 0) {
                            merged
                        } else {
                            // 若用户粘贴已学过的词条，仍允许额外入库本次语境定制卡片
                            (stamped + prev.allCards).sortedByDescending { it.createdAtMillis }
                        }
                        prev.copy(
                            isGenerating = false,
                            allCards = resolved,
                            todayDate = today,
                            isGeneratorExpanded = false,
                            pasteSourceText = "",
                            reviewingHistoryCardId = null,
                            pagerTargetCardId = null,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                        ).withComputedWeeklyStats()
                    }
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage("本地保存失败：${it.message}") }
                }
                DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
                val effectiveCount = if (addedCount > 0) addedCount else stamped.size
                val favHint = if (autoStar) "并已自动加入收藏夹" else ""
                emitMessage("已从原文精准解析并入库 $effectiveCount 张新词卡$favHint")
            }.onFailure { error ->
                updateState { it.copy(isGenerating = false) }
                emitMessage(error.message ?: "原文解析失败，请检查网络或 API Key")
            }
        }
    }

    fun drawOfflineCards() {
        val state = _uiState.value
        if (state.isGenerating) return

        val today = CardJsonCodec.todayDateString()
        viewModelScope.launch {
            val drawResult = cardPersistMutex.withLock {
                val currentQueue = offlineRepository.loadPrefetchQueue()
                val drawn = offlineRepository.drawOfflineCards(
                    scenario = state.selectedScenario,
                    batchCount = state.dailyBatchCount,
                    existingCards = _uiState.value.allCards,
                    currentQueue = currentQueue,
                    todayDate = today,
                )
                if (drawn.cards.isNotEmpty()) {
                    val committed = updateStateAndGet { prev ->
                        val nextList = (drawn.cards + prev.allCards).sortedByDescending { it.createdAtMillis }
                        prev.copy(
                            allCards = nextList,
                            todayDate = today,
                            isGeneratorExpanded = false,
                            reviewingHistoryCardId = null,
                            pagerTargetCardId = null,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                            prefetchQueueCount = drawn.remainingPrefetchQueue.size,
                        ).withComputedWeeklyStats()
                    }
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage("本地保存失败：${it.message}") }
                }
                drawn
            }

            if (drawResult.cards.isEmpty()) {
                updateState {
                    it.copy(
                        prefetchQueueCount = drawResult.remainingPrefetchQueue.size,
                        availableCustomDeckCount = 0,
                        availableBuiltInCount = 0,
                    )
                }
                emitMessage("当前离线词库已全部学完，可在设置页导入 500+ 离线词库包或预缓存新卡片")
                return@launch
            }

            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)

            val sourceParts = buildList {
                if (drawResult.fromPrefetchCount > 0) add("缓冲池 ${drawResult.fromPrefetchCount} 张")
                if (drawResult.fromCustomDeckCount > 0) add("自建词库 ${drawResult.fromCustomDeckCount} 张")
                if (drawResult.fromBuiltInCount > 0) add("内置精选库 ${drawResult.fromBuiltInCount} 张")
            }
            emitMessage("离线抽取成功：${sourceParts.joinToString(" + ")}")
        }
    }

    fun importCustomOfflineDeckFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val jsonText = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选词库文件")
                }
                val summary = offlineRepository.importCustomOfflineDeck(jsonText)
                val remaining = offlineRepository.countAvailableCustomDeckCards(_uiState.value.allCards)
                summary to remaining
            }
            result.onSuccess { (summary, remaining) ->
                updateState {
                    it.copy(
                        totalCustomDeckCount = summary.totalAfterImport,
                        availableCustomDeckCount = remaining,
                    )
                }
                if (_uiState.value.isDeckBrowserOpen) {
                    reloadDeckCatalog()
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
            updateState {
                it.copy(
                    totalCustomDeckCount = 0,
                    availableCustomDeckCount = 0,
                )
            }
            if (_uiState.value.isDeckBrowserOpen) {
                reloadDeckCatalog()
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

        updateState { it.copy(isPrefetchingOffline = true) }

        viewModelScope.launch {
            val currentQueue = offlineRepository.loadPrefetchQueue()
            val learnedNormalized = _uiState.value.allCards.map { it.targetTerm.trim().lowercase() }.toSet()
            val avoidTerms = (currentQueue.map { it.targetTerm } + _uiState.value.allCards.map { it.targetTerm })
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
                updateState {
                    it.copy(
                        isPrefetchingOffline = false,
                        prefetchQueueCount = updatedQueue.size,
                    )
                }
                emitMessage("已预缓存 $added 张 AI 离线卡片（缓冲池共 ${updatedQueue.size} 张）")
            }.onFailure { error ->
                updateState { it.copy(isPrefetchingOffline = false) }
                emitMessage("预缓存失败：${error.message ?: "请检查网络或 API Key"}")
            }
        }
    }

    fun clearPrefetchQueue() {
        viewModelScope.launch {
            offlineRepository.clearPrefetchQueue()
            updateState { it.copy(prefetchQueueCount = 0) }
            if (_uiState.value.isDeckBrowserOpen) {
                reloadDeckCatalog()
            }
            emitMessage("已清空 AI 通勤缓冲池")
        }
    }

    fun selectQuizOption(cardId: String, optionIndex: Int) {
        val card = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        val isCorrect = optionIndex == card.quiz.correctIndex
        val alreadyAnswered = _uiState.value.quizSelections.containsKey(cardId)

        updateState { state ->
            val nextSelections = state.quizSelections + (cardId to optionIndex)
            val nextCards = state.allCards.map { item ->
                if (item.id != cardId) {
                    item
                } else if (isCorrect) {
                    StudyCardOperations.scheduleOnMastered(item, state.todayDate)
                } else {
                    StudyCardOperations.scheduleOnPendingOrWrong(
                        card = item,
                        todayDate = state.todayDate,
                        incrementWrong = !alreadyAnswered,
                    )
                }
            }
            state.copy(
                quizSelections = nextSelections,
                allCards = nextCards,
            ).withComputedWeeklyStats()
        }

        persistCurrentCards(refreshOfflineCounts = false)
    }

    fun resetQuizSelection(cardId: String) {
        updateState { state ->
            state.copy(quizSelections = state.quizSelections - cardId)
        }
    }

    fun toggleMastered(cardId: String) {
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id != cardId) {
                    item
                } else if (!item.isMastered) {
                    StudyCardOperations.scheduleOnMastered(item, state.todayDate)
                } else {
                    StudyCardOperations.scheduleOnPendingOrWrong(
                        card = item,
                        todayDate = state.todayDate,
                        incrementWrong = false,
                    )
                }
            }
            state.copy(allCards = nextCards).withComputedWeeklyStats()
        }
        persistCurrentCards(refreshOfflineCounts = false)
    }

    fun setCardMastered(cardId: String, mastered: Boolean) {
        val stateBefore = _uiState.value
        val card = stateBefore.allCards.firstOrNull { it.id == cardId } ?: return
        val shouldScheduleDueAgain = mastered && StudyCardOperations.isDueForReview(card, stateBefore.todayDate)
        if (card.isMastered != mastered || shouldScheduleDueAgain) {
            updateState { state ->
                val nextCards = state.allCards.map { item ->
                    if (item.id != cardId) {
                        item
                    } else if (mastered) {
                        StudyCardOperations.scheduleOnMastered(item, state.todayDate)
                    } else {
                        StudyCardOperations.scheduleOnPendingOrWrong(
                            card = item,
                            todayDate = state.todayDate,
                            incrementWrong = false,
                        )
                    }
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

    fun updateCardPersonalNote(cardId: String, rawNote: String) {
        val cleaned = rawNote.trim()
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (target.personalNote == cleaned) return
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(personalNote = cleaned) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
        emitMessage(if (cleaned.isNotEmpty()) "已保存项目备注" else "已清空项目备注")
    }

    fun toggleFavorite(cardId: String, allowUndoSnackbar: Boolean = false) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        val nextFavorite = !target.isFavorite
        updateState { state ->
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
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isFavorite = true) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
    }

    fun updateFavoritesSearchQuery(query: String) {
        updateState { it.copy(favoritesSearchQuery = query) }
    }

    fun selectFavoritesFilter(filter: HistoryFilter) {
        updateState { it.copy(favoritesFilter = filter) }
    }

    fun resetFavoritesFilters() {
        updateState {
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
        updateState {
            it.copy(
                currentTab = AppTab.FAVORITES,
                favoriteReviewCardIds = deck.map { card -> card.id },
                favoriteReviewInitialIndex = startIndex,
            )
        }
    }

    fun exitFavoritesReview() {
        updateState {
            it.copy(
                favoriteReviewCardIds = emptyList(),
                favoriteReviewInitialIndex = 0,
            )
        }
    }

    fun updateHistorySearchQuery(query: String) {
        updateState { it.copy(historySearchQuery = query) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        updateState { it.copy(historyFilter = filter) }
    }

    fun selectHistoryScenarioFilter(scenario: StudyScenario) {
        updateState { it.copy(historyScenarioFilter = scenario) }
    }

    fun resetHistoryFilters() {
        updateState {
            it.copy(
                historySearchQuery = "",
                historyFilter = HistoryFilter.ALL,
                historyScenarioFilter = StudyScenario.MIXED,
            )
        }
    }

    fun startHistoryDueReview(startCardId: String? = null) {
        val state = _uiState.value
        val deck = state.dueReviewCards
        if (deck.isEmpty()) {
            emitMessage("今日暂无到期复习词条，继续保持节奏")
            return
        }
        val startIndex = startCardId
            ?.let { id -> deck.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: 0
        updateState {
            it.copy(
                currentTab = AppTab.HISTORY,
                isDeckBrowserOpen = false,
                historyDueReviewCardIds = deck.map { card -> card.id },
                historyDueReviewInitialIndex = startIndex,
            )
        }
    }

    fun exitHistoryDueReview() {
        updateState {
            it.copy(
                historyDueReviewCardIds = emptyList(),
                historyDueReviewInitialIndex = 0,
            )
        }
    }

    /**
     * 响应桌面小组件点击事件，直达目标词卡。
     */
    fun openCardFromWidget(cardId: String) {
        val trimmed = cardId.trim()
        if (trimmed.isEmpty()) {
            updateState {
                it.copy(
                    currentTab = AppTab.TODAY,
                    isDeckBrowserOpen = false,
                )
            }
            return
        }
        val state = _uiState.value
        val target = state.allCards.firstOrNull { it.id == trimmed }
        if (target == null) {
            updateState {
                it.copy(
                    currentTab = AppTab.TODAY,
                    isDeckBrowserOpen = false,
                )
            }
            return
        }
        val isTodayCard = target.createdDate == state.todayDate
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.TODAY,
                isDeckBrowserOpen = false,
                isGeneratorExpanded = false,
                reviewingHistoryCardId = if (isTodayCard) null else target.id,
                pagerTargetCardId = if (isTodayCard) target.id else null,
                pagerJumpVersion = if (isTodayCard) prev.pagerJumpVersion + 1 else prev.pagerJumpVersion,
            )
        }
    }

    /**
     * Opens a history card inside the Today tab's review mode without modifying timestamps
     * or reordering the underlying history list.
     */
    fun openHistoryCardForReview(cardId: String) {
        updateState {
            it.copy(
                reviewingHistoryCardId = cardId,
                currentTab = AppTab.TODAY,
            )
        }
    }

    fun exitHistoryReview() {
        updateState { it.copy(reviewingHistoryCardId = null) }
    }

    fun deleteCard(cardId: String) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        updateState { state ->
            val remaining = state.allCards.filterNot { it.id == cardId }
            val nextReviewId = if (state.reviewingHistoryCardId == cardId) null else state.reviewingHistoryCardId
            val nextFavoriteReviewIds = state.favoriteReviewCardIds.filterNot { it == cardId }
            val nextHistoryDueIds = state.historyDueReviewCardIds.filterNot { it == cardId }
            val hasTodayCards = remaining.any { it.createdDate == state.todayDate }
            state.copy(
                allCards = remaining,
                reviewingHistoryCardId = nextReviewId,
                favoriteReviewCardIds = nextFavoriteReviewIds,
                favoriteReviewInitialIndex = if (nextFavoriteReviewIds.isEmpty()) 0 else {
                    state.favoriteReviewInitialIndex.coerceAtMost(nextFavoriteReviewIds.lastIndex)
                },
                historyDueReviewCardIds = nextHistoryDueIds,
                historyDueReviewInitialIndex = if (nextHistoryDueIds.isEmpty()) 0 else {
                    state.historyDueReviewInitialIndex.coerceAtMost(nextHistoryDueIds.lastIndex)
                },
                quizSelections = state.quizSelections - cardId,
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
        updateState { state ->
            if (state.allCards.any { it.id == card.id }) return@updateState state
            val restored = (state.allCards + card).sortedByDescending { it.createdAtMillis }
            state.copy(allCards = restored).withComputedWeeklyStats()
        }
        persistCurrentCards(refreshOfflineCounts = true)
    }

    fun openDeckBrowser(
        initialSource: DeckSourceFilter = DeckSourceFilter.ALL,
        initialQuery: String = "",
    ) {
        updateState {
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
        updateState {
            it.copy(
                isDeckBrowserOpen = false,
                previewingDeckKey = null,
            )
        }
    }

    fun updateDeckSearchQuery(query: String) {
        updateState { it.copy(deckSearchQuery = query) }
    }

    fun selectDeckSourceFilter(filter: DeckSourceFilter) {
        updateState { it.copy(deckSourceFilter = filter) }
    }

    fun selectDeckStatusFilter(filter: DeckStudyStatusFilter) {
        updateState { it.copy(deckStatusFilter = filter) }
    }

    fun selectDeckScenarioFilter(scenario: StudyScenario) {
        updateState { it.copy(deckScenarioFilter = scenario) }
    }

    fun resetDeckBrowserFilters() {
        updateState {
            it.copy(
                deckSearchQuery = "",
                deckSourceFilter = DeckSourceFilter.ALL,
                deckStatusFilter = DeckStudyStatusFilter.ALL,
                deckScenarioFilter = StudyScenario.MIXED,
            )
        }
    }

    fun openDeckEntryPreview(normalizedKey: String) {
        updateState { it.copy(previewingDeckKey = normalizedKey) }
    }

    fun closeDeckEntryPreview() {
        updateState { it.copy(previewingDeckKey = null) }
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
            var didInsert = false
            cardPersistMutex.withLock {
                val committed = updateStateAndGet { prev ->
                    if (prev.allCards.any { StudyCardOperations.normalizeTermKey(it.targetTerm) == normalizedKey }) {
                        didInsert = false
                        prev
                    } else {
                        didInsert = true
                        val nextList = (listOf(stamped) + prev.allCards).sortedByDescending { it.createdAtMillis }
                        prev.copy(
                            allCards = nextList,
                            todayDate = today,
                        ).withComputedWeeklyStats()
                    }
                }
                if (didInsert) {
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage("本地保存失败：${it.message}") }
                }
            }
            if (!didInsert) {
                emitMessage("「${entry.card.targetTerm}」已在你的学习库中")
                return@launch
            }

            if (entry.origin == DeckOrigin.PREFETCH) {
                offlineRepository.removeCardFromPrefetchQueue(normalizedKey)
            }

            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(
                refreshOfflineCounts = true,
                refreshQueueCount = true,
                refreshDeckCatalog = true,
            )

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

            updateState {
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
        updateState {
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
        viewModelScope.launch {
            val catalog = offlineRepository.buildUnifiedCatalog(_uiState.value.allCards)
            updateState {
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
                val incoming = withContext(Dispatchers.IO) {
                    val jsonText = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选文件")
                    val decoded = CardJsonCodec.decodeStoredCards(jsonText)
                    if (decoded.isEmpty()) {
                        throw IllegalArgumentException("导入文件中未找到有效的卡片数据")
                    }
                    decoded
                }
                val today = CardJsonCodec.todayDateString()
                var summary = ImportSummary(0, 0, 0)
                cardPersistMutex.withLock {
                    val committed = updateStateAndGet { prev ->
                        val (merged, importSummary) = StudyCardOperations.mergeCardsWithSummary(
                            existing = prev.allCards,
                            incoming = incoming,
                        )
                        summary = importSummary
                        val hasTodayCards = merged.any { it.createdDate == today }
                        prev.copy(
                            allCards = merged,
                            todayDate = today,
                            isGeneratorExpanded = if (hasTodayCards) false else prev.isGeneratorExpanded,
                        ).withComputedWeeklyStats()
                    }
                    cardStorage.saveAllCards(committed.allCards)
                }
                summary
            }
            result.onSuccess { summary ->
                DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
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
            var addedCount = 0
            var totalAfter = 0
            var todayCount = 0
            cardPersistMutex.withLock {
                val committed = updateStateAndGet { prev ->
                    val (merged, added) = StudyCardOperations.mergeCardsWithoutDuplicates(
                        existing = prev.allCards,
                        incoming = sampleCards,
                    )
                    addedCount = added
                    totalAfter = merged.size
                    todayCount = merged.count { it.createdDate == today }
                    if (added == 0) {
                        prev
                    } else {
                        prev.copy(
                            allCards = merged,
                            todayDate = today,
                            isGeneratorExpanded = if (todayCount > 0) false else prev.isGeneratorExpanded,
                            reviewingHistoryCardId = null,
                            pagerTargetCardId = null,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                            dailySummary = null,
                            dailySummaryFingerprint = "",
                        ).withComputedWeeklyStats()
                    }
                }
                if (addedCount > 0) {
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage("本地保存失败：${it.message}") }
                }
            }
            if (addedCount == 0) {
                emitMessage("16 张测试词卡均已在本地列表中，可直接前往「今日卡片」与「历史复习」测试")
                return@launch
            }
            settingsStorage.markDemoDataSeeded()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
            emitMessage("已载入 $addedCount 张 IT 日语测试词卡（今日 $todayCount 张，历史共 $totalAfter 张）")
        }
    }

    fun clearAllCards() {
        viewModelScope.launch {
            cardPersistMutex.withLock {
                updateStateAndGet { state ->
                    state.copy(
                        allCards = emptyList(),
                        reviewingHistoryCardId = null,
                        favoriteReviewCardIds = emptyList(),
                        favoriteReviewInitialIndex = 0,
                        historyDueReviewCardIds = emptyList(),
                        historyDueReviewInitialIndex = 0,
                        quizSelections = emptyMap(),
                        isGeneratorExpanded = false,
                        dailySummary = null,
                        dailySummaryError = null,
                        dailySummaryFingerprint = "",
                    ).withComputedWeeklyStats()
                }
                runCatching { cardStorage.saveAllCards(emptyList()) }
                    .onFailure { emitMessage("本地清空失败：${it.message}") }
            }
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
            emitMessage("已清空全部本地卡片")
        }
    }

    fun openDailySummary() {
        val state = _uiState.value
        val todayCards = state.todayCards
        if (todayCards.isEmpty()) {
            emitMessage("今日尚无学习卡片，先生成卡片后再查看小结")
            return
        }

        val currentFingerprint = StudyCardOperations.buildSummaryFingerprint(todayCards)
        val hasFreshCache = state.dailySummary != null && state.dailySummaryFingerprint == currentFingerprint

        updateState {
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
        fetchDailySummary(todayCards, StudyCardOperations.buildSummaryFingerprint(todayCards))
    }

    fun dismissDailySummary() {
        updateState { it.copy(isSummaryDialogVisible = false) }
    }

    private fun fetchDailySummary(todayCards: List<StudyCard>, fingerprint: String) {
        val state = _uiState.value
        updateState {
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
                updateState {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummary = summary,
                        dailySummaryError = null,
                        dailySummaryFingerprint = fingerprint,
                    )
                }
            }.onFailure { error ->
                updateState {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummaryError = error.message ?: "生成今日小结失败，请重试",
                    )
                }
            }
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        val state = _uiState.value
        settingsStorage.saveReminderEnabled(enabled)
        updateState { it.copy(reminderEnabled = enabled) }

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
        updateState {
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
    fun refreshTodayDateIfNeeded(currentDateOverride: String? = null) {
        val currentDate = currentDateOverride ?: CardJsonCodec.todayDateString()
        val state = _uiState.value
        if (state.todayDate == currentDate) return
        val hasTodayCards = state.allCards.any { it.createdDate == currentDate }
        updateState { prev ->
            prev.copy(
                todayDate = currentDate,
                isGeneratorExpanded = false,
                dailySummary = null,
                dailySummaryError = null,
                dailySummaryFingerprint = "",
            ).withComputedWeeklyStats()
        }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    /**
     * 在互斥锁内串行化持久化当前最新卡片列表，避免并发修改造成旧快照覆写新数据。
     *
     * @param refreshOfflineCounts 仅在发生卡片增删时重新统计离线词库剩余数；状态切换无需重算
     */
    private fun persistCurrentCards(refreshOfflineCounts: Boolean = false) {
        viewModelScope.launch {
            cardPersistMutex.withLock {
                val latest = _uiState.value.allCards
                runCatching { cardStorage.saveAllCards(latest) }
                    .onFailure { emitMessage("本地保存失败：${it.message}") }
            }
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = refreshOfflineCounts)
        }
    }

    /**
     * 基于最新的 `_uiState.value.allCards` 刷新离线词库待学计数与词库大盘索引，
     * 绝不回写 `allCards`，从而彻底避免覆盖并发状态更新。
     */
    private suspend fun refreshOfflineMetricsAndCatalog(
        refreshOfflineCounts: Boolean,
        refreshQueueCount: Boolean = false,
        refreshDeckCatalog: Boolean = _uiState.value.isDeckBrowserOpen,
    ) {
        if (!refreshOfflineCounts && !refreshQueueCount && !refreshDeckCatalog) return
        val latestCards = _uiState.value.allCards
        val queueSize = if (refreshQueueCount) offlineRepository.loadPrefetchQueue().size else null
        val customRemaining = if (refreshOfflineCounts) {
            offlineRepository.countAvailableCustomDeckCards(latestCards)
        } else {
            null
        }
        val builtInRemaining = if (refreshOfflineCounts) {
            offlineRepository.countAvailableBuiltInCards(latestCards)
        } else {
            null
        }
        val updatedCatalog = if (refreshDeckCatalog) {
            offlineRepository.buildUnifiedCatalog(latestCards)
        } else {
            null
        }
        updateState { prev ->
            prev.copy(
                prefetchQueueCount = queueSize ?: prev.prefetchQueueCount,
                availableCustomDeckCount = customRemaining ?: prev.availableCustomDeckCount,
                availableBuiltInCount = builtInRemaining ?: prev.availableBuiltInCount,
                deckCatalogEntries = updatedCatalog ?: prev.deckCatalogEntries,
            )
        }
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(SnackbarNotification(message = message))
    }
}

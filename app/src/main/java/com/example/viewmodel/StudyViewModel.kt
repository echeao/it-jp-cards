package com.example.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AiQuotaTracker
import com.example.data.AppLocaleManager
import com.example.data.AppThemeManager
import com.example.data.CardJsonCodec
import com.example.data.CardStorage
import com.example.data.FolderReadResult
import com.example.data.FolderSyncSnapshot
import com.example.data.GeminiApiClient
import com.example.data.GeminiRateLimitException
import com.example.data.ImagePayloadEncoder
import com.example.data.LocalFolderSyncCodec
import com.example.data.LocalFolderSyncStorage
import com.example.data.NetworkMonitor
import com.example.data.OfflineCardRepository
import com.example.data.SampleTestDataProvider
import com.example.data.SettingsStorage
import com.example.data.displayNameRes
import com.example.data.labelRes
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AiQuotaStatusLevel
import com.example.model.AppLanguage
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.AudioPackPrecacheProgress
import com.example.model.CardQuiz
import com.example.model.CommuteAutoPlayConfig
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.FolderSyncStatus
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.HistoryFilter
import com.example.model.ImportSummary
import com.example.model.ReadingFontScale
import com.example.model.RegeneratedCardContent
import com.example.model.ResolvedAppLanguage
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.model.SyncableSettings
import com.example.model.TopicAudioPackSummary
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import com.example.tts.JapaneseTtsManager
import com.example.widget.DailyStudyWidgetProvider
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private val folderSyncStorage = LocalFolderSyncStorage(application)

    /** 串行化主卡片库的原子合并与落盘，确保异步写入期间用户的并发点赞/掌握操作绝不被旧快照覆盖。 */
    private val cardPersistMutex = Mutex()

    /** 串行化本地文件夹同步任务，避免防抖写入与前台检测并发交叉覆盖。 */
    private val folderSyncMutex = Mutex()
    private var folderAutoSyncJob: Job? = null
    private var topicPrecacheJob: Job? = null
    private var lastResumeSyncCheckMillis: Long = 0L
    private var lastObservedWidgetMutationSeq: Long = settingsStorage.loadWidgetCardsMutationSeq()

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
        topicPrecacheJob?.cancel()
        folderAutoSyncJob?.cancel()
        networkMonitor.stop()
        super.onCleared()
    }

    private fun resolvedAppLanguage(language: AppLanguage = _uiState.value.appLanguage): ResolvedAppLanguage {
        return AppLocaleManager.resolve(
            preference = language,
            systemLocale = AppLocaleManager.systemLocaleFrom(getApplication()),
        )
    }

    private fun localizedContext(language: AppLanguage = _uiState.value.appLanguage): Context {
        return AppLocaleManager.localizedContext(getApplication(), language)
    }

    private fun str(@StringRes id: Int, vararg args: Any): String {
        val ctx = localizedContext()
        return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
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
        val ptDate = AiQuotaTracker.currentPacificDateString()
        val quotaLedger = settingsStorage.loadQuotaLedger(ptDate)
        val cachedLiveModels = settingsStorage.loadCachedLiveModels()
        val initialProfile = GeminiModelOptions.resolveBatchProfile(settings.modelName, cachedLiveModels)
        val normalizedBatch = GeminiModelOptions.normalizeBatchCount(settings.dailyBatchCount, initialProfile)
        if (normalizedBatch != settings.dailyBatchCount) {
            settingsStorage.saveBatchCount(normalizedBatch)
        }
        val resolvedLang = resolvedAppLanguage(settings.appLanguage)
        val initialFolderStatus = when {
            settings.folderSyncTreeUri.isBlank() -> FolderSyncStatus.UNBOUND
            settings.folderSyncLastSyncedAtMillis > 0L -> FolderSyncStatus.SYNCED
            else -> FolderSyncStatus.IDLE
        }
        updateState {
            it.copy(
                todayDate = today,
                showKana = settings.showKana,
                isRecallMaskEnabled = settings.isRecallMaskEnabled,
                isQuickSwipeMarkEnabled = settings.isQuickSwipeMarkEnabled,
                autoFavoritePastedCards = settings.autoFavoritePastedCards,
                selectedScenario = settings.selectedScenario,
                dailyBatchCount = normalizedBatch,
                apiKey = settings.apiKey,
                modelName = settings.modelName,
                liveAvailableModels = cachedLiveModels,
                aiQuotaLedger = quotaLedger,
                quotaDatePt = ptDate,
                reminderEnabled = settings.reminderEnabled,
                reminderHour = settings.reminderHour,
                reminderMinute = settings.reminderMinute,
                reminderSkipWhenCompleted = settings.reminderSkipWhenCompleted,
                themeMode = settings.themeMode,
                fontScale = settings.fontScale,
                appLanguage = settings.appLanguage,
                ttsSpeechSpeed = settings.ttsSpeechSpeed,
                ttsPreferredVoiceId = settings.ttsPreferredVoiceId,
                ttsPlaybackMode = settings.ttsPlaybackMode,
                geminiTtsVoice = settings.geminiTtsVoice,
                folderSyncTreeUri = settings.folderSyncTreeUri,
                folderSyncDisplayName = settings.folderSyncDisplayName,
                folderSyncAutoEnabled = settings.folderSyncAutoEnabled,
                folderSyncStatus = initialFolderStatus,
                folderSyncLastSyncedAtMillis = settings.folderSyncLastSyncedAtMillis,
                widgetFeedMode = settings.widgetFeedMode,
                widgetVisualStyle = settings.widgetVisualStyle,
                widgetRecallMaskEnabled = settings.widgetRecallMaskEnabled,
                widgetShowKana = settings.widgetShowKana,
                widgetAutoRotateEnabled = settings.widgetAutoRotateEnabled,
                activeWidgetCount = DailyStudyWidgetProvider.getActiveWidgetCount(getApplication()),
                commuteAutoPlayConfig = CommuteAutoPlayConfig(
                    pendingOnly = settings.commuteAutoPlayPendingOnly,
                    repeatPerCard = settings.commuteAutoPlayRepeatCount,
                    loopDeck = settings.commuteAutoPlayLoop,
                ),
                isOnline = networkMonitor.isOnline.value,
            ).withComputedWeeklyStats(resolvedLang)
        }
        AppThemeManager.syncSystemNightMode(getApplication(), settings.themeMode)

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
                    ).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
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
            if (settings.folderSyncTreeUri.isNotBlank() && settings.folderSyncAutoEnabled) {
                syncWithBoundFolder(isManual = false, isInitialBind = false)
            }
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
        scheduleFolderAutoSync()
    }

    fun toggleRecallMask() {
        val next = !_uiState.value.isRecallMaskEnabled
        settingsStorage.saveRecallMaskEnabled(next)
        updateState { it.copy(isRecallMaskEnabled = next) }
        scheduleFolderAutoSync()
        emitMessage(
            str(if (next) R.string.toast_recall_mask_enabled else R.string.toast_recall_mask_disabled),
        )
    }

    fun toggleGeneratorExpanded() {
        updateState { it.copy(isGeneratorExpanded = !it.isGeneratorExpanded) }
    }

    fun toggleTrendExpanded() {
        updateState { it.copy(isTrendExpanded = !it.isTrendExpanded) }
    }

    fun toggleQuickSwipeMark() {
        val next = !_uiState.value.isQuickSwipeMarkEnabled
        settingsStorage.saveQuickSwipeMarkEnabled(next)
        updateState { it.copy(isQuickSwipeMarkEnabled = next) }
        emitMessage(
            str(if (next) R.string.toast_quick_swipe_enabled else R.string.toast_quick_swipe_disabled),
        )
    }

    fun updateTodayPagerPosition(cardId: String?, pageIndex: Int) {
        updateState { state ->
            if (state.hasPendingTodayPagerJump) return@updateState state
            val safePage = pageIndex.coerceAtLeast(0)
            if (state.todayActiveCardId == cardId && state.todayActivePageFallback == safePage) {
                state
            } else {
                state.copy(
                    todayActiveCardId = cardId,
                    todayActivePageFallback = safePage,
                )
            }
        }
    }

    fun consumeTodayPagerJump(version: Int, landedCardId: String?, landedPageIndex: Int) {
        updateState { state ->
            val nextConsumed = maxOf(state.consumedPagerJumpVersion, version)
            val safePage = landedPageIndex.coerceAtLeast(0)
            if (
                nextConsumed == state.consumedPagerJumpVersion &&
                state.todayActiveCardId == landedCardId &&
                state.todayActivePageFallback == safePage
            ) {
                state
            } else {
                state.copy(
                    consumedPagerJumpVersion = nextConsumed,
                    todayActiveCardId = landedCardId,
                    todayActivePageFallback = safePage,
                )
            }
        }
    }

    fun updateFavoriteReviewPage(pageIndex: Int) {
        updateState { state ->
            if (state.favoriteReviewCardIds.isEmpty()) return@updateState state
            val clamped = pageIndex.coerceIn(0, state.favoriteReviewCardIds.lastIndex)
            if (clamped == state.favoriteReviewInitialIndex) {
                state
            } else {
                state.copy(favoriteReviewInitialIndex = clamped)
            }
        }
    }

    fun updateHistoryDueReviewPage(pageIndex: Int) {
        updateState { state ->
            if (state.historyDueReviewCardIds.isEmpty()) return@updateState state
            val clamped = pageIndex.coerceIn(0, state.historyDueReviewCardIds.lastIndex)
            if (clamped == state.historyDueReviewInitialIndex) {
                state
            } else {
                state.copy(historyDueReviewInitialIndex = clamped)
            }
        }
    }

    fun selectThemeMode(mode: AppThemeMode) {
        settingsStorage.saveThemeMode(mode)
        AppThemeManager.syncSystemNightMode(getApplication(), mode)
        updateState { it.copy(themeMode = mode) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
        scheduleFolderAutoSync()
    }

    fun selectWidgetFeedMode(mode: WidgetFeedMode) {
        if (_uiState.value.widgetFeedMode == mode) return
        settingsStorage.saveWidgetFeedMode(mode)
        updateState { it.copy(widgetFeedMode = mode) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun selectWidgetVisualStyle(style: WidgetVisualStyle) {
        if (_uiState.value.widgetVisualStyle == style) return
        settingsStorage.saveWidgetVisualStyle(style)
        updateState { it.copy(widgetVisualStyle = style) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun setWidgetRecallMaskEnabled(enabled: Boolean) {
        if (_uiState.value.widgetRecallMaskEnabled == enabled) return
        settingsStorage.saveWidgetRecallMaskEnabled(enabled)
        updateState { it.copy(widgetRecallMaskEnabled = enabled) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun setWidgetShowKana(show: Boolean) {
        if (_uiState.value.widgetShowKana == show) return
        settingsStorage.saveWidgetShowKana(show)
        updateState { it.copy(widgetShowKana = show) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun setWidgetAutoRotateEnabled(enabled: Boolean) {
        if (_uiState.value.widgetAutoRotateEnabled == enabled) return
        settingsStorage.saveWidgetAutoRotateEnabled(enabled)
        updateState { it.copy(widgetAutoRotateEnabled = enabled) }
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
    }

    fun refreshActiveWidgetCount() {
        val count = DailyStudyWidgetProvider.getActiveWidgetCount(getApplication())
        if (_uiState.value.activeWidgetCount != count) {
            updateState { it.copy(activeWidgetCount = count) }
        }
    }

    fun onWidgetPinnedFromSystem() {
        refreshActiveWidgetCount()
        emitMessage(str(R.string.toast_widget_pinned_success))
    }

    /**
     * 检测桌面小部件是否在后台直接修改了 study_cards.json（如「✓ 已掌握」「★ 收藏」），
     * 若有变更则原子重新加载卡片库并触发本地文件夹防抖同步，确保双端状态完全一致。
     */
    fun syncExternalWidgetMutationsIfNeeded() {
        val latestSeq = settingsStorage.loadWidgetCardsMutationSeq()
        if (latestSeq == lastObservedWidgetMutationSeq) {
            refreshActiveWidgetCount()
            return
        }
        viewModelScope.launch {
            syncExternalWidgetMutationsLocked()
            refreshActiveWidgetCount()
        }
    }

    private suspend fun syncExternalWidgetMutationsLocked() {
        val latestSeq = settingsStorage.loadWidgetCardsMutationSeq()
        if (latestSeq == lastObservedWidgetMutationSeq) return
        cardPersistMutex.withLock {
            val recheckedSeq = settingsStorage.loadWidgetCardsMutationSeq()
            if (recheckedSeq == lastObservedWidgetMutationSeq) return
            val reloaded = cardStorage.loadAllCards()
            val today = CardJsonCodec.todayDateString()
            updateState { state ->
                state.copy(
                    allCards = reloaded,
                    todayDate = today,
                ).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
            }
            lastObservedWidgetMutationSeq = recheckedSeq
        }
        refreshOfflineMetricsAndCatalog(refreshOfflineCounts = false)
        scheduleFolderAutoSync()
    }

    fun selectFontScale(scale: ReadingFontScale) {
        settingsStorage.saveFontScale(scale)
        updateState { it.copy(fontScale = scale) }
        scheduleFolderAutoSync()
    }

    fun selectAppLanguage(language: AppLanguage) {
        if (_uiState.value.appLanguage == language) return
        settingsStorage.saveAppLanguage(language)
        val resolvedLang = resolvedAppLanguage(language)
        updateState {
            it.copy(appLanguage = language).withComputedWeeklyStats(resolvedLang)
        }
        ReminderNotificationHelper.ensureChannel(getApplication())
        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
        scheduleFolderAutoSync()
        val ctx = localizedContext(language)
        val label = ctx.getString(language.displayNameRes())
        emitMessage(ctx.getString(R.string.toast_language_switched, label))
    }

    fun selectTtsSpeechSpeed(speed: TtsSpeechSpeed) {
        settingsStorage.saveTtsSpeechSpeed(speed)
        updateState { it.copy(ttsSpeechSpeed = speed) }
        scheduleFolderAutoSync()
    }

    fun selectTtsPreferredVoice(voiceId: String) {
        val cleaned = voiceId.trim()
        settingsStorage.saveTtsPreferredVoiceId(cleaned)
        updateState { it.copy(ttsPreferredVoiceId = cleaned) }
    }

    fun selectTtsPlaybackMode(mode: TtsPlaybackMode) {
        settingsStorage.saveTtsPlaybackMode(mode)
        updateState { it.copy(ttsPlaybackMode = mode) }
        scheduleFolderAutoSync()
    }

    fun selectGeminiTtsVoice(voice: GeminiTtsVoice) {
        settingsStorage.saveGeminiTtsVoice(voice)
        updateState { it.copy(geminiTtsVoice = voice) }
        scheduleFolderAutoSync()
    }

    fun selectScenario(scenario: StudyScenario) {
        settingsStorage.saveSelectedScenario(scenario)
        updateState { it.copy(selectedScenario = scenario) }
        scheduleFolderAutoSync()
    }

    fun selectBatchCount(count: Int) {
        val normalized = GeminiModelOptions.normalizeBatchCount(count, _uiState.value.activeModelProfile)
        settingsStorage.saveBatchCount(normalized)
        updateState { it.copy(dailyBatchCount = normalized) }
        scheduleFolderAutoSync()
    }

    fun saveApiSettings(apiKey: String, modelName: String) {
        val trimmedKey = apiKey.trim()
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelName)
        val prevModel = _uiState.value.modelName
        settingsStorage.saveApiConfig(trimmedKey, normalizedModel)
        if (trimmedKey.isEmpty()) {
            settingsStorage.clearCachedLiveModels()
        }
        val currentState = _uiState.value
        val nextLiveModels = if (trimmedKey.isEmpty()) emptyList() else currentState.liveAvailableModels
        val nextProfile = GeminiModelOptions.resolveBatchProfile(normalizedModel, nextLiveModels)
        val nextBatchCount = GeminiModelOptions.normalizeBatchCount(currentState.dailyBatchCount, nextProfile)
        if (nextBatchCount != currentState.dailyBatchCount) {
            settingsStorage.saveBatchCount(nextBatchCount)
        }
        updateState {
            it.copy(
                apiKey = trimmedKey,
                modelName = normalizedModel,
                dailyBatchCount = nextBatchCount,
                liveAvailableModels = nextLiveModels,
            )
        }
        if (prevModel != normalizedModel || nextBatchCount != currentState.dailyBatchCount) {
            scheduleFolderAutoSync()
        }
        emitMessage(str(R.string.toast_api_config_saved, normalizedModel))
    }

    fun fetchLiveAvailableModels(apiKeyOverride: String? = null) {
        val state = _uiState.value
        if (state.isFetchingModels) return
        val keyToUse = apiKeyOverride?.trim()?.ifEmpty { null } ?: state.apiKey.trim()
        if (keyToUse.isEmpty()) {
            emitMessage(str(R.string.toast_models_need_api_key))
            return
        }
        if (!state.isOnline) {
            emitMessage(str(R.string.toast_models_offline))
            return
        }

        updateState { it.copy(isFetchingModels = true) }
        val lang = resolvedAppLanguage(state.appLanguage)
        viewModelScope.launch {
            val result = geminiApiClient.fetchAvailableModels(keyToUse, language = lang)
            result.onSuccess { models ->
                settingsStorage.saveCachedLiveModels(models)
                val latest = _uiState.value
                val nextProfile = GeminiModelOptions.resolveBatchProfile(latest.modelName, models)
                val nextBatchCount = GeminiModelOptions.normalizeBatchCount(latest.dailyBatchCount, nextProfile)
                if (nextBatchCount != latest.dailyBatchCount) {
                    settingsStorage.saveBatchCount(nextBatchCount)
                }
                updateState {
                    it.copy(
                        isFetchingModels = false,
                        liveAvailableModels = models,
                        dailyBatchCount = nextBatchCount,
                    )
                }
                emitMessage(str(R.string.toast_models_fetched, models.size))
            }.onFailure { error ->
                updateState { it.copy(isFetchingModels = false) }
                emitMessage(
                    error.message ?: str(R.string.toast_models_fetch_failed, str(R.string.error_network_or_key)),
                )
            }
        }
    }

    fun setModelDailyQuotaLimit(modelId: String, dailyLimit: Int?) {
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelId)
        val ptDate = AiQuotaTracker.currentPacificDateString()
        val updatedLedger = _uiState.value.aiQuotaLedger.setCustomDailyLimit(
            rawModelId = normalizedModel,
            dailyLimit = dailyLimit,
            currentPtDate = ptDate,
        )
        settingsStorage.saveQuotaLedger(updatedLedger)
        settingsStorage.touchSettingsUpdatedAt()
        updateState {
            it.copy(
                aiQuotaLedger = updatedLedger,
                quotaDatePt = ptDate,
            )
        }
        scheduleFolderAutoSync()
        val snapshot = updatedLedger.snapshotFor(normalizedModel, ptDate)
        val shortName = GeminiModelOptions.shortDisplayName(normalizedModel)
        if (dailyLimit == null || dailyLimit <= 0) {
            emitMessage(str(R.string.toast_quota_limit_restored, shortName, snapshot.dailyLimit))
        } else {
            emitMessage(str(R.string.toast_quota_limit_updated, shortName, snapshot.dailyLimit))
        }
    }

    fun calibrateModelUsedCount(modelId: String, usedCount: Int) {
        val normalizedModel = GeminiModelOptions.sanitizeModelName(modelId)
        val ptDate = AiQuotaTracker.currentPacificDateString()
        val updatedLedger = _uiState.value.aiQuotaLedger.setUsedCount(
            rawModelId = normalizedModel,
            usedCount = usedCount,
            currentPtDate = ptDate,
        )
        settingsStorage.saveQuotaLedger(updatedLedger)
        updateState {
            it.copy(
                aiQuotaLedger = updatedLedger,
                quotaDatePt = ptDate,
            )
        }
        val snapshot = updatedLedger.snapshotFor(normalizedModel, ptDate)
        val shortName = GeminiModelOptions.shortDisplayName(normalizedModel)
        if (snapshot.usedToday == 0) {
            emitMessage(
                str(R.string.toast_quota_calibrated_zero, shortName, snapshot.remainingToday, snapshot.dailyLimit),
            )
        } else {
            emitMessage(
                str(
                    R.string.toast_quota_calibrated,
                    shortName,
                    snapshot.usedToday,
                    snapshot.remainingToday,
                    snapshot.dailyLimit,
                ),
            )
        }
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
            emitMessage(str(R.string.toast_generate_need_api_key))
            return
        }

        val today = CardJsonCodec.todayDateString()
        val targetCount = state.effectiveBatchCount
        val profile = state.activeModelProfile
        val usedModel = state.modelName
        val lang = resolvedAppLanguage(state.appLanguage)

        updateState {
            it.copy(
                isGenerating = true,
                isGeneratingFromPaste = false,
                todayDate = today,
            )
        }

        viewModelScope.launch {
            val initialQueue = offlineRepository.loadPrefetchQueue()
            val recentTerms = (initialQueue.map { it.targetTerm } + _uiState.value.allCards.map { it.targetTerm })
                .distinct()
                .take(GeminiApiClient.MAX_AVOID_TERMS)

            val result = geminiApiClient.generateCards(
                apiKey = trimmedKey,
                modelName = usedModel,
                scenario = state.selectedScenario,
                batchCount = targetCount,
                recentLearnedTerms = recentTerms,
                language = lang,
                readTimeoutMs = profile.readTimeoutMs(targetCount),
            )

            result.onSuccess { generatedCards ->
                val quotaSnapshot = recordAiRequestSuccess(usedModel)
                var splitResult = BatchSplitResult(
                    immediateCards = emptyList(),
                    overflowPrefetchCards = emptyList(),
                    skippedDuplicateCount = 0,
                )
                cardPersistMutex.withLock {
                    val latestQueue = offlineRepository.loadPrefetchQueue()
                    val split = StudyCardOperations.deduplicateBatchAndSplit(
                        generatedCards = generatedCards,
                        existingAllCards = _uiState.value.allCards,
                        existingPrefetchQueue = latestQueue,
                        immediateLimit = GeminiModelOptions.TODAY_AI_IMMEDIATE_LIMIT,
                    )
                    splitResult = split

                    val updatedQueue = if (split.overflowPrefetchCards.isNotEmpty()) {
                        val learnedKeys = (_uiState.value.allCards + split.immediateCards)
                            .map { CardJsonCodec.normalizeTermKey(it.targetTerm) }
                            .toSet()
                        offlineRepository.appendToPrefetchQueue(
                            existingQueue = latestQueue,
                            newCards = split.overflowPrefetchCards,
                            learnedTerms = learnedKeys,
                        )
                    } else {
                        latestQueue
                    }

                    val committed = updateStateAndGet { prev ->
                        val nextList = if (split.immediateCards.isNotEmpty()) {
                            (split.immediateCards + prev.allCards).sortedByDescending { it.createdAtMillis }
                        } else {
                            prev.allCards
                        }
                        prev.copy(
                            isGenerating = false,
                            isGeneratingFromPaste = false,
                            allCards = nextList,
                            todayDate = today,
                            prefetchQueueCount = updatedQueue.size,
                            isGeneratorExpanded = if (split.immediateCards.isNotEmpty()) false else prev.isGeneratorExpanded,
                            reviewingHistoryCardId = if (split.immediateCards.isNotEmpty()) null else prev.reviewingHistoryCardId,
                            pagerTargetCardId = if (split.immediateCards.isNotEmpty()) {
                                split.immediateCards.first().id
                            } else {
                                prev.pagerTargetCardId
                            },
                            todayActiveCardId = if (split.immediateCards.isNotEmpty()) {
                                split.immediateCards.first().id
                            } else {
                                prev.todayActiveCardId
                            },
                            todayActivePageFallback = if (split.immediateCards.isNotEmpty()) 0 else prev.todayActivePageFallback,
                            pagerJumpVersion = if (split.immediateCards.isNotEmpty()) {
                                prev.pagerJumpVersion + 1
                            } else {
                                prev.pagerJumpVersion
                            },
                        ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                    }
                    if (split.immediateCards.isNotEmpty()) {
                        settingsStorage.clearCardDeletionTombstones(split.immediateCards.map { it.targetTerm })
                        runCatching { cardStorage.saveAllCards(committed.allCards) }
                            .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
                    }
                }
                if (splitResult.immediateCards.isNotEmpty() || splitResult.overflowPrefetchCards.isNotEmpty()) {
                    scheduleFolderAutoSync()
                }
                DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                refreshOfflineMetricsAndCatalog(
                    refreshOfflineCounts = true,
                    refreshQueueCount = true,
                )
                val shortModel = GeminiModelOptions.shortDisplayName(usedModel)
                val totalFresh = splitResult.immediateCards.size + splitResult.overflowPrefetchCards.size
                val baseMsg = when {
                    totalFresh == 0 -> str(R.string.toast_generate_all_duplicate)
                    splitResult.overflowPrefetchCards.isNotEmpty() -> str(
                        R.string.toast_generate_split_success,
                        totalFresh,
                        splitResult.immediateCards.size,
                        splitResult.overflowPrefetchCards.size,
                        shortModel,
                    )
                    else -> str(
                        R.string.toast_generate_success,
                        splitResult.immediateCards.size,
                        shortModel,
                    )
                }
                emitMessage(formatSuccessWithQuotaHint(baseMsg, quotaSnapshot))
            }.onFailure { error ->
                recordAiRequestFailureIfRateLimited(usedModel, error)
                updateState { it.copy(isGenerating = false, isGeneratingFromPaste = false) }
                emitMessage(
                    error.message ?: str(R.string.toast_generate_failed, str(R.string.error_network_or_key)),
                )
            }
        }
    }

    fun updatePasteSourceText(text: String) {
        updateState { it.copy(pasteSourceText = text) }
    }

    fun setAutoFavoritePastedCards(enabled: Boolean) {
        settingsStorage.saveAutoFavoritePastedCards(enabled)
        updateState { it.copy(autoFavoritePastedCards = enabled) }
    }

    fun generateCardsFromPastedText() {
        val state = _uiState.value
        if (state.isGenerating) return

        val sourceText = state.pasteSourceText.trim()
        if (sourceText.isEmpty()) {
            emitMessage(str(R.string.toast_paste_empty))
            return
        }
        if (!state.isOnline) {
            emitMessage(str(R.string.toast_paste_offline))
            return
        }
        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage(str(R.string.toast_paste_need_api_key))
            return
        }

        val today = CardJsonCodec.todayDateString()
        val recentTerms = state.allCards
            .take(GeminiApiClient.MAX_AVOID_TERMS)
            .map { it.targetTerm }
            .distinct()
        val profile = state.activeModelProfile
        val maxExtract = profile.maxPasteExtractCards
        val usedModel = state.modelName
        val lang = resolvedAppLanguage(state.appLanguage)

        updateState {
            it.copy(
                isGenerating = true,
                isGeneratingFromPaste = true,
                isGeneratingFromImage = false,
                todayDate = today,
            )
        }

        viewModelScope.launch {
            val result = geminiApiClient.generateCardsFromSourceText(
                apiKey = trimmedKey,
                modelName = usedModel,
                sourceText = sourceText,
                scenario = state.selectedScenario,
                maxCards = maxExtract,
                recentLearnedTerms = recentTerms,
                language = lang,
                readTimeoutMs = profile.readTimeoutMs(maxExtract),
            )

            result.onSuccess { extractedCards ->
                val quotaSnapshot = recordAiRequestSuccess(usedModel)
                stageParsedCardsForReview(extractedCards)
                emitLowQuotaWarningIfNeeded(quotaSnapshot)
            }.onFailure { error ->
                recordAiRequestFailureIfRateLimited(usedModel, error)
                updateState {
                    it.copy(
                        isGenerating = false,
                        isGeneratingFromPaste = false,
                        isGeneratingFromImage = false,
                    )
                }
                emitMessage(
                    error.message ?: str(R.string.toast_paste_failed, str(R.string.error_network_or_key)),
                )
            }
        }
    }

    /**
     * 通过 Android 系统照片选择器或外部应用分享的图片 URI，在本地安全缩放编码后
     * 调用 Gemini 多模态 API 自动识图提词，并复审后入库。
     */
    fun generateCardsFromImageUri(contentResolver: ContentResolver, imageUri: Uri) {
        val state = _uiState.value
        if (state.isGenerating) return

        if (!state.isOnline) {
            emitMessage(str(R.string.toast_image_offline))
            return
        }
        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage(str(R.string.toast_image_need_api_key))
            return
        }

        val today = CardJsonCodec.todayDateString()
        val recentTerms = state.allCards
            .take(GeminiApiClient.MAX_AVOID_TERMS)
            .map { it.targetTerm }
            .distinct()
        val profile = state.activeModelProfile
        val maxExtract = profile.maxPasteExtractCards
        val usedModel = state.modelName
        val lang = resolvedAppLanguage(state.appLanguage)
        val optionalHint = state.pasteSourceText.trim()

        updateState {
            it.copy(
                isGenerating = true,
                isGeneratingFromPaste = true,
                isGeneratingFromImage = true,
                isGeneratorExpanded = false,
                todayDate = today,
            )
        }

        viewModelScope.launch {
            val encodedResult = withContext(Dispatchers.IO) {
                ImagePayloadEncoder.encodeUriToJpegBase64(contentResolver, imageUri)
            }
            val encodedPayload = encodedResult.getOrElse { error ->
                Log.w("StudyViewModel", "Failed to encode image uri", error)
                updateState {
                    it.copy(
                        isGenerating = false,
                        isGeneratingFromPaste = false,
                        isGeneratingFromImage = false,
                    )
                }
                emitMessage(str(R.string.toast_image_read_failed))
                return@launch
            }

            val result = geminiApiClient.generateCardsFromImage(
                apiKey = trimmedKey,
                modelName = usedModel,
                imageBase64 = encodedPayload.base64Data,
                mimeType = encodedPayload.mimeType,
                optionalHintText = optionalHint,
                scenario = state.selectedScenario,
                maxCards = maxExtract,
                recentLearnedTerms = recentTerms,
                language = lang,
                readTimeoutMs = profile.readTimeoutMs(maxExtract).coerceAtLeast(35_000),
            )

            result.onSuccess { extractedCards ->
                val quotaSnapshot = recordAiRequestSuccess(usedModel)
                if (extractedCards.isEmpty()) {
                    updateState {
                        it.copy(
                            isGenerating = false,
                            isGeneratingFromPaste = false,
                            isGeneratingFromImage = false,
                        )
                    }
                    emitMessage(str(R.string.toast_image_no_terms_found))
                } else {
                    stageParsedCardsForReview(extractedCards)
                }
                emitLowQuotaWarningIfNeeded(quotaSnapshot)
            }.onFailure { error ->
                recordAiRequestFailureIfRateLimited(usedModel, error)
                updateState {
                    it.copy(
                        isGenerating = false,
                        isGeneratingFromPaste = false,
                        isGeneratingFromImage = false,
                    )
                }
                emitMessage(
                    error.message ?: str(R.string.toast_paste_failed, str(R.string.error_network_or_key)),
                )
            }
        }
    }

    internal fun stageParsedCardsForReview(extractedCards: List<StudyCard>) {
        val seenKeys = HashSet<String>()
        val uniqueBatch = buildList {
            for (card in extractedCards) {
                val key = CardJsonCodec.normalizeTermKey(card.targetTerm)
                if (key.isNotEmpty() && seenKeys.add(key)) {
                    add(
                        if (card.id.isBlank()) card.copy(id = UUID.randomUUID().toString()) else card,
                    )
                }
            }
        }
        updateState { prev ->
            val existingTermKeys = prev.allCards
                .map { CardJsonCodec.normalizeTermKey(it.targetTerm) }
                .filter { it.isNotEmpty() }
                .toSet()
            val duplicateKeys = uniqueBatch
                .map { CardJsonCodec.normalizeTermKey(it.targetTerm) }
                .filter { it in existingTermKeys }
                .toSet()
            prev.copy(
                isGenerating = false,
                isGeneratingFromPaste = false,
                isGeneratingFromImage = false,
                isGeneratorExpanded = false,
                pendingParsedCards = uniqueBatch,
                selectedParsedCardIds = uniqueBatch.map { it.id }.toSet(),
                parsedDuplicateTermKeys = duplicateKeys,
            )
        }
    }

    fun toggleParsedCardSelection(cardId: String) {
        updateState { prev ->
            if (prev.pendingParsedCards.none { it.id == cardId }) return@updateState prev
            val nextSelected = if (cardId in prev.selectedParsedCardIds) {
                prev.selectedParsedCardIds - cardId
            } else {
                prev.selectedParsedCardIds + cardId
            }
            prev.copy(selectedParsedCardIds = nextSelected)
        }
    }

    fun selectAllParsedCards() {
        updateState { prev ->
            prev.copy(selectedParsedCardIds = prev.pendingParsedCards.map { it.id }.toSet())
        }
    }

    fun clearAllParsedCardSelections() {
        updateState { prev ->
            prev.copy(selectedParsedCardIds = emptySet())
        }
    }

    fun dismissParsedCardReview() {
        updateState { prev ->
            prev.copy(
                pendingParsedCards = emptyList(),
                selectedParsedCardIds = emptySet(),
                parsedDuplicateTermKeys = emptySet(),
            )
        }
    }

    fun confirmImportParsedCards() {
        val state = _uiState.value
        val selectedCards = state.pendingParsedCards.filter { it.id in state.selectedParsedCardIds }
        if (selectedCards.isEmpty()) {
            emitMessage(str(R.string.toast_paste_none_selected))
            return
        }

        val today = CardJsonCodec.todayDateString()
        val now = System.currentTimeMillis()
        val autoStar = state.autoFavoritePastedCards
        val stamped = selectedCards.mapIndexed { idx, card ->
            card.copy(
                id = UUID.randomUUID().toString(),
                createdDate = today,
                createdAtMillis = now + (selectedCards.size - idx),
                isFavorite = autoStar,
                isMastered = false,
                reviewCount = 0,
                wrongCount = 0,
                nextReviewDate = "",
                lastReviewedDate = "",
                updatedAtMillis = now,
            )
        }

        viewModelScope.launch {
            cardPersistMutex.withLock {
                val committed = updateStateAndGet { prev ->
                    val nextList = (stamped + prev.allCards).sortedByDescending { it.createdAtMillis }
                    prev.copy(
                        allCards = nextList,
                        todayDate = today,
                        pendingParsedCards = emptyList(),
                        selectedParsedCardIds = emptySet(),
                        parsedDuplicateTermKeys = emptySet(),
                        pasteSourceText = "",
                        isGeneratorExpanded = false,
                        reviewingHistoryCardId = null,
                        pagerTargetCardId = stamped.firstOrNull()?.id,
                        todayActiveCardId = stamped.firstOrNull()?.id,
                        todayActivePageFallback = 0,
                        pagerJumpVersion = prev.pagerJumpVersion + 1,
                    ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                }
                settingsStorage.clearCardDeletionTombstones(stamped.map { it.targetTerm })
                runCatching { cardStorage.saveAllCards(committed.allCards) }
                    .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
            }
            scheduleFolderAutoSync()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
            val favHint = if (autoStar) str(R.string.toast_paste_suffix_favorited) else ""
            emitMessage(str(R.string.toast_paste_imported, stamped.size, favHint))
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
                    batchCount = state.effectiveBatchCount,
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
                            pagerTargetCardId = drawn.cards.firstOrNull()?.id,
                            todayActiveCardId = drawn.cards.firstOrNull()?.id,
                            todayActivePageFallback = 0,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                            prefetchQueueCount = drawn.remainingPrefetchQueue.size,
                        ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                    }
                    settingsStorage.clearCardDeletionTombstones(drawn.cards.map { it.targetTerm })
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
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
                emitMessage(str(R.string.toast_offline_draw_empty))
                return@launch
            }

            scheduleFolderAutoSync()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)

            val sourceParts = buildList {
                if (drawResult.fromPrefetchCount > 0) {
                    add(str(R.string.toast_offline_draw_part_prefetch, drawResult.fromPrefetchCount))
                }
                if (drawResult.fromCustomDeckCount > 0) {
                    add(str(R.string.toast_offline_draw_part_custom, drawResult.fromCustomDeckCount))
                }
                if (drawResult.fromBuiltInCount > 0) {
                    add(str(R.string.toast_offline_draw_part_builtin, drawResult.fromBuiltInCount))
                }
            }
            emitMessage(str(R.string.toast_offline_draw_breakdown, sourceParts.joinToString(" + ")))
        }
    }

    fun importCustomOfflineDeckFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val jsonText = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException(str(R.string.toast_deck_import_read_failed))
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
                scheduleFolderAutoSync()
                emitMessage(
                    str(
                        R.string.toast_deck_import_summary,
                        summary.addedCount,
                        summary.skippedCount,
                        summary.totalAfterImport,
                        remaining,
                    ),
                )
            }.onFailure { error ->
                emitMessage(
                    str(R.string.toast_deck_import_failed, error.message ?: str(R.string.error_invalid_json)),
                )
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
            scheduleFolderAutoSync()
            emitMessage(str(R.string.toast_deck_custom_cleared_simple))
        }
    }

    fun prefetchOfflineCards(count: Int? = null) {
        val state = _uiState.value
        if (state.isPrefetchingOffline) return

        if (!state.isOnline) {
            emitMessage(str(R.string.toast_prefetch_offline))
            return
        }

        val trimmedKey = state.apiKey.trim()
        if (trimmedKey.isEmpty()) {
            emitMessage(str(R.string.toast_prefetch_need_api_key))
            return
        }

        val profile = state.activeModelProfile
        val targetCount = (count ?: state.effectivePrefetchCount).coerceIn(
            GeminiModelOptions.DEFAULT_BATCH_COUNT,
            profile.maxBatchCount,
        )

        updateState { it.copy(isPrefetchingOffline = true) }

        val usedModel = state.modelName
        val lang = resolvedAppLanguage(state.appLanguage)
        viewModelScope.launch {
            val currentQueue = offlineRepository.loadPrefetchQueue()
            val learnedNormalized = _uiState.value.allCards
                .map { CardJsonCodec.normalizeTermKey(it.targetTerm) }
                .toSet()
            val avoidTerms = (currentQueue.map { it.targetTerm } + _uiState.value.allCards.map { it.targetTerm })
                .distinct()
                .take(GeminiApiClient.MAX_AVOID_TERMS)

            val result = geminiApiClient.generateCards(
                apiKey = trimmedKey,
                modelName = usedModel,
                scenario = state.selectedScenario,
                batchCount = targetCount,
                recentLearnedTerms = avoidTerms,
                language = lang,
                readTimeoutMs = profile.readTimeoutMs(targetCount),
            )

            result.onSuccess { generated ->
                val quotaSnapshot = recordAiRequestSuccess(usedModel)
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
                if (_uiState.value.isDeckBrowserOpen) {
                    reloadDeckCatalog()
                }
                if (added > 0) {
                    scheduleFolderAutoSync()
                }
                val baseMsg = if (added > 0) {
                    str(R.string.toast_prefetch_success, added, updatedQueue.size)
                } else {
                    str(R.string.toast_prefetch_duplicate)
                }
                emitMessage(formatSuccessWithQuotaHint(baseMsg, quotaSnapshot))
            }.onFailure { error ->
                recordAiRequestFailureIfRateLimited(usedModel, error)
                updateState { it.copy(isPrefetchingOffline = false) }
                emitMessage(
                    str(R.string.toast_prefetch_failed, error.message ?: str(R.string.error_network_or_key)),
                )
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
            scheduleFolderAutoSync()
            emitMessage(str(R.string.toast_prefetch_cleared))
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
            ).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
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
            state.copy(allCards = nextCards).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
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
                state.copy(allCards = nextCards).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
            }
            persistCurrentCards(refreshOfflineCounts = false)
        }
        emitMessage(
            str(
                if (mastered) R.string.toast_card_marked_mastered else R.string.toast_card_marked_pending,
                card.targetTerm,
            ),
        )
    }

    fun updateCardPersonalNote(cardId: String, rawNote: String) {
        val cleaned = rawNote.trim()
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (target.personalNote == cleaned) return
        val now = System.currentTimeMillis()
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(personalNote = cleaned, updatedAtMillis = now) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
        emitMessage(str(if (cleaned.isNotEmpty()) R.string.toast_note_saved else R.string.toast_note_cleared))
    }

    fun toggleFavorite(cardId: String, allowUndoSnackbar: Boolean = false) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        val nextFavorite = !target.isFavorite
        val now = System.currentTimeMillis()
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isFavorite = nextFavorite, updatedAtMillis = now) else item
            }
            state.copy(allCards = nextCards)
        }
        persistCurrentCards(refreshOfflineCounts = false)
        if (nextFavorite) {
            emitMessage(str(R.string.toast_card_favorited, target.targetTerm))
        } else if (allowUndoSnackbar) {
            _snackbarEvents.tryEmit(
                SnackbarNotification(
                    message = str(R.string.toast_card_unfavorited, target.targetTerm),
                    actionLabel = str(R.string.action_undo),
                    undoUnfavoriteCardId = target.id,
                ),
            )
        } else {
            emitMessage(str(R.string.toast_card_unfavorited, target.targetTerm))
        }
    }

    fun restoreFavorite(cardId: String) {
        val target = _uiState.value.allCards.firstOrNull { it.id == cardId } ?: return
        if (target.isFavorite) return
        val now = System.currentTimeMillis()
        updateState { state ->
            val nextCards = state.allCards.map { item ->
                if (item.id == cardId) item.copy(isFavorite = true, updatedAtMillis = now) else item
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
            emitMessage(str(R.string.toast_favorites_review_empty))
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
            emitMessage(str(R.string.toast_due_review_empty))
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
     * 响应桌面小组件点击事件，直达目标词卡（若小部件在后台修改过卡片状态，先原子同步再定位）。
     */
    fun openCardFromWidget(cardId: String) {
        val trimmed = cardId.trim()
        if (settingsStorage.loadWidgetCardsMutationSeq() != lastObservedWidgetMutationSeq) {
            viewModelScope.launch {
                syncExternalWidgetMutationsLocked()
                navigateToCardFromWidget(trimmed)
            }
            return
        }
        navigateToCardFromWidget(trimmed)
    }

    private fun navigateToCardFromWidget(trimmed: String) {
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
                todayActiveCardId = if (isTodayCard) target.id else prev.todayActiveCardId,
                todayActivePageFallback = if (isTodayCard) 0 else prev.todayActivePageFallback,
                pagerJumpVersion = if (isTodayCard) prev.pagerJumpVersion + 1 else prev.pagerJumpVersion,
            )
        }
    }

    /**
     * 响应长按桌面图标「快捷抽卡」或空小部件 CTA：直达今日页并打开抽卡底部面板（强制切换至离线抽卡模式）。
     */
    fun openQuickDrawFromShortcut() {
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.TODAY,
                isDeckBrowserOpen = false,
                reviewingHistoryCardId = null,
                isGeneratorExpanded = true,
                offlineDrawModeRequestVersion = prev.offlineDrawModeRequestVersion + 1,
            )
        }
    }

    /**
     * 响应长按桌面图标「原文解析」：直达今日页并打开底部面板（强制切换至粘贴原文 AI 提取模式）。
     */
    fun openPasteAnalyzeFromShortcut() {
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.TODAY,
                isDeckBrowserOpen = false,
                reviewingHistoryCardId = null,
                isGeneratorExpanded = true,
                pasteModeRequestVersion = prev.pasteModeRequestVersion + 1,
            )
        }
    }

    /**
     * 响应外部应用文本分享（ACTION_SEND）或系统划词菜单（ACTION_PROCESS_TEXT）：
     * 直达今日页并打开底部面板（强制切换至原文提取模式），自动回填截断后的文本。
     */
    fun openPasteWithSharedText(rawText: String) {
        val sanitized = rawText.trim().take(GeminiApiClient.MAX_PASTE_SOURCE_CHARS)
        if (sanitized.isEmpty()) {
            openPasteAnalyzeFromShortcut()
            return
        }
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.TODAY,
                isDeckBrowserOpen = false,
                reviewingHistoryCardId = null,
                pasteSourceText = sanitized,
                isGeneratorExpanded = true,
                pasteModeRequestVersion = prev.pasteModeRequestVersion + 1,
            )
        }
        emitMessage(str(R.string.toast_shared_text_loaded))
    }

    /**
     * 响应外部应用图片/截屏分享（ACTION_SEND 图片流）：
     * 若在线且已配置 API Key 直接触发多模态 AI 识图制卡；否则打开原文/识图面板并给出提示。
     */
    fun openImageAnalyzeFromShare(imageUriString: String) {
        val parsedUri = runCatching { Uri.parse(imageUriString) }.getOrNull()
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.TODAY,
                isDeckBrowserOpen = false,
                reviewingHistoryCardId = null,
            )
        }
        if (parsedUri == null || imageUriString.isBlank()) {
            emitMessage(str(R.string.toast_image_read_failed))
            return
        }
        val state = _uiState.value
        if (!state.isOnline || state.apiKey.isBlank()) {
            updateState { prev ->
                prev.copy(
                    isGeneratorExpanded = true,
                    pasteModeRequestVersion = prev.pasteModeRequestVersion + 1,
                )
            }
            emitMessage(
                str(if (!state.isOnline) R.string.toast_image_offline else R.string.toast_image_need_api_key),
            )
            return
        }
        generateCardsFromImageUri(getApplication<Application>().contentResolver, parsedUri)
    }

    /**
     * 响应智能提醒通知直达 SRS 到期复习：
     * 若存在到期复习词卡则一键开启到期专享复习队列；若已清空则回落至今日页并温柔提示。
     */
    fun openDueReviewFromNotification() {
        val state = _uiState.value
        if (state.dueReviewCards.isNotEmpty()) {
            updateState {
                it.copy(
                    isDeckBrowserOpen = false,
                    reviewingHistoryCardId = null,
                )
            }
            startHistoryDueReview(null)
        } else {
            updateState {
                it.copy(
                    currentTab = AppTab.TODAY,
                    isDeckBrowserOpen = false,
                    reviewingHistoryCardId = null,
                )
            }
            emitMessage(str(R.string.toast_reminder_no_due_today))
        }
    }

    /**
     * 响应长按桌面图标「添加小部件」：直达设置页并弹出桌面小部件配置面板（同时由宿主尝试唤起系统固定弹窗）。
     */
    fun openWidgetConfigSheetFromShortcut() {
        val activeCount = DailyStudyWidgetProvider.getActiveWidgetCount(getApplication())
        updateState { prev ->
            prev.copy(
                currentTab = AppTab.SETTINGS,
                isDeckBrowserOpen = false,
                activeWidgetCount = activeCount,
                widgetSheetRequestVersion = prev.widgetSheetRequestVersion + 1,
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
            val nextTodayActiveCardId = if (state.todayActiveCardId == cardId) null else state.todayActiveCardId
            val remainingTodayCount = remaining.count { it.createdDate == state.todayDate }
            state.copy(
                allCards = remaining,
                reviewingHistoryCardId = nextReviewId,
                todayActiveCardId = nextTodayActiveCardId,
                todayActivePageFallback = if (remainingTodayCount == 0) {
                    0
                } else {
                    state.todayActivePageFallback.coerceIn(0, remainingTodayCount - 1)
                },
                favoriteReviewCardIds = nextFavoriteReviewIds,
                favoriteReviewInitialIndex = if (nextFavoriteReviewIds.isEmpty()) 0 else {
                    state.favoriteReviewInitialIndex.coerceAtMost(nextFavoriteReviewIds.lastIndex)
                },
                historyDueReviewCardIds = nextHistoryDueIds,
                historyDueReviewInitialIndex = if (nextHistoryDueIds.isEmpty()) 0 else {
                    state.historyDueReviewInitialIndex.coerceAtMost(nextHistoryDueIds.lastIndex)
                },
                quizSelections = state.quizSelections - cardId,
            ).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
        }
        settingsStorage.recordCardDeletionTombstone(target.targetTerm)
        persistCurrentCards(refreshOfflineCounts = true)
        _snackbarEvents.tryEmit(
            SnackbarNotification(
                message = str(R.string.toast_card_deleted, target.targetTerm),
                actionLabel = str(R.string.action_undo),
                undoDeletedCard = target,
            ),
        )
    }

    fun restoreDeletedCard(card: StudyCard) {
        val now = System.currentTimeMillis()
        val stamped = card.copy(updatedAtMillis = now)
        updateState { state ->
            if (state.allCards.any { it.id == card.id }) return@updateState state
            val restored = (state.allCards + stamped).sortedByDescending { it.createdAtMillis }
            state.copy(allCards = restored).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
        }
        settingsStorage.clearCardDeletionTombstones(listOf(card.targetTerm))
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
                emitMessage(str(R.string.toast_deck_entry_in_library, entry.card.targetTerm))
            }
            return
        }

        val today = CardJsonCodec.todayDateString()
        val now = System.currentTimeMillis()
        val stamped = entry.card.copy(
            id = UUID.randomUUID().toString(),
            createdDate = today,
            createdAtMillis = now,
            isMastered = false,
            isFavorite = markFavorite,
            updatedAtMillis = now,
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
                        ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                    }
                }
                if (didInsert) {
                    settingsStorage.clearCardDeletionTombstones(listOf(stamped.targetTerm))
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
                }
            }
            if (!didInsert) {
                emitMessage(str(R.string.toast_deck_entry_in_library, entry.card.targetTerm))
                return@launch
            }

            if (entry.origin == DeckOrigin.PREFETCH) {
                offlineRepository.removeCardFromPrefetchQueue(normalizedKey)
            }

            scheduleFolderAutoSync()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(
                refreshOfflineCounts = true,
                refreshQueueCount = true,
                refreshDeckCatalog = true,
            )

            emitMessage(
                str(
                    if (markFavorite) R.string.toast_deck_entry_added_fav else R.string.toast_deck_added_today,
                    stamped.targetTerm,
                ),
            )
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
            scheduleFolderAutoSync()
            emitMessage(
                str(R.string.toast_deck_entry_removed, str(entry.origin.labelRes()), entry.card.targetTerm),
            )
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
                    } ?: throw IllegalStateException(str(R.string.toast_export_write_failed))
                }
            }
            result.onSuccess {
                emitMessage(str(R.string.toast_export_success, cardsSnapshot.size))
            }.onFailure { error ->
                emitMessage(str(R.string.toast_export_failed, error.message ?: str(R.string.error_unknown)))
            }
        }
    }

    fun importBackupFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val incoming = withContext(Dispatchers.IO) {
                    val jsonText = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException(str(R.string.toast_import_read_failed))
                    val decoded = CardJsonCodec.decodeStoredCards(jsonText)
                    if (decoded.isEmpty()) {
                        throw IllegalArgumentException(str(R.string.toast_backup_import_no_cards))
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
                        ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                    }
                    settingsStorage.clearCardDeletionTombstones(incoming.map { it.targetTerm })
                    cardStorage.saveAllCards(committed.allCards)
                }
                summary
            }
            result.onSuccess { summary ->
                if (summary.addedCount > 0) {
                    scheduleFolderAutoSync()
                }
                DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
                emitMessage(
                    str(
                        R.string.toast_backup_import_summary,
                        summary.addedCount,
                        summary.skippedCount,
                        summary.totalAfterImport,
                    ),
                )
            }.onFailure { error ->
                emitMessage(
                    str(R.string.toast_import_failed, error.message ?: str(R.string.error_invalid_json)),
                )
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
                            todayActiveCardId = null,
                            todayActivePageFallback = 0,
                            pagerJumpVersion = prev.pagerJumpVersion + 1,
                            dailySummary = null,
                            dailySummaryFingerprint = "",
                        ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
                    }
                }
                if (addedCount > 0) {
                    settingsStorage.clearCardDeletionTombstones(sampleCards.map { it.targetTerm })
                    runCatching { cardStorage.saveAllCards(committed.allCards) }
                        .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
                }
            }
            if (addedCount == 0) {
                emitMessage(str(R.string.toast_sample_already_exists))
                return@launch
            }
            settingsStorage.markDemoDataSeeded()
            scheduleFolderAutoSync()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
            emitMessage(str(R.string.toast_sample_loaded_detail, addedCount, todayCount, totalAfter))
        }
    }

    fun clearAllCards() {
        viewModelScope.launch {
            val clearedTerms = _uiState.value.allCards.map { it.targetTerm }
            val now = System.currentTimeMillis()
            cardPersistMutex.withLock {
                updateStateAndGet { state ->
                    state.copy(
                        allCards = emptyList(),
                        reviewingHistoryCardId = null,
                        pagerTargetCardId = null,
                        todayActiveCardId = null,
                        todayActivePageFallback = 0,
                        favoriteReviewCardIds = emptyList(),
                        favoriteReviewInitialIndex = 0,
                        historyDueReviewCardIds = emptyList(),
                        historyDueReviewInitialIndex = 0,
                        quizSelections = emptyMap(),
                        isGeneratorExpanded = false,
                        dailySummary = null,
                        dailySummaryError = null,
                        dailySummaryFingerprint = "",
                    ).withComputedWeeklyStats(resolvedAppLanguage(state.appLanguage))
                }
                if (clearedTerms.isNotEmpty()) {
                    val existingTombstones = LocalFolderSyncCodec.pruneExpiredTombstones(
                        settingsStorage.loadDeletedCardTombstones(),
                        now,
                    ).toMutableMap()
                    clearedTerms.forEach { term ->
                        val key = CardJsonCodec.normalizeTermKey(term)
                        if (key.isNotEmpty()) {
                            existingTombstones[key] = maxOf(existingTombstones[key] ?: 0L, now)
                        }
                    }
                    settingsStorage.saveDeletedCardTombstones(existingTombstones)
                }
                runCatching { cardStorage.saveAllCards(emptyList()) }
                    .onFailure { emitMessage(str(R.string.error_local_clear_failed, it.message.orEmpty())) }
            }
            scheduleFolderAutoSync()
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
            refreshOfflineMetricsAndCatalog(refreshOfflineCounts = true)
            emitMessage(str(R.string.toast_all_cards_cleared))
        }
    }

    fun openDailySummary() {
        val state = _uiState.value
        val todayCards = state.todayCards
        if (todayCards.isEmpty()) {
            emitMessage(str(R.string.toast_summary_need_cards))
            return
        }

        val currentFingerprint = StudyCardOperations.buildSummaryFingerprint(todayCards)
        val hasFreshCache = state.dailySummary != null && state.dailySummaryFingerprint == currentFingerprint

        updateState {
            it.copy(
                isSummaryDialogVisible = true,
                dailySummaryError = when {
                    hasFreshCache -> null
                    !state.isOnline -> str(R.string.toast_summary_offline)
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

        val usedModel = state.modelName
        val lang = resolvedAppLanguage(state.appLanguage)
        viewModelScope.launch {
            val result = geminiApiClient.generateDailySummary(
                apiKey = state.apiKey,
                modelName = usedModel,
                todayCards = todayCards,
                language = lang,
            )
            result.onSuccess { summary ->
                val quotaSnapshot = recordAiRequestSuccess(usedModel)
                updateState {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummary = summary,
                        dailySummaryError = null,
                        dailySummaryFingerprint = fingerprint,
                    )
                }
                emitLowQuotaWarningIfNeeded(quotaSnapshot)
            }.onFailure { error ->
                recordAiRequestFailureIfRateLimited(usedModel, error)
                updateState {
                    it.copy(
                        isGeneratingSummary = false,
                        dailySummaryError = error.message ?: str(R.string.toast_summary_failed_generic),
                    )
                }
                if (error is GeminiRateLimitException) {
                    emitMessage(error.message ?: str(R.string.toast_summary_rate_limit))
                }
            }
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        val state = _uiState.value
        settingsStorage.saveReminderEnabled(enabled)
        updateState { it.copy(reminderEnabled = enabled) }
        scheduleFolderAutoSync()

        if (enabled) {
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = state.reminderHour,
                minute = state.reminderMinute,
            )
            val timeText = DailyReminderScheduler.formatTime(state.reminderHour, state.reminderMinute)
            emitMessage(str(R.string.toast_reminder_enabled, timeText))
        } else {
            DailyReminderScheduler.cancelDailyReminder(getApplication())
            emitMessage(str(R.string.toast_reminder_disabled))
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
        scheduleFolderAutoSync()

        val timeText = DailyReminderScheduler.formatTime(safeHour, safeMinute)
        val wasEnabled = _uiState.value.reminderEnabled
        val canNotify = ReminderNotificationHelper.hasNotificationPermission(getApplication())
        if (wasEnabled) {
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = safeHour,
                minute = safeMinute,
            )
            emitMessage(str(R.string.toast_reminder_time_updated, timeText))
        } else if (canNotify) {
            settingsStorage.saveReminderEnabled(true)
            updateState { it.copy(reminderEnabled = true) }
            scheduleFolderAutoSync()
            DailyReminderScheduler.scheduleDailyReminder(
                context = getApplication(),
                hour = safeHour,
                minute = safeMinute,
            )
            emitMessage(str(R.string.toast_reminder_enabled, timeText))
        } else {
            emitMessage(str(R.string.toast_reminder_time_saved_inactive, timeText))
        }
    }

    fun setReminderSkipWhenCompleted(enabled: Boolean) {
        settingsStorage.saveReminderSkipWhenCompleted(enabled)
        updateState { it.copy(reminderSkipWhenCompleted = enabled) }
        scheduleFolderAutoSync()
        emitMessage(
            str(
                if (enabled) R.string.toast_reminder_smart_skip_enabled
                else R.string.toast_reminder_smart_skip_disabled,
            ),
        )
    }

    fun sendTestReminderNotification() {
        val state = _uiState.value
        val sent = ReminderNotificationHelper.showReminderNotification(
            context = getApplication(),
            isTest = true,
            cards = state.allCards,
            skipWhenCompletedOverride = state.reminderSkipWhenCompleted,
        )
        if (sent) {
            emitMessage(str(R.string.toast_reminder_test_sent))
        } else {
            emitMessage(str(R.string.toast_reminder_permission_denied))
        }
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    /**
     * 当应用从后台切回前台时检查本地日期与 Google 太平洋时间配额日是否跨日，
     * 若本地日期变化则刷新今日列表、7 日趋势统计并重置过期小结；
     * 若太平洋时间跨日则自动归零当日 AI 已用次数与 429 标记。
     */
    fun refreshTodayDateIfNeeded(
        currentDateOverride: String? = null,
        currentPtDateOverride: String? = null,
    ) {
        val currentDate = currentDateOverride ?: CardJsonCodec.todayDateString()
        val currentPtDate = currentPtDateOverride ?: AiQuotaTracker.currentPacificDateString()
        val state = _uiState.value
        val localDateChanged = state.todayDate != currentDate
        val ptDateChanged = state.quotaDatePt != currentPtDate || state.aiQuotaLedger.quotaDatePt != currentPtDate
        if (!localDateChanged && !ptDateChanged) return

        val nextLedger = if (ptDateChanged) {
            state.aiQuotaLedger.normalizedForDate(currentPtDate).also {
                settingsStorage.saveQuotaLedger(it)
            }
        } else {
            state.aiQuotaLedger
        }

        updateState { prev ->
            if (localDateChanged) {
                prev.copy(
                    todayDate = currentDate,
                    quotaDatePt = currentPtDate,
                    aiQuotaLedger = nextLedger,
                    isGeneratorExpanded = false,
                    pagerTargetCardId = null,
                    todayActiveCardId = null,
                    todayActivePageFallback = 0,
                    dailySummary = null,
                    dailySummaryError = null,
                    dailySummaryFingerprint = "",
                ).withComputedWeeklyStats(resolvedAppLanguage(prev.appLanguage))
            } else {
                prev.copy(
                    quotaDatePt = currentPtDate,
                    aiQuotaLedger = nextLedger,
                )
            }
        }
        if (localDateChanged) {
            DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
        }
    }

    internal fun recordAiRequestSuccess(
        modelId: String,
        ptDateOverride: String? = null,
    ): AiModelQuotaSnapshot {
        val ptDate = ptDateOverride ?: AiQuotaTracker.currentPacificDateString()
        val nextLedger = _uiState.value.aiQuotaLedger.recordSuccess(
            rawModelId = modelId,
            currentPtDate = ptDate,
        )
        settingsStorage.saveQuotaLedger(nextLedger)
        updateState {
            it.copy(
                aiQuotaLedger = nextLedger,
                quotaDatePt = ptDate,
            )
        }
        return nextLedger.snapshotFor(modelId, ptDate)
    }

    internal fun recordAiRequestFailureIfRateLimited(
        modelId: String,
        error: Throwable,
        ptDateOverride: String? = null,
    ): AiModelQuotaSnapshot? {
        val isRateLimited = error is GeminiRateLimitException ||
            error.message?.contains("429") == true
        if (!isRateLimited) return null
        val ptDate = ptDateOverride ?: AiQuotaTracker.currentPacificDateString()
        val nextLedger = _uiState.value.aiQuotaLedger.recordRateLimitHit(
            rawModelId = modelId,
            currentPtDate = ptDate,
        )
        settingsStorage.saveQuotaLedger(nextLedger)
        updateState {
            it.copy(
                aiQuotaLedger = nextLedger,
                quotaDatePt = ptDate,
            )
        }
        return nextLedger.snapshotFor(modelId, ptDate)
    }

    private fun formatSuccessWithQuotaHint(
        baseSuccessMsg: String,
        snapshot: AiModelQuotaSnapshot,
    ): String {
        val shortModel = GeminiModelOptions.shortDisplayName(snapshot.modelId)
        return when (snapshot.statusLevel) {
            AiQuotaStatusLevel.EXHAUSTED ->
                str(R.string.toast_quota_exhausted_inline, baseSuccessMsg, shortModel, snapshot.dailyLimit)
            AiQuotaStatusLevel.LOW ->
                str(
                    R.string.toast_quota_low_inline,
                    baseSuccessMsg,
                    shortModel,
                    snapshot.remainingToday,
                    snapshot.dailyLimit,
                )
            AiQuotaStatusLevel.HEALTHY -> baseSuccessMsg
        }
    }

    private fun emitLowQuotaWarningIfNeeded(snapshot: AiModelQuotaSnapshot) {
        val shortModel = GeminiModelOptions.shortDisplayName(snapshot.modelId)
        when (snapshot.statusLevel) {
            AiQuotaStatusLevel.EXHAUSTED ->
                emitMessage(str(R.string.toast_quota_exhausted_standalone, shortModel, snapshot.dailyLimit))
            AiQuotaStatusLevel.LOW ->
                emitMessage(
                    str(R.string.toast_quota_low_standalone, shortModel, snapshot.remainingToday, snapshot.dailyLimit),
                )
            AiQuotaStatusLevel.HEALTHY -> Unit
        }
    }

    fun bindSyncFolder(treeUri: Uri) {
        val previousUri = _uiState.value.folderSyncTreeUri
        val takeResult = folderSyncStorage.takeFolderPermission(treeUri)
        takeResult.onSuccess { displayName ->
            val uriString = treeUri.toString()
            if (previousUri.isNotBlank() && previousUri != uriString) {
                runCatching { folderSyncStorage.releaseFolderPermission(Uri.parse(previousUri)) }
            }
            settingsStorage.saveFolderSyncBinding(uriString, displayName)
            updateState {
                it.copy(
                    folderSyncTreeUri = uriString,
                    folderSyncDisplayName = displayName,
                    folderSyncStatus = FolderSyncStatus.IDLE,
                    folderSyncErrorMessage = null,
                )
            }
            viewModelScope.launch {
                syncWithBoundFolder(isManual = true, isInitialBind = true)
            }
        }.onFailure {
            emitMessage(str(R.string.toast_folder_sync_bind_failed))
        }
    }

    fun unbindSyncFolder() {
        folderAutoSyncJob?.cancel()
        val prevUri = _uiState.value.folderSyncTreeUri
        if (prevUri.isNotBlank()) {
            runCatching { folderSyncStorage.releaseFolderPermission(Uri.parse(prevUri)) }
        }
        settingsStorage.clearFolderSyncBinding()
        updateState {
            it.copy(
                folderSyncTreeUri = "",
                folderSyncDisplayName = "",
                folderSyncStatus = FolderSyncStatus.UNBOUND,
                folderSyncLastSyncedAtMillis = 0L,
                folderSyncErrorMessage = null,
            )
        }
        emitMessage(str(R.string.toast_folder_sync_unbound))
    }

    fun setFolderAutoSyncEnabled(enabled: Boolean) {
        settingsStorage.saveFolderSyncAutoEnabled(enabled)
        updateState { it.copy(folderSyncAutoEnabled = enabled) }
        if (enabled && _uiState.value.isFolderSyncBound) {
            scheduleFolderAutoSync(delayMs = 500L)
            emitMessage(str(R.string.toast_folder_sync_auto_enabled))
        } else {
            folderAutoSyncJob?.cancel()
            emitMessage(str(R.string.toast_folder_sync_auto_disabled))
        }
    }

    fun syncFolderNow() {
        if (!_uiState.value.isFolderSyncBound) return
        viewModelScope.launch {
            syncWithBoundFolder(isManual = true, isInitialBind = false)
        }
    }

    /**
     * 切回前台时低开销检测同步目录中是否出现外部更新（例如 DriveSync / FolderSync 拉取了其他设备备份）。
     */
    fun checkFolderSyncOnResume() {
        val state = _uiState.value
        if (state.isLoadingInitial || !state.isFolderSyncBound || !state.folderSyncAutoEnabled) return
        if (state.folderSyncStatus == FolderSyncStatus.SYNCING) return
        val now = System.currentTimeMillis()
        if (now - lastResumeSyncCheckMillis < RESUME_SYNC_COOLDOWN_MS) return
        lastResumeSyncCheckMillis = now

        val treeUri = runCatching { Uri.parse(state.folderSyncTreeUri) }.getOrNull() ?: return
        viewModelScope.launch {
            val peekResult = folderSyncStorage.peekLatestModifiedMillis(treeUri)
            peekResult.onSuccess { remoteMod ->
                val lastKnownMod = settingsStorage.loadFolderSyncLastRemoteModifiedMillis()
                if (remoteMod == null || remoteMod != lastKnownMod) {
                    syncWithBoundFolder(isManual = false, isInitialBind = false)
                }
            }.onFailure { err ->
                if (err is SecurityException) {
                    updateState {
                        it.copy(
                            folderSyncStatus = FolderSyncStatus.PERMISSION_LOST,
                            folderSyncErrorMessage = null,
                        )
                    }
                }
            }
        }
    }

    private fun scheduleFolderAutoSync(delayMs: Long = AUTO_SYNC_DEBOUNCE_MS) {
        val state = _uiState.value
        if (state.isLoadingInitial || !state.isFolderSyncBound || !state.folderSyncAutoEnabled) return
        folderAutoSyncJob?.cancel()
        folderAutoSyncJob = viewModelScope.launch {
            delay(delayMs)
            syncWithBoundFolder(isManual = false, isInitialBind = false)
        }
    }

    private suspend fun syncWithBoundFolder(
        isManual: Boolean,
        isInitialBind: Boolean,
    ) {
        val initialState = _uiState.value
        val uriStr = initialState.folderSyncTreeUri
        if (uriStr.isBlank()) return
        val treeUri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return

        folderSyncMutex.withLock {
            if (_uiState.value.folderSyncTreeUri != uriStr) return@withLock

            updateState {
                it.copy(
                    folderSyncStatus = FolderSyncStatus.SYNCING,
                    folderSyncErrorMessage = null,
                )
            }

            when (val readResult = folderSyncStorage.readLatestSnapshot(treeUri)) {
                FolderReadResult.PermissionLost -> {
                    updateState {
                        it.copy(
                            folderSyncStatus = FolderSyncStatus.PERMISSION_LOST,
                            folderSyncErrorMessage = null,
                        )
                    }
                    if (isManual || isInitialBind) {
                        emitMessage(str(R.string.toast_folder_sync_permission_lost))
                    }
                    return@withLock
                }

                is FolderReadResult.Corrupt -> {
                    updateState {
                        it.copy(
                            folderSyncStatus = FolderSyncStatus.ERROR,
                            folderSyncErrorMessage = readResult.reason,
                        )
                    }
                    if (isManual || isInitialBind) {
                        emitMessage(str(R.string.toast_folder_sync_corrupt))
                    }
                    return@withLock
                }

                FolderReadResult.NotFound -> {
                    val now = System.currentTimeMillis()
                    val localSnapshot = buildLocalSyncSnapshot(nowMillis = now)
                    val encoded = LocalFolderSyncCodec.encodeSnapshot(localSnapshot)
                    val writeResult = folderSyncStorage.writeSnapshotWithBackup(treeUri, encoded)
                    writeResult.onSuccess { remoteModMillis ->
                        settingsStorage.saveFolderSyncTimestamps(
                            syncedAtMillis = now,
                            remoteLastModifiedMillis = remoteModMillis,
                        )
                        updateState {
                            it.copy(
                                folderSyncStatus = FolderSyncStatus.SYNCED,
                                folderSyncLastSyncedAtMillis = now,
                                folderSyncErrorMessage = null,
                            )
                        }
                        if (isInitialBind) {
                            emitMessage(
                                str(
                                    R.string.toast_folder_sync_bound_initial,
                                    _uiState.value.folderSyncDisplayName.ifBlank { "IT_JP_Cards" },
                                    localSnapshot.cards.size,
                                ),
                            )
                        } else if (isManual) {
                            emitMessage(str(R.string.toast_folder_sync_up_to_date, localSnapshot.cards.size))
                        }
                    }.onFailure { err ->
                        val lost = err is SecurityException
                        updateState {
                            it.copy(
                                folderSyncStatus = if (lost) FolderSyncStatus.PERMISSION_LOST else FolderSyncStatus.ERROR,
                                folderSyncErrorMessage = if (lost) null else err.message,
                            )
                        }
                        if (isManual || isInitialBind) {
                            emitMessage(
                                if (lost) {
                                    str(R.string.toast_folder_sync_permission_lost)
                                } else {
                                    str(R.string.toast_folder_sync_failed, err.message ?: str(R.string.error_unknown))
                                },
                            )
                        }
                    }
                    return@withLock
                }

                is FolderReadResult.Loaded -> {
                    val now = System.currentTimeMillis()
                    var mergeResult: com.example.data.FolderSyncMergeResult
                    cardPersistMutex.withLock {
                        val localSnapshot = buildLocalSyncSnapshot(nowMillis = now)
                        mergeResult = LocalFolderSyncCodec.mergeSnapshots(
                            local = localSnapshot,
                            remote = readResult.snapshot,
                            nowMillis = now,
                        )
                        val merged = mergeResult.mergedSnapshot

                        if (mergeResult.localCardsChanged) {
                            cardStorage.saveAllCards(merged.cards)
                        }
                        if (mergeResult.localCustomDeckChanged) {
                            offlineRepository.replaceCustomOfflineDeck(merged.customOfflineDeck)
                        }
                        if (mergeResult.localPrefetchQueueChanged) {
                            offlineRepository.savePrefetchQueue(merged.prefetchQueue)
                        }
                        if (mergeResult.localTombstonesChanged) {
                            settingsStorage.saveDeletedCardTombstones(merged.deletedCardTombstones)
                        }

                        var updatedQuotaLedger = _uiState.value.aiQuotaLedger
                        if (mergeResult.localSettingsChanged) {
                            settingsStorage.applySyncedSettings(
                                synced = merged.settings,
                                updatedAtMillis = merged.settingsUpdatedAtMillis,
                            )
                            val ptDate = AiQuotaTracker.currentPacificDateString()
                            if (merged.settings.customDailyQuotaLimits != updatedQuotaLedger.customDailyLimits) {
                                updatedQuotaLedger = updatedQuotaLedger
                                    .normalizedForDate(ptDate)
                                    .copy(customDailyLimits = merged.settings.customDailyQuotaLimits)
                                settingsStorage.saveQuotaLedger(updatedQuotaLedger)
                            }
                            if (merged.settings.reminderEnabled) {
                                if (ReminderNotificationHelper.hasNotificationPermission(getApplication())) {
                                    DailyReminderScheduler.scheduleDailyReminder(
                                        context = getApplication(),
                                        hour = merged.settings.reminderHour,
                                        minute = merged.settings.reminderMinute,
                                    )
                                }
                            } else {
                                DailyReminderScheduler.cancelDailyReminder(getApplication())
                            }
                        }

                        if (mergeResult.anyLocalChange) {
                            val today = CardJsonCodec.todayDateString()
                            val nextLang = if (mergeResult.localSettingsChanged) {
                                merged.settings.appLanguage
                            } else {
                                _uiState.value.appLanguage
                            }
                            val resolvedLang = resolvedAppLanguage(nextLang)
                            updateState { prev ->
                                val base = if (mergeResult.localSettingsChanged) {
                                    val s = merged.settings
                                    val profile = GeminiModelOptions.resolveBatchProfile(
                                        s.modelName,
                                        prev.liveAvailableModels,
                                    )
                                    prev.copy(
                                        modelName = s.modelName,
                                        dailyBatchCount = GeminiModelOptions.normalizeBatchCount(s.dailyBatchCount, profile),
                                        selectedScenario = s.selectedScenario,
                                        showKana = s.showKana,
                                        isRecallMaskEnabled = s.isRecallMaskEnabled,
                                        appLanguage = s.appLanguage,
                                        themeMode = s.themeMode,
                                        fontScale = s.fontScale,
                                        ttsSpeechSpeed = s.ttsSpeechSpeed,
                                        ttsPlaybackMode = s.ttsPlaybackMode,
                                        geminiTtsVoice = s.geminiTtsVoice,
                                        reminderEnabled = s.reminderEnabled,
                                        reminderHour = s.reminderHour,
                                        reminderMinute = s.reminderMinute,
                                        reminderSkipWhenCompleted = s.reminderSkipWhenCompleted,
                                        aiQuotaLedger = updatedQuotaLedger,
                                    )
                                } else {
                                    prev
                                }
                                base.copy(
                                    todayDate = today,
                                    allCards = if (mergeResult.localCardsChanged) merged.cards else prev.allCards,
                                    totalCustomDeckCount = merged.customOfflineDeck.size,
                                    prefetchQueueCount = merged.prefetchQueue.size,
                                    dailySummary = if (mergeResult.localCardsChanged) null else prev.dailySummary,
                                    dailySummaryFingerprint = if (mergeResult.localCardsChanged) "" else prev.dailySummaryFingerprint,
                                ).withComputedWeeklyStats(resolvedLang)
                            }
                        }
                    }

                    if (mergeResult.anyLocalChange) {
                        if (mergeResult.localSettingsChanged) {
                            AppThemeManager.syncSystemNightMode(
                                getApplication(),
                                mergeResult.mergedSnapshot.settings.themeMode,
                            )
                            ReminderNotificationHelper.ensureChannel(getApplication())
                        }
                        DailyStudyWidgetProvider.requestWidgetUpdate(getApplication())
                        refreshOfflineMetricsAndCatalog(
                            refreshOfflineCounts = mergeResult.localCardsChanged || mergeResult.localCustomDeckChanged,
                            refreshQueueCount = mergeResult.localPrefetchQueueChanged,
                        )
                    }

                    val shouldWriteRemote = mergeResult.remoteNeedsWrite || readResult.recoveredFromBackup
                    if (shouldWriteRemote) {
                        val encoded = LocalFolderSyncCodec.encodeSnapshot(mergeResult.mergedSnapshot)
                        val writeResult = folderSyncStorage.writeSnapshotWithBackup(treeUri, encoded)
                        writeResult.onSuccess { remoteModMillis ->
                            settingsStorage.saveFolderSyncTimestamps(
                                syncedAtMillis = now,
                                remoteLastModifiedMillis = remoteModMillis,
                            )
                            updateState {
                                it.copy(
                                    folderSyncStatus = FolderSyncStatus.SYNCED,
                                    folderSyncLastSyncedAtMillis = now,
                                    folderSyncErrorMessage = null,
                                )
                            }
                            emitPostMergeFeedback(
                                mergeResult = mergeResult,
                                recoveredFromBackup = readResult.recoveredFromBackup,
                                isManual = isManual,
                                isInitialBind = isInitialBind,
                            )
                        }.onFailure { err ->
                            val lost = err is SecurityException
                            updateState {
                                it.copy(
                                    folderSyncStatus = if (lost) FolderSyncStatus.PERMISSION_LOST else FolderSyncStatus.ERROR,
                                    folderSyncErrorMessage = if (lost) null else err.message,
                                )
                            }
                            if (isManual || isInitialBind) {
                                emitMessage(
                                    if (lost) {
                                        str(R.string.toast_folder_sync_permission_lost)
                                    } else {
                                        str(R.string.toast_folder_sync_failed, err.message ?: str(R.string.error_unknown))
                                    },
                                )
                            }
                        }
                    } else {
                        settingsStorage.saveFolderSyncTimestamps(
                            syncedAtMillis = now,
                            remoteLastModifiedMillis = readResult.lastModifiedMillis,
                        )
                        updateState {
                            it.copy(
                                folderSyncStatus = FolderSyncStatus.SYNCED,
                                folderSyncLastSyncedAtMillis = now,
                                folderSyncErrorMessage = null,
                            )
                        }
                        emitPostMergeFeedback(
                            mergeResult = mergeResult,
                            recoveredFromBackup = readResult.recoveredFromBackup,
                            isManual = isManual,
                            isInitialBind = isInitialBind,
                        )
                    }
                }
            }
        }
    }

    private fun emitPostMergeFeedback(
        mergeResult: com.example.data.FolderSyncMergeResult,
        recoveredFromBackup: Boolean,
        isManual: Boolean,
        isInitialBind: Boolean,
    ) {
        if (recoveredFromBackup) {
            emitMessage(str(R.string.toast_folder_sync_recovered_prev))
            return
        }
        val hasVisiblePull = mergeResult.addedCardsCount > 0 ||
            mergeResult.updatedCardsCount > 0 ||
            mergeResult.settingsRestored
        if (hasVisiblePull) {
            val settingsSuffix = if (mergeResult.settingsRestored) {
                str(R.string.toast_folder_sync_settings_restored_suffix)
            } else {
                ""
            }
            emitMessage(
                str(
                    R.string.toast_folder_sync_merged_changes,
                    mergeResult.addedCardsCount,
                    mergeResult.updatedCardsCount,
                    settingsSuffix,
                ),
            )
        } else if (isInitialBind) {
            emitMessage(
                str(
                    R.string.toast_folder_sync_bound_initial,
                    _uiState.value.folderSyncDisplayName.ifBlank { "IT_JP_Cards" },
                    mergeResult.mergedSnapshot.cards.size,
                ),
            )
        } else if (isManual) {
            emitMessage(str(R.string.toast_folder_sync_up_to_date, mergeResult.mergedSnapshot.cards.size))
        }
    }

    private suspend fun buildLocalSyncSnapshot(nowMillis: Long): FolderSyncSnapshot {
        val state = _uiState.value
        val customDeck = offlineRepository.loadCustomOfflineDeck()
        val prefetchQueue = offlineRepository.loadPrefetchQueue()
        val tombstones = LocalFolderSyncCodec.pruneExpiredTombstones(
            settingsStorage.loadDeletedCardTombstones(),
            nowMillis,
        )
        val settingsUpdatedAt = settingsStorage.loadSettingsUpdatedAtMillis()
        return FolderSyncSnapshot(
            schemaVersion = LocalFolderSyncCodec.SCHEMA_VERSION,
            syncedAtMillis = nowMillis,
            settingsUpdatedAtMillis = settingsUpdatedAt,
            settings = SyncableSettings(
                modelName = state.modelName,
                dailyBatchCount = state.dailyBatchCount,
                selectedScenario = state.selectedScenario,
                showKana = state.showKana,
                isRecallMaskEnabled = state.isRecallMaskEnabled,
                appLanguage = state.appLanguage,
                themeMode = state.themeMode,
                fontScale = state.fontScale,
                ttsSpeechSpeed = state.ttsSpeechSpeed,
                ttsPlaybackMode = state.ttsPlaybackMode,
                geminiTtsVoice = state.geminiTtsVoice,
                reminderEnabled = state.reminderEnabled,
                reminderHour = state.reminderHour,
                reminderMinute = state.reminderMinute,
                reminderSkipWhenCompleted = state.reminderSkipWhenCompleted,
                customDailyQuotaLimits = state.aiQuotaLedger.customDailyLimits,
            ),
            cards = state.allCards,
            deletedCardTombstones = tombstones,
            customOfflineDeck = customDeck,
            prefetchQueue = prefetchQueue,
        )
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
                    .onFailure { emitMessage(str(R.string.error_local_save_failed, it.message.orEmpty())) }
            }
            scheduleFolderAutoSync()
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

    fun updateCommuteAutoPlayConfig(
        pendingOnly: Boolean = _uiState.value.commuteAutoPlayConfig.pendingOnly,
        repeatPerCard: Int = _uiState.value.commuteAutoPlayConfig.repeatPerCard,
        loopDeck: Boolean = _uiState.value.commuteAutoPlayConfig.loopDeck,
    ) {
        val safeRepeat = repeatPerCard.coerceIn(1, 2)
        val next = CommuteAutoPlayConfig(
            pendingOnly = pendingOnly,
            repeatPerCard = safeRepeat,
            loopDeck = loopDeck,
        )
        settingsStorage.saveCommuteAutoPlayConfig(
            pendingOnly = next.pendingOnly,
            repeatPerCard = next.safeRepeatPerCard,
            loopDeck = next.loopDeck,
        )
        updateState { it.copy(commuteAutoPlayConfig = next) }
    }

    /**
     * 原地微调已入库闪卡的字段内容（分类、读音、中文释义、例句/假名/译文、剖析以及可选的新微测验），
     * 刷新 `updatedAtMillis` 并经由 `cardPersistMutex` 串行落盘、同步文件夹与小组件。
     */
    fun updateCardContent(
        cardId: String,
        category: String,
        kanaReading: String,
        meaningCn: String,
        exampleSentence: String,
        exampleKana: String,
        exampleTranslation: String,
        logicBreakdown: String,
        updatedQuiz: CardQuiz? = null,
    ) {
        val cleanMeaning = meaningCn.trim()
        if (cleanMeaning.isEmpty()) {
            emitMessage(str(R.string.toast_card_edit_meaning_required))
            return
        }
        val cleanCategory = category.trim().ifBlank { "IT現場" }
        val cleanKana = kanaReading.trim()
        val cleanExample = exampleSentence.trim()
        val cleanExampleKana = exampleKana.trim()
        val cleanExampleTrans = exampleTranslation.trim()
        val cleanLogic = logicBreakdown.trim()
        val now = System.currentTimeMillis()
        val resolvedLang = resolvedAppLanguage()

        var didUpdate = false
        updateState { state ->
            val updatedList = state.allCards.map { card ->
                if (card.id == cardId) {
                    didUpdate = true
                    card.copy(
                        category = cleanCategory,
                        kanaReading = cleanKana,
                        meaningCn = cleanMeaning,
                        exampleSentence = cleanExample,
                        exampleKana = cleanExampleKana,
                        exampleTranslation = cleanExampleTrans,
                        logicBreakdown = cleanLogic,
                        quiz = updatedQuiz ?: card.quiz,
                        updatedAtMillis = now,
                    )
                } else {
                    card
                }
            }
            if (!didUpdate) {
                state
            } else {
                state.copy(
                    allCards = updatedList,
                    quizSelections = if (updatedQuiz != null) state.quizSelections - cardId else state.quizSelections,
                    dailySummaryFingerprint = "",
                ).withComputedWeeklyStats(resolvedLang)
            }
        }
        if (didUpdate) {
            persistCurrentCards(refreshOfflineCounts = false)
            emitMessage(str(R.string.toast_card_edit_saved))
        }
    }

    /**
     * 调用用户自带 Gemini API Key 为单张闪卡重生成例句、假名注音、翻译、剖析及配套微测验。
     * 返回草稿交由编辑弹窗预览确认后再保存，不强行覆盖未保存的编辑内容。
     */
    fun regenerateCardExampleWithAi(
        cardId: String,
        focusHint: String = "",
        onResult: (Result<RegeneratedCardContent>) -> Unit,
    ) {
        val state = _uiState.value
        if (state.isRegeneratingCardExample) return
        val card = state.allCards.firstOrNull { it.id == cardId }
        if (card == null) {
            onResult(Result.failure(IllegalStateException(str(R.string.error_unknown))))
            return
        }
        if (!state.isOnline) {
            val msg = str(R.string.toast_card_edit_ai_offline)
            emitMessage(msg)
            onResult(Result.failure(IllegalStateException(msg)))
            return
        }
        if (state.apiKey.isBlank()) {
            val msg = str(R.string.toast_card_edit_ai_need_key)
            emitMessage(msg)
            onResult(Result.failure(IllegalStateException(msg)))
            return
        }

        val usedModel = state.modelName
        val resolvedLang = resolvedAppLanguage(state.appLanguage)
        updateState { it.copy(isRegeneratingCardExample = true) }

        viewModelScope.launch {
            val result = geminiApiClient.regenerateCardExampleAndBreakdown(
                apiKey = state.apiKey,
                modelName = usedModel,
                card = card,
                focusHint = focusHint,
                language = resolvedLang,
            )
            result.onSuccess {
                recordAiRequestSuccess(usedModel)
                updateState { it.copy(isRegeneratingCardExample = false) }
                emitMessage(str(R.string.toast_card_edit_ai_regenerated))
            }.onFailure { err ->
                recordAiRequestFailureIfRateLimited(usedModel, err)
                updateState { it.copy(isRegeneratingCardExample = false) }
                emitMessage(err.message ?: str(R.string.toast_card_edit_ai_failed))
            }
            onResult(result)
        }
    }

    /**
     * 刷新 5 个后增 N2-N1 专题包的离线真人语音覆盖率（内置 m4a + 本地 Gemini 永久 WAV 缓存）。
     */
    fun refreshTopicAudioPackCoverage(ttsManager: JapaneseTtsManager) {
        viewModelScope.launch {
            updateState { it.copy(isLoadingTopicAudioPacks = true) }
            val packs = offlineRepository.loadExpansionTopicPacks()
            val summaries = packs.map { pack ->
                val counts = ttsManager.computeTopicPackAudioCoverage(pack.cards)
                TopicAudioPackSummary(
                    packId = pack.packId,
                    assetFileName = pack.assetFileName,
                    cardCount = pack.cards.size,
                    totalClips = counts.totalClips,
                    bundledClips = counts.bundledClips,
                    cachedGeminiClips = counts.cachedGeminiClips,
                )
            }
            updateState {
                it.copy(
                    topicAudioPacks = summaries,
                    isLoadingTopicAudioPacks = false,
                )
            }
        }
    }

    /**
     * 方案 B：按需为指定专题包中尚未覆盖的词条与例句批量预缓 Gemini 真人语音（仅缓存 WAV，不缓存免费 MP3）。
     */
    fun startTopicPackAudioPrecache(
        packId: String,
        ttsManager: JapaneseTtsManager,
    ) {
        if (_uiState.value.audioPackPrecache != null) return
        val state = _uiState.value
        if (!state.isOnline) {
            emitMessage(str(R.string.toast_precache_offline))
            return
        }
        val apiKey = state.apiKey.trim()
        if (apiKey.isEmpty()) {
            emitMessage(str(R.string.toast_precache_need_api_key))
            return
        }
        val voice = state.geminiTtsVoice

        topicPrecacheJob?.cancel()
        topicPrecacheJob = viewModelScope.launch {
            val packs = offlineRepository.loadExpansionTopicPacks()
            val targetPack = packs.firstOrNull { it.packId == packId }
            if (targetPack == null) {
                updateState { it.copy(audioPackPrecache = null) }
                return@launch
            }

            // 构造按词条顺序去重后的 (原始文本, 展示词条名) 队列
            val clipQueue = LinkedHashMap<String, String>(targetPack.cards.size * 2)
            for (card in targetPack.cards) {
                val term = card.targetTerm.trim()
                if (term.isNotEmpty() && !clipQueue.containsKey(term)) {
                    clipQueue[term] = term
                }
                val example = card.exampleSentence.trim()
                if (example.isNotEmpty() && !clipQueue.containsKey(example)) {
                    clipQueue[example] = term.ifEmpty { example.take(18) }
                }
            }

            val totalClips = clipQueue.size
            if (totalClips == 0) {
                updateState { it.copy(audioPackPrecache = null) }
                return@launch
            }

            var completed = 0
            var newlyCached = 0
            var skipped = 0
            var stopReasonMessage: String? = null
            var consecutiveFailures = 0

            updateState {
                it.copy(
                    audioPackPrecache = AudioPackPrecacheProgress(
                        packId = packId,
                        completedClips = 0,
                        totalClips = totalClips,
                        newlyCachedClips = 0,
                        skippedAlreadyCovered = 0,
                        currentTerm = clipQueue.values.firstOrNull().orEmpty(),
                    ),
                )
            }

            try {
                for ((rawText, displayTerm) in clipQueue) {
                    if (!_uiState.value.isOnline) {
                        stopReasonMessage = str(R.string.toast_precache_paused_offline, newlyCached)
                        break
                    }
                    updateState { prev ->
                        prev.copy(
                            audioPackPrecache = prev.audioPackPrecache?.copy(
                                completedClips = completed,
                                newlyCachedClips = newlyCached,
                                skippedAlreadyCovered = skipped,
                                currentTerm = displayTerm,
                            ),
                        )
                    }

                    val result = ttsManager.precacheClipWithGemini(
                        rawText = rawText,
                        apiKey = apiKey,
                        voice = voice,
                    )
                    if (result.isSuccess) {
                        consecutiveFailures = 0
                        val downloadedNew = result.getOrDefault(false)
                        if (downloadedNew) {
                            newlyCached++
                        } else {
                            skipped++
                        }
                        completed++
                        // 仅在实际发起网络合成后做礼貌节流，跳过已命中音频时全速扫描
                        if (downloadedNew) {
                            delay(TOPIC_PRECACHE_POLITE_DELAY_MS)
                        }
                    } else {
                        val err = result.exceptionOrNull()
                        if (err is GeminiRateLimitException) {
                            stopReasonMessage = str(R.string.toast_precache_paused_rate_limit, newlyCached)
                            break
                        }
                        consecutiveFailures++
                        completed++
                        if (consecutiveFailures >= TOPIC_PRECACHE_MAX_CONSECUTIVE_ERRORS) {
                            stopReasonMessage = str(R.string.toast_precache_paused_error, newlyCached)
                            break
                        }
                        delay(TOPIC_PRECACHE_POLITE_DELAY_MS)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                emitMessage(str(R.string.toast_precache_cancelled, newlyCached))
                throw e
            } finally {
                updateState { it.copy(audioPackPrecache = null) }
                refreshTopicAudioPackCoverage(ttsManager)
            }

            val finalMsg = stopReasonMessage ?: if (newlyCached > 0) {
                str(R.string.toast_precache_completed, newlyCached)
            } else {
                str(R.string.toast_precache_already_full)
            }
            emitMessage(finalMsg)
        }
    }

    fun cancelTopicPackAudioPrecache() {
        val activeJob = topicPrecacheJob ?: return
        updateState { prev ->
            prev.copy(audioPackPrecache = prev.audioPackPrecache?.copy(isCancelling = true))
        }
        activeJob.cancel()
        topicPrecacheJob = null
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(SnackbarNotification(message = message))
    }

    private companion object {
        const val AUTO_SYNC_DEBOUNCE_MS = 4_000L
        const val RESUME_SYNC_COOLDOWN_MS = 15_000L
        const val TOPIC_PRECACHE_POLITE_DELAY_MS = 280L
        const val TOPIC_PRECACHE_MAX_CONSECUTIVE_ERRORS = 3
    }
}

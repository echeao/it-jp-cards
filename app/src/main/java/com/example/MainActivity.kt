package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.DeckSourceFilter
import com.example.tts.JapaneseTtsManager
import com.example.ui.screens.DeckBrowserScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayCardsScreen
import com.example.ui.theme.AppMotion
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.viewmodel.StudyViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ItJapaneseCardsRoot()
        }
    }
}

@Composable
fun ItJapaneseCardsRoot(
    viewModel: StudyViewModel = viewModel(),
) {
    // 仅订阅 themeMode 切片，避免搜索输入、朗读状态等局部变动触发根部主题与系统栏频繁重组
    val themeMode by remember(viewModel) {
        viewModel.uiState.map { it.themeMode }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    ItJapaneseCardsTheme(darkTheme = useDarkTheme) {
        ItJapaneseCardsApp(viewModel = viewModel)
    }
}

@Composable
fun ItJapaneseCardsApp(
    viewModel: StudyViewModel,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val ttsManager = remember(context) {
        JapaneseTtsManager(
            context = context,
            onStatusMessage = { msg -> viewModel.notifyMessage(msg) },
        )
    }
    val speakingText by ttsManager.speakingText.collectAsStateWithLifecycle()
    val ttsStatus by ttsManager.engineStatus.collectAsStateWithLifecycle()

    LaunchedEffect(
        uiState.ttsSpeechSpeed,
        uiState.ttsPreferredVoiceId,
        uiState.ttsPlaybackMode,
        uiState.geminiTtsVoice,
        uiState.apiKey,
        uiState.isOnline,
    ) {
        ttsManager.updatePreferences(
            speed = uiState.ttsSpeechSpeed,
            systemVoiceId = uiState.ttsPreferredVoiceId,
            mode = uiState.ttsPlaybackMode,
            geminiTtsVoice = uiState.geminiTtsVoice,
            apiKey = uiState.apiKey,
            isOnline = uiState.isOnline,
        )
    }

    // 本机无日语系统语音包时，若历史配置停留在「仅本机引擎」则自动切换至云端优先，避免界面与播报出现不可用状态
    LaunchedEffect(
        ttsStatus.isSystemTtsChecked,
        ttsStatus.isSystemJapaneseAvailable,
        uiState.ttsPlaybackMode,
    ) {
        if (
            ttsStatus.isSystemTtsChecked &&
            !ttsStatus.isSystemJapaneseAvailable &&
            uiState.ttsPlaybackMode == com.example.model.TtsPlaybackMode.SYSTEM_ONLY
        ) {
            viewModel.selectTtsPlaybackMode(com.example.model.TtsPlaybackMode.AUTO)
        }
    }

    DisposableEffect(ttsManager) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    // 绑定宿主生命周期：回到前台检测是否跨越午夜零点；切入后台自动停止朗读并释放音频焦点
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, ttsManager, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refreshTodayDateIfNeeded()
                Lifecycle.Event.ON_STOP -> ttsManager.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val hasUndo = event.undoDeletedCard != null || event.undoUnfavoriteCardId != null
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                withDismissAction = true,
                duration = if (hasUndo) {
                    SnackbarDuration.Long
                } else {
                    SnackbarDuration.Short
                },
            )
            if (result == SnackbarResult.ActionPerformed) {
                if (event.undoDeletedCard != null) {
                    viewModel.restoreDeletedCard(event.undoDeletedCard)
                } else if (event.undoUnfavoriteCardId != null) {
                    viewModel.restoreFavorite(event.undoUnfavoriteCardId)
                }
            }
        }
    }

    // Handle back navigation gracefully for deck browser, review modes, and secondary tabs
    BackHandler(
        enabled = uiState.isDeckBrowserOpen ||
            uiState.reviewingHistoryCardId != null ||
            uiState.isReviewingFavorites ||
            uiState.currentTab != AppTab.TODAY,
    ) {
        when {
            uiState.isDeckBrowserOpen && uiState.previewingDeckKey != null -> {
                viewModel.closeDeckEntryPreview()
            }
            uiState.isDeckBrowserOpen -> {
                viewModel.closeDeckBrowser()
            }
            uiState.currentTab == AppTab.FAVORITES && uiState.isReviewingFavorites -> {
                viewModel.exitFavoritesReview()
            }
            uiState.currentTab == AppTab.TODAY && uiState.reviewingHistoryCardId != null -> {
                viewModel.exitHistoryReview()
            }
            uiState.currentTab != AppTab.TODAY -> {
                viewModel.selectTab(AppTab.TODAY)
            }
            uiState.reviewingHistoryCardId != null -> {
                viewModel.exitHistoryReview()
            }
            else -> {
                viewModel.exitFavoritesReview()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!uiState.isDeckBrowserOpen) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                ) {
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.TODAY,
                    onClick = { viewModel.selectTab(AppTab.TODAY) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.TODAY) {
                                Icons.Rounded.Style
                            } else {
                                Icons.Outlined.Style
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(R.string.tab_today)) },
                    modifier = Modifier.testTag("nav_tab_today"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.FAVORITES,
                    onClick = { viewModel.selectTab(AppTab.FAVORITES) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.FAVORITES) {
                                Icons.Rounded.Star
                            } else {
                                Icons.Outlined.StarBorder
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(R.string.tab_favorites)) },
                    modifier = Modifier.testTag("nav_tab_favorites"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.HISTORY,
                    onClick = { viewModel.selectTab(AppTab.HISTORY) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.HISTORY) {
                                Icons.Rounded.History
                            } else {
                                Icons.Outlined.History
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(R.string.tab_history)) },
                    modifier = Modifier.testTag("nav_tab_history"),
                )
                NavigationBarItem(
                    selected = uiState.currentTab == AppTab.SETTINGS,
                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                    icon = {
                        Icon(
                            imageVector = if (uiState.currentTab == AppTab.SETTINGS) {
                                Icons.Rounded.Tune
                            } else {
                                Icons.Outlined.Tune
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(R.string.tab_settings)) },
                    modifier = Modifier.testTag("nav_tab_settings"),
                )
            }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .clipToBounds()

        AnimatedContent(
            targetState = uiState.isDeckBrowserOpen,
            transitionSpec = { AppMotion.stateRevealTransform() },
            modifier = contentModifier,
            label = "deck_browser_root_transition",
        ) { isDeckBrowserOpen ->
            if (isDeckBrowserOpen) {
                DeckBrowserScreen(
                    uiState = uiState,
                    speakingText = speakingText,
                    onBack = viewModel::closeDeckBrowser,
                    onToggleGlobalKana = viewModel::toggleGlobalKana,
                    onSearchQueryChange = viewModel::updateDeckSearchQuery,
                    onSelectSourceFilter = viewModel::selectDeckSourceFilter,
                    onSelectStatusFilter = viewModel::selectDeckStatusFilter,
                    onSelectScenarioFilter = viewModel::selectDeckScenarioFilter,
                    onResetFilters = viewModel::resetDeckBrowserFilters,
                    onOpenEntryPreview = viewModel::openDeckEntryPreview,
                    onCloseEntryPreview = viewModel::closeDeckEntryPreview,
                    onSpeakJapanese = ttsManager::speakOrToggle,
                    onAddEntryToToday = viewModel::addDeckEntryToToday,
                    onRemoveUnlearnedEntry = viewModel::removeUnlearnedDeckEntry,
                    onSelectQuizOption = viewModel::selectQuizOption,
                    onResetQuiz = viewModel::resetQuizSelection,
                    onToggleMastered = viewModel::toggleMastered,
                    onToggleFavorite = { cardId -> viewModel.toggleFavorite(cardId) },
                    onJumpToAiPasteWithTerm = viewModel::jumpToAiPasteWithTerm,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AnimatedContent(
                    targetState = uiState.currentTab,
                    transitionSpec = {
                        AppMotion.tabSlideTransform(
                            isMovingForward = targetState.ordinal >= initialState.ordinal,
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                    label = "main_tab_transition",
                ) { activeTab ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                when (activeTab) {
                AppTab.TODAY -> {
                    TodayCardsScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onToggleGeneratorPanel = viewModel::toggleGeneratorExpanded,
                        onToggleTrendExpanded = viewModel::toggleTrendExpanded,
                        onToggleQuickSwipeMark = viewModel::toggleQuickSwipeMark,
                        onSelectScenario = viewModel::selectScenario,
                        onSelectBatchCount = viewModel::selectBatchCount,
                        onUpdatePasteSourceText = viewModel::updatePasteSourceText,
                        onSetAutoFavoritePastedCards = viewModel::setAutoFavoritePastedCards,
                        onGenerateCards = viewModel::generateTodayCards,
                        onExtractCardsFromPastedText = viewModel::generateCardsFromPastedText,
                        onDrawOfflineCards = viewModel::drawOfflineCards,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onSelectQuizOption = viewModel::selectQuizOption,
                        onResetQuiz = viewModel::resetQuizSelection,
                        onToggleMastered = viewModel::toggleMastered,
                        onSetCardMastered = viewModel::setCardMastered,
                        onToggleFavorite = { cardId -> viewModel.toggleFavorite(cardId) },
                        onExitHistoryReview = viewModel::exitHistoryReview,
                        onGoToSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                        onOpenDeckBrowser = { viewModel.openDeckBrowser(DeckSourceFilter.ALL) },
                        onOpenDailySummary = viewModel::openDailySummary,
                        onRefreshDailySummary = viewModel::refreshDailySummary,
                        onDismissDailySummary = viewModel::dismissDailySummary,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.FAVORITES -> {
                    FavoritesScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onToggleQuickSwipeMark = viewModel::toggleQuickSwipeMark,
                        onSearchQueryChange = viewModel::updateFavoritesSearchQuery,
                        onSelectFilter = viewModel::selectFavoritesFilter,
                        onResetFilters = viewModel::resetFavoritesFilters,
                        onStartReview = viewModel::startFavoritesReview,
                        onExitReview = viewModel::exitFavoritesReview,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onSelectQuizOption = viewModel::selectQuizOption,
                        onResetQuiz = viewModel::resetQuizSelection,
                        onToggleMastered = viewModel::toggleMastered,
                        onSetCardMastered = viewModel::setCardMastered,
                        onToggleFavoriteFromList = { cardId ->
                            viewModel.toggleFavorite(cardId, allowUndoSnackbar = true)
                        },
                        onToggleFavoriteInReview = { cardId ->
                            viewModel.toggleFavorite(cardId, allowUndoSnackbar = false)
                        },
                        onGoToToday = { viewModel.selectTab(AppTab.TODAY) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.HISTORY -> {
                    HistoryScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onSearchQueryChange = viewModel::updateHistorySearchQuery,
                        onSelectFilter = viewModel::selectHistoryFilter,
                        onCardClick = viewModel::openHistoryCardForReview,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onToggleFavorite = { cardId -> viewModel.toggleFavorite(cardId) },
                        onDeleteCard = viewModel::deleteCard,
                        onOpenDeckBrowserWithQuery = { query ->
                            viewModel.openDeckBrowser(
                                initialSource = DeckSourceFilter.ALL,
                                initialQuery = query,
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.SETTINGS -> {
                    SettingsScreen(
                        uiState = uiState,
                        ttsStatus = ttsStatus,
                        speakingText = speakingText,
                        onSaveApiConfig = viewModel::saveApiSettings,
                        onSelectThemeMode = viewModel::selectThemeMode,
                        onSelectFontScale = viewModel::selectFontScale,
                        onSelectTtsSpeechSpeed = viewModel::selectTtsSpeechSpeed,
                        onSelectTtsPreferredVoice = viewModel::selectTtsPreferredVoice,
                        onSelectTtsPlaybackMode = viewModel::selectTtsPlaybackMode,
                        onSelectGeminiTtsVoice = viewModel::selectGeminiTtsVoice,
                        onTestTtsVoice = ttsManager::speakSampleSentence,
                        onClearTtsAudioCache = ttsManager::clearAudioCache,
                        onOpenSystemTtsSettings = {
                            if (!JapaneseTtsManager.openSystemTtsSettings(context)) {
                                viewModel.notifyMessage("无法直接打开系统语音设置，请在系统设置中搜索「文字转语音」")
                            }
                        },
                        onSetReminderEnabled = viewModel::setReminderEnabled,
                        onSetReminderTime = viewModel::setReminderTime,
                        onSendTestReminder = viewModel::sendTestReminderNotification,
                        onNotificationPermissionDenied = {
                            viewModel.notifyMessage("未获得通知权限，请在系统设置中允许通知后再开启每日提醒")
                        },
                        onPrefetchOfflineCards = { viewModel.prefetchOfflineCards(5) },
                        onClearPrefetchQueue = viewModel::clearPrefetchQueue,
                        onOpenDeckBrowser = { source -> viewModel.openDeckBrowser(source) },
                        onImportOfflineDeckUri = { uri ->
                            viewModel.importCustomOfflineDeckFromUri(context.contentResolver, uri)
                        },
                        onClearCustomOfflineDeck = viewModel::clearCustomOfflineDeck,
                        onExportBackupUri = { uri ->
                            viewModel.exportBackupToUri(context.contentResolver, uri)
                        },
                        onImportBackupUri = { uri ->
                            viewModel.importBackupFromUri(context.contentResolver, uri)
                        },
                        onLoadSampleTestData = viewModel::loadSampleTestData,
                        onClearAllCards = viewModel::clearAllCards,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
                }
            }
        }
    }
}

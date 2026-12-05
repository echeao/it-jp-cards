package com.example

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.data.AppLocaleManager
import com.example.data.AppThemeManager
import com.example.data.LocalAppLanguage
import com.example.model.AppLanguage
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.model.DeckSourceFilter
import com.example.tts.JapaneseTtsManager
import com.example.ui.components.CardEditorBottomSheet
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationeryToastHost
import com.example.ui.components.rememberStationeryToastState
import com.example.ui.components.resolveToastTone
import com.example.ui.screens.DeckBrowserScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayCardsScreen
import com.example.ui.theme.AppMotion
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.ItJapaneseCardsTheme
import com.example.ui.theme.LocalReducedMotion
import com.example.viewmodel.StudyViewModel
import com.example.widget.DailyStudyWidgetProvider
import com.example.widget.LauncherDeepLink
import com.example.widget.LauncherShortcutsManager

class MainActivity : ComponentActivity() {
    private val studyViewModel: StudyViewModel by lazy {
        ViewModelProvider(this)[StudyViewModel::class.java]
    }
    private val _pendingLauncherDeepLink = MutableStateFlow<LauncherDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = studyViewModel
        val initialDarkTheme = AppThemeManager.resolveDarkTheme(
            context = this,
            themeMode = viewModel.uiState.value.themeMode,
        )
        val systemBarStyle = if (initialDarkTheme) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = systemBarStyle,
            navigationBarStyle = systemBarStyle,
        )
        window.setBackgroundDrawable(
            ColorDrawable(
                if (initialDarkTheme) BackgroundDark.toArgb() else BackgroundLight.toArgb(),
            ),
        )
        extractLauncherDeepLink(intent)
        attachStartupSplashPreDrawGuard(viewModel)
        setContent {
            ItJapaneseCardsRoot(
                viewModel = viewModel,
                pendingLauncherDeepLinkFlow = _pendingLauncherDeepLink.asStateFlow(),
                onConsumeLauncherDeepLink = { _pendingLauncherDeepLink.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractLauncherDeepLink(intent)
    }

    private fun extractLauncherDeepLink(intent: Intent?) {
        val deepLink = LauncherShortcutsManager.parseLaunchAction(intent)
        if (deepLink != null) {
            _pendingLauncherDeepLink.value = deepLink
        }
    }

    private fun attachStartupSplashPreDrawGuard(viewModel: StudyViewModel) {
        if (!viewModel.uiState.value.isLoadingInitial) return
        val contentView = findViewById<View>(android.R.id.content) ?: return
        val startElapsedMs = SystemClock.elapsedRealtime()
        val timeoutFallback = Runnable {
            if (!isFinishing && !isDestroyed) {
                contentView.invalidate()
            }
        }
        val preDrawListener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = !viewModel.uiState.value.isLoadingInitial ||
                    (SystemClock.elapsedRealtime() - startElapsedMs >= STARTUP_PRE_DRAW_TIMEOUT_MS)
                if (ready) {
                    contentView.removeCallbacks(timeoutFallback)
                    if (contentView.viewTreeObserver.isAlive) {
                        contentView.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                    return true
                }
                return false
            }
        }
        contentView.viewTreeObserver.addOnPreDrawListener(preDrawListener)
        contentView.postDelayed(timeoutFallback, STARTUP_PRE_DRAW_TIMEOUT_MS + 16L)
    }

    companion object {
        private const val STARTUP_PRE_DRAW_TIMEOUT_MS = 350L
    }
}

@Composable
fun ItJapaneseCardsRoot(
    viewModel: StudyViewModel = viewModel(),
    pendingLauncherDeepLinkFlow: StateFlow<LauncherDeepLink?> = remember { MutableStateFlow(null) },
    onConsumeLauncherDeepLink: () -> Unit = {},
) {
    // 仅订阅 themeMode / appLanguage 切片，并以 ViewModel 同步加载的真实首值为初值，彻底消除首帧错色/闪烁
    val initialThemeMode = remember(viewModel) { viewModel.uiState.value.themeMode }
    val initialAppLanguage = remember(viewModel) { viewModel.uiState.value.appLanguage }
    val themeMode by remember(viewModel) {
        viewModel.uiState.map { it.themeMode }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = initialThemeMode)
    val appLanguage by remember(viewModel) {
        viewModel.uiState.map { it.appLanguage }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = initialAppLanguage)

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val onBackPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val localizedConfig = remember(baseConfig, appLanguage) {
        AppLocaleManager.localizedConfiguration(baseConfig, appLanguage)
    }
    val localizedContext = remember(baseContext, appLanguage, baseConfig) {
        AppLocaleManager.localizedContext(baseContext, appLanguage)
    }
    val resolvedLanguage = remember(baseContext, appLanguage, baseConfig) {
        AppLocaleManager.resolve(appLanguage, AppLocaleManager.systemLocaleFrom(baseContext))
    }

    val useDarkTheme = AppThemeManager.resolveDarkTheme(
        themeMode = themeMode,
        isSystemDark = isSystemInDarkTheme(),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.setBackgroundDrawable(
                    ColorDrawable(
                        if (useDarkTheme) BackgroundDark.toArgb() else BackgroundLight.toArgb(),
                    ),
                )
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    val providedLocals = buildList {
        add(LocalConfiguration provides localizedConfig)
        add(LocalContext provides localizedContext)
        add(LocalAppLanguage provides resolvedLanguage)
        if (activityResultRegistryOwner != null) {
            add(LocalActivityResultRegistryOwner provides activityResultRegistryOwner)
        }
        if (onBackPressedDispatcherOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides onBackPressedDispatcherOwner)
        }
    }.toTypedArray()

    CompositionLocalProvider(*providedLocals) {
        ItJapaneseCardsTheme(darkTheme = useDarkTheme) {
            ItJapaneseCardsApp(
                viewModel = viewModel,
                pendingLauncherDeepLinkFlow = pendingLauncherDeepLinkFlow,
                onConsumeLauncherDeepLink = onConsumeLauncherDeepLink,
            )
        }
    }
}

@Composable
fun ItJapaneseCardsApp(
    viewModel: StudyViewModel,
    pendingLauncherDeepLinkFlow: StateFlow<LauncherDeepLink?> = remember { MutableStateFlow(null) },
    onConsumeLauncherDeepLink: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingLauncherDeepLink by pendingLauncherDeepLinkFlow.collectAsStateWithLifecycle()
    val toastState = rememberStationeryToastState()

    val triggerPinWidget: () -> Unit = remember(context, viewModel) {
        {
            val requested = DailyStudyWidgetProvider.requestPinWidget(context)
            if (requested) {
                viewModel.notifyMessage(context.getString(R.string.toast_widget_pin_requested))
            } else {
                viewModel.notifyMessage(context.getString(R.string.toast_widget_pin_unsupported))
            }
        }
    }

    LaunchedEffect(pendingLauncherDeepLink, uiState.isLoadingInitial) {
        val deepLink = pendingLauncherDeepLink
        if (!uiState.isLoadingInitial && deepLink != null) {
            when (deepLink) {
                is LauncherDeepLink.OpenCard -> viewModel.openCardFromWidget(deepLink.cardId)
                LauncherDeepLink.OpenQuickDraw -> viewModel.openQuickDrawFromShortcut()
                LauncherDeepLink.OpenPasteAnalyze -> viewModel.openPasteAnalyzeFromShortcut()
                is LauncherDeepLink.OpenPasteWithText -> viewModel.openPasteWithSharedText(deepLink.text)
                is LauncherDeepLink.OpenImageAnalyze -> viewModel.openImageAnalyzeFromShare(deepLink.imageUriString)
                LauncherDeepLink.OpenDueReview -> viewModel.openDueReviewFromNotification()
                LauncherDeepLink.RequestPinWidget -> {
                    viewModel.openWidgetConfigSheetFromShortcut()
                    triggerPinWidget()
                }
            }
            onConsumeLauncherDeepLink()
        }
    }

    LaunchedEffect(viewModel) {
        DailyStudyWidgetProvider.pinSuccessEvents.collect {
            viewModel.onWidgetPinnedFromSystem()
        }
    }

    val appContext = context.applicationContext
    val ttsManager = remember(appContext) {
        JapaneseTtsManager(
            context = appContext,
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
        uiState.appLanguage,
    ) {
        ttsManager.updatePreferences(
            speed = uiState.ttsSpeechSpeed,
            systemVoiceId = uiState.ttsPreferredVoiceId,
            mode = uiState.ttsPlaybackMode,
            geminiTtsVoice = uiState.geminiTtsVoice,
            apiKey = uiState.apiKey,
            isOnline = uiState.isOnline,
            appLanguage = uiState.appLanguage,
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

    var editingCardId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(ttsStatus.cachedAudioCount) {
        if (uiState.topicAudioPacks.isNotEmpty()) {
            viewModel.refreshTopicAudioPackCoverage(ttsManager)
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
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshTodayDateIfNeeded()
                    viewModel.syncExternalWidgetMutationsIfNeeded()
                    viewModel.checkFolderSyncOnResume()
                }
                Lifecycle.Event.ON_STOP -> ttsManager.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel, toastState) {
        viewModel.snackbarEvents.collect { event ->
            val tone = resolveToastTone(
                message = event.message,
                isDeleteUndo = event.undoDeletedCard != null,
                isFavoriteUndo = event.undoUnfavoriteCardId != null,
            )
            val undoAction: (() -> Unit)? = when {
                event.undoDeletedCard != null -> {
                    { viewModel.restoreDeletedCard(event.undoDeletedCard) }
                }
                event.undoUnfavoriteCardId != null -> {
                    { viewModel.restoreFavorite(event.undoUnfavoriteCardId) }
                }
                else -> null
            }
            toastState.show(
                scope = this,
                message = event.message,
                tone = tone,
                actionLabel = if (undoAction != null) event.actionLabel else null,
                onAction = undoAction,
            )
        }
    }

    // Handle back navigation gracefully for deck browser, review modes, and secondary tabs
    BackHandler(
        enabled = uiState.isDeckBrowserOpen ||
            uiState.reviewingHistoryCardId != null ||
            uiState.isReviewingFavorites ||
            uiState.isReviewingHistoryDue ||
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
            uiState.currentTab == AppTab.HISTORY && uiState.isReviewingHistoryDue -> {
                viewModel.exitHistoryDueReview()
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
            uiState.isReviewingHistoryDue -> {
                viewModel.exitHistoryDueReview()
            }
            else -> {
                viewModel.exitFavoritesReview()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(
                visible = !uiState.isDeckBrowserOpen,
                enter = AppMotion.bottomBarEnterTransition(reducedMotion),
                exit = AppMotion.bottomBarExitTransition(reducedMotion),
            ) {
                val navItemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    NavigationBarItem(
                        selected = uiState.currentTab == AppTab.TODAY,
                        onClick = {
                            if (uiState.currentTab != AppTab.TODAY) {
                                StationeryHaptics.lightTap(view)
                                viewModel.selectTab(AppTab.TODAY)
                            }
                        },
                        icon = {
                            AnimatedNavTabIcon(
                                selected = uiState.currentTab == AppTab.TODAY,
                                selectedIcon = Icons.Rounded.Style,
                                unselectedIcon = Icons.Outlined.Style,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_today)) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("nav_tab_today"),
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == AppTab.FAVORITES,
                        onClick = {
                            if (uiState.currentTab != AppTab.FAVORITES) {
                                StationeryHaptics.lightTap(view)
                                viewModel.selectTab(AppTab.FAVORITES)
                            }
                        },
                        icon = {
                            AnimatedNavTabIcon(
                                selected = uiState.currentTab == AppTab.FAVORITES,
                                selectedIcon = Icons.Rounded.Star,
                                unselectedIcon = Icons.Outlined.StarBorder,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_favorites)) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("nav_tab_favorites"),
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == AppTab.HISTORY,
                        onClick = {
                            if (uiState.currentTab != AppTab.HISTORY) {
                                StationeryHaptics.lightTap(view)
                                viewModel.selectTab(AppTab.HISTORY)
                            }
                        },
                        icon = {
                            AnimatedNavTabIcon(
                                selected = uiState.currentTab == AppTab.HISTORY,
                                selectedIcon = Icons.Rounded.History,
                                unselectedIcon = Icons.Outlined.History,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_history)) },
                        colors = navItemColors,
                        modifier = Modifier.testTag("nav_tab_history"),
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == AppTab.SETTINGS,
                        onClick = {
                            if (uiState.currentTab != AppTab.SETTINGS) {
                                StationeryHaptics.lightTap(view)
                                viewModel.selectTab(AppTab.SETTINGS)
                            }
                        },
                        icon = {
                            AnimatedNavTabIcon(
                                selected = uiState.currentTab == AppTab.SETTINGS,
                                selectedIcon = Icons.Rounded.Tune,
                                unselectedIcon = Icons.Outlined.Tune,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_settings)) },
                        colors = navItemColors,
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
            transitionSpec = {
                AppMotion.hierarchicalTransform(
                    isForward = targetState,
                    reducedMotion = reducedMotion,
                )
            },
            modifier = contentModifier,
            label = "deck_browser_root_transition",
        ) { isDeckBrowserOpen ->
            if (isDeckBrowserOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    DeckBrowserScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onBack = viewModel::closeDeckBrowser,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onToggleRecallMask = viewModel::toggleRecallMask,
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
                        onSavePersonalNote = viewModel::updateCardPersonalNote,
                        onJumpToAiPasteWithTerm = viewModel::jumpToAiPasteWithTerm,
                        onRefreshTopicAudioCoverage = {
                            viewModel.refreshTopicAudioPackCoverage(ttsManager)
                        },
                        onStartTopicPackAudioPrecache = { packId ->
                            viewModel.startTopicPackAudioPrecache(packId, ttsManager)
                        },
                        onCancelTopicPackAudioPrecache = viewModel::cancelTopicPackAudioPrecache,
                        onEditCard = { card -> editingCardId = card.id },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                AnimatedContent(
                    targetState = uiState.currentTab,
                    transitionSpec = {
                        AppMotion.tabSlideTransform(
                            isMovingForward = targetState.ordinal >= initialState.ordinal,
                            reducedMotion = reducedMotion,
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
                        onToggleRecallMask = viewModel::toggleRecallMask,
                        onToggleGeneratorPanel = viewModel::toggleGeneratorExpanded,
                        onToggleTrendExpanded = viewModel::toggleTrendExpanded,
                        onToggleQuickSwipeMark = viewModel::toggleQuickSwipeMark,
                        onSelectScenario = viewModel::selectScenario,
                        onSelectBatchCount = viewModel::selectBatchCount,
                        onUpdatePasteSourceText = viewModel::updatePasteSourceText,
                        onSetAutoFavoritePastedCards = viewModel::setAutoFavoritePastedCards,
                        onGenerateCards = viewModel::generateTodayCards,
                        onExtractCardsFromPastedText = viewModel::generateCardsFromPastedText,
                        onExtractCardsFromImageUri = { uri ->
                            viewModel.generateCardsFromImageUri(context.contentResolver, uri)
                        },
                        onSystemPickerUnavailable = {
                            viewModel.notifyMessage(context.getString(R.string.toast_system_picker_unavailable))
                        },
                        onOpenMistakeCard = viewModel::openHistoryCardForReview,
                        onDrawOfflineCards = viewModel::drawOfflineCards,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onSelectQuizOption = viewModel::selectQuizOption,
                        onResetQuiz = viewModel::resetQuizSelection,
                        onToggleMastered = viewModel::toggleMastered,
                        onSetCardMastered = viewModel::setCardMastered,
                        onToggleFavorite = { cardId -> viewModel.toggleFavorite(cardId) },
                        onSavePersonalNote = viewModel::updateCardPersonalNote,
                        onStartDueReview = { viewModel.startHistoryDueReview(null) },
                        onExitHistoryReview = viewModel::exitHistoryReview,
                        onGoToSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                        onOpenDeckBrowser = { viewModel.openDeckBrowser(DeckSourceFilter.ALL) },
                        onOpenDailySummary = viewModel::openDailySummary,
                        onRefreshDailySummary = viewModel::refreshDailySummary,
                        onDismissDailySummary = viewModel::dismissDailySummary,
                        onToggleParsedCardSelection = viewModel::toggleParsedCardSelection,
                        onSelectAllParsedCards = viewModel::selectAllParsedCards,
                        onClearAllParsedCardSelections = viewModel::clearAllParsedCardSelections,
                        onConfirmImportParsedCards = viewModel::confirmImportParsedCards,
                        onDismissParsedCardReview = viewModel::dismissParsedCardReview,
                        onTodayPagerPositionChanged = viewModel::updateTodayPagerPosition,
                        onConsumeTodayPagerJump = viewModel::consumeTodayPagerJump,
                        ttsManager = ttsManager,
                        onUpdateCommuteAutoPlayConfig = viewModel::updateCommuteAutoPlayConfig,
                        onAutoPlayMessage = viewModel::notifyMessage,
                        onEditCard = { card -> editingCardId = card.id },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.FAVORITES -> {
                    FavoritesScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onToggleRecallMask = viewModel::toggleRecallMask,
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
                        onSavePersonalNote = viewModel::updateCardPersonalNote,
                        onGoToToday = { viewModel.selectTab(AppTab.TODAY) },
                        onReviewPageChanged = viewModel::updateFavoriteReviewPage,
                        ttsManager = ttsManager,
                        onUpdateCommuteAutoPlayConfig = viewModel::updateCommuteAutoPlayConfig,
                        onAutoPlayMessage = viewModel::notifyMessage,
                        onEditCard = { card -> editingCardId = card.id },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.HISTORY -> {
                    HistoryScreen(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onToggleRecallMask = viewModel::toggleRecallMask,
                        onToggleQuickSwipeMark = viewModel::toggleQuickSwipeMark,
                        onSearchQueryChange = viewModel::updateHistorySearchQuery,
                        onSelectFilter = viewModel::selectHistoryFilter,
                        onSelectScenarioFilter = viewModel::selectHistoryScenarioFilter,
                        onResetFilters = viewModel::resetHistoryFilters,
                        onStartDueReview = viewModel::startHistoryDueReview,
                        onExitDueReview = viewModel::exitHistoryDueReview,
                        onCardClick = viewModel::openHistoryCardForReview,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onSelectQuizOption = viewModel::selectQuizOption,
                        onResetQuiz = viewModel::resetQuizSelection,
                        onToggleMastered = viewModel::toggleMastered,
                        onSetCardMastered = viewModel::setCardMastered,
                        onToggleFavorite = { cardId -> viewModel.toggleFavorite(cardId) },
                        onSavePersonalNote = viewModel::updateCardPersonalNote,
                        onDeleteCard = viewModel::deleteCard,
                        onOpenDeckBrowserWithQuery = { query ->
                            viewModel.openDeckBrowser(
                                initialSource = DeckSourceFilter.ALL,
                                initialQuery = query,
                            )
                        },
                        onDueReviewPageChanged = viewModel::updateHistoryDueReviewPage,
                        ttsManager = ttsManager,
                        onUpdateCommuteAutoPlayConfig = viewModel::updateCommuteAutoPlayConfig,
                        onAutoPlayMessage = viewModel::notifyMessage,
                        onEditCard = { card -> editingCardId = card.id },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.SETTINGS -> {
                    SettingsScreen(
                        uiState = uiState,
                        ttsStatus = ttsStatus,
                        speakingText = speakingText,
                        onSaveApiConfig = viewModel::saveApiSettings,
                        onFetchLiveModels = viewModel::fetchLiveAvailableModels,
                        onUpdateModelDailyLimit = viewModel::setModelDailyQuotaLimit,
                        onCalibrateModelUsedCount = viewModel::calibrateModelUsedCount,
                        onSelectThemeMode = viewModel::selectThemeMode,
                        onSelectFontScale = viewModel::selectFontScale,
                        onSelectAppLanguage = viewModel::selectAppLanguage,
                        onSelectTtsSpeechSpeed = viewModel::selectTtsSpeechSpeed,
                        onSelectTtsPreferredVoice = viewModel::selectTtsPreferredVoice,
                        onSelectTtsPlaybackMode = viewModel::selectTtsPlaybackMode,
                        onSelectGeminiTtsVoice = viewModel::selectGeminiTtsVoice,
                        onTestTtsVoice = ttsManager::speakSampleSentence,
                        onClearTtsAudioCache = ttsManager::clearAudioCache,
                        onImportAudioPackUri = ttsManager::importAudioPackFromUri,
                        onClearImportedAudioPack = ttsManager::clearImportedAudioPack,
                        onOpenSystemTtsSettings = {
                            if (!JapaneseTtsManager.openSystemTtsSettings(view.context)) {
                                viewModel.notifyMessage(context.getString(R.string.toast_tts_no_system_settings))
                            }
                        },
                        onSetReminderEnabled = viewModel::setReminderEnabled,
                        onSetReminderTime = viewModel::setReminderTime,
                        onSetReminderSkipWhenCompleted = viewModel::setReminderSkipWhenCompleted,
                        onSendTestReminder = viewModel::sendTestReminderNotification,
                        onNotificationPermissionDenied = {
                            viewModel.notifyMessage(context.getString(R.string.toast_reminder_permission_denied))
                        },
                        onSystemPickerUnavailable = {
                            viewModel.notifyMessage(context.getString(R.string.toast_system_picker_unavailable))
                        },
                        onPrefetchOfflineCards = { viewModel.prefetchOfflineCards() },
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
                        onBindSyncFolderUri = viewModel::bindSyncFolder,
                        onUnbindSyncFolder = viewModel::unbindSyncFolder,
                        onSetFolderAutoSyncEnabled = viewModel::setFolderAutoSyncEnabled,
                        onSyncFolderNow = viewModel::syncFolderNow,
                        onLoadSampleTestData = viewModel::loadSampleTestData,
                        onClearAllCards = viewModel::clearAllCards,
                        onSelectWidgetFeedMode = viewModel::selectWidgetFeedMode,
                        onSelectWidgetVisualStyle = viewModel::selectWidgetVisualStyle,
                        onSetWidgetRecallMaskEnabled = viewModel::setWidgetRecallMaskEnabled,
                        onSetWidgetShowKana = viewModel::setWidgetShowKana,
                        onSetWidgetAutoRotateEnabled = viewModel::setWidgetAutoRotateEnabled,
                        onRequestPinWidget = triggerPinWidget,
                        onRefreshTopicAudioCoverage = {
                            viewModel.refreshTopicAudioPackCoverage(ttsManager)
                        },
                        onStartTopicPackAudioPrecache = { packId ->
                            viewModel.startTopicPackAudioPrecache(packId, ttsManager)
                        },
                        onCancelTopicPackAudioPrecache = viewModel::cancelTopicPackAudioPrecache,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
                }
            }
        }
    }

    val editingCard = remember(editingCardId, uiState.allCards) {
        editingCardId?.let { targetId -> uiState.allCards.firstOrNull { it.id == targetId } }
    }
    if (editingCard != null) {
        CardEditorBottomSheet(
            card = editingCard,
            isOnline = uiState.isOnline,
            isApiConfigured = uiState.apiKey.isNotBlank(),
            isRegeneratingWithAi = uiState.isRegeneratingCardExample,
            onRequestAiRegenerate = { cardId, focusHint, onCompleted ->
                viewModel.regenerateCardExampleWithAi(
                    cardId = cardId,
                    focusHint = focusHint,
                    onResult = onCompleted,
                )
            },
            onSave = { cardId, category, kanaReading, meaningCn, exampleSentence, exampleKana, exampleTranslation, logicBreakdown, updatedQuiz ->
                viewModel.updateCardContent(
                    cardId = cardId,
                    category = category,
                    kanaReading = kanaReading,
                    meaningCn = meaningCn,
                    exampleSentence = exampleSentence,
                    exampleKana = exampleKana,
                    exampleTranslation = exampleTranslation,
                    logicBreakdown = logicBreakdown,
                    updatedQuiz = updatedQuiz,
                )
                editingCardId = null
            },
            onDismiss = { editingCardId = null },
        )
    }

    StationeryToastHost(
        state = toastState,
        modifier = Modifier.align(Alignment.TopCenter),
    )
    }
}

@Composable
private fun AnimatedNavTabIcon(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
) {
    val reducedMotion = LocalReducedMotion.current
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(selected, reducedMotion) {
        if (selected && !reducedMotion) {
            popScale.snapTo(0.88f)
            popScale.animateTo(1.12f, tween(110, easing = AppMotion.EmphasizedDecelerate))
            popScale.animateTo(1f, AppMotion.snappySpring())
        } else {
            popScale.snapTo(1f)
        }
    }

    AnimatedContent(
        targetState = selected,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(90)) togetherWith fadeOut(tween(70))
            } else {
                (fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) +
                    scaleIn(initialScale = 0.86f, animationSpec = tween(160, easing = AppMotion.EmphasizedDecelerate))) togetherWith
                    fadeOut(tween(90, easing = AppMotion.EmphasizedAccelerate))
            }
        },
        modifier = Modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
        },
        label = "nav_tab_icon_morph",
    ) { isSelected ->
        Icon(
            imageVector = if (isSelected) selectedIcon else unselectedIcon,
            contentDescription = null,
        )
    }
}


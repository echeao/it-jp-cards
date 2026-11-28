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
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.History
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppTab
import com.example.model.AppThemeMode
import com.example.tts.JapaneseTtsManager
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (uiState.themeMode) {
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

    DisposableEffect(ttsManager) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                withDismissAction = true,
                duration = if (event.undoDeletedCard != null) {
                    SnackbarDuration.Long
                } else {
                    SnackbarDuration.Short
                },
            )
            if (result == SnackbarResult.ActionPerformed && event.undoDeletedCard != null) {
                viewModel.restoreDeletedCard(event.undoDeletedCard)
            }
        }
    }

    // Handle back navigation gracefully for history review mode and secondary tabs
    BackHandler(enabled = uiState.reviewingHistoryCardId != null || uiState.currentTab != AppTab.TODAY) {
        if (uiState.reviewingHistoryCardId != null) {
            viewModel.exitHistoryReview()
        } else {
            viewModel.selectTab(AppTab.TODAY)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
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
        },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .clipToBounds()

        AnimatedContent(
            targetState = uiState.currentTab,
            transitionSpec = {
                AppMotion.tabSlideTransform(
                    isMovingForward = targetState.ordinal >= initialState.ordinal,
                )
            },
            modifier = contentModifier,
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
                        onGenerateCards = viewModel::generateTodayCards,
                        onDrawOfflineCards = viewModel::drawOfflineCards,
                        onSpeakJapanese = ttsManager::speakOrToggle,
                        onSelectQuizOption = viewModel::selectQuizOption,
                        onResetQuiz = viewModel::resetQuizSelection,
                        onToggleMastered = viewModel::toggleMastered,
                        onSetCardMastered = viewModel::setCardMastered,
                        onExitHistoryReview = viewModel::exitHistoryReview,
                        onGoToSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                        onOpenDailySummary = viewModel::openDailySummary,
                        onRefreshDailySummary = viewModel::refreshDailySummary,
                        onDismissDailySummary = viewModel::dismissDailySummary,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.HISTORY -> {
                    HistoryScreen(
                        uiState = uiState,
                        onToggleGlobalKana = viewModel::toggleGlobalKana,
                        onSearchQueryChange = viewModel::updateHistorySearchQuery,
                        onSelectFilter = viewModel::selectHistoryFilter,
                        onCardClick = viewModel::openHistoryCardForReview,
                        onDeleteCard = viewModel::deleteCard,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                AppTab.SETTINGS -> {
                    SettingsScreen(
                        uiState = uiState,
                        onSaveApiConfig = viewModel::saveApiSettings,
                        onSelectThemeMode = viewModel::selectThemeMode,
                        onSelectFontScale = viewModel::selectFontScale,
                        onSetReminderEnabled = viewModel::setReminderEnabled,
                        onSetReminderTime = viewModel::setReminderTime,
                        onSendTestReminder = viewModel::sendTestReminderNotification,
                        onNotificationPermissionDenied = {
                            viewModel.notifyMessage("未获得通知权限，请在系统设置中允许通知后再开启每日提醒")
                        },
                        onPrefetchOfflineCards = { viewModel.prefetchOfflineCards(5) },
                        onClearPrefetchQueue = viewModel::clearPrefetchQueue,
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

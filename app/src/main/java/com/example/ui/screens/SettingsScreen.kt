package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CardJsonCodec
import com.example.data.labelRes
import com.example.data.segmentLabelRes
import com.example.data.shortLabelRes
import com.example.model.AiQuotaStatusLevel
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.DeckSourceFilter
import com.example.model.FolderSyncStatus
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import com.example.tts.JapaneseTtsManager
import com.example.tts.TtsEngineStatus
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsOverviewHeader
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySwitch
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.viewmodel.StudyUiState

private enum class PendingNotificationAction {
    ENABLE_REMINDER,
    SEND_TEST,
}

private enum class SettingsModalSheet {
    APPEARANCE,
    VOICE,
    WIDGET,
    AI_CONFIG,
    BACKUP,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    speakingText: String?,
    onSaveApiConfig: (apiKey: String, modelName: String) -> Unit,
    onFetchLiveModels: (apiKeyDraft: String) -> Unit = {},
    onUpdateModelDailyLimit: (modelId: String, dailyLimit: Int?) -> Unit = { _, _ -> },
    onCalibrateModelUsedCount: (modelId: String, usedCount: Int) -> Unit = { _, _ -> },
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectTtsSpeechSpeed: (TtsSpeechSpeed) -> Unit,
    onSelectTtsPreferredVoice: (String) -> Unit,
    onSelectTtsPlaybackMode: (TtsPlaybackMode) -> Unit,
    onSelectGeminiTtsVoice: (GeminiTtsVoice) -> Unit,
    onTestTtsVoice: () -> Unit,
    onClearTtsAudioCache: () -> Unit,
    onImportAudioPackUri: (Uri) -> Unit = {},
    onClearImportedAudioPack: () -> Unit = {},
    onOpenSystemTtsSettings: () -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (hour: Int, minute: Int) -> Unit,
    onSetReminderSkipWhenCompleted: (Boolean) -> Unit = {},
    onSendTestReminder: () -> Unit,
    onNotificationPermissionDenied: () -> Unit,
    onSystemPickerUnavailable: () -> Unit = {},
    onPrefetchOfflineCards: () -> Unit,
    onClearPrefetchQueue: () -> Unit,
    onOpenDeckBrowser: (DeckSourceFilter) -> Unit,
    onImportOfflineDeckUri: (Uri) -> Unit,
    onClearCustomOfflineDeck: () -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onImportBackupUri: (Uri) -> Unit,
    onBindSyncFolderUri: (Uri) -> Unit = {},
    onUnbindSyncFolder: () -> Unit = {},
    onSetFolderAutoSyncEnabled: (Boolean) -> Unit = {},
    onSyncFolderNow: () -> Unit = {},
    onLoadSampleTestData: () -> Unit,
    onClearAllCards: () -> Unit,
    onSelectWidgetFeedMode: (WidgetFeedMode) -> Unit = {},
    onSelectWidgetVisualStyle: (WidgetVisualStyle) -> Unit = {},
    onSetWidgetRecallMaskEnabled: (Boolean) -> Unit = {},
    onSetWidgetShowKana: (Boolean) -> Unit = {},
    onSetWidgetAutoRotateEnabled: (Boolean) -> Unit = {},
    onRequestPinWidget: () -> Unit = {},
    onRefreshTopicAudioCoverage: () -> Unit = {},
    onStartTopicPackAudioPrecache: (String) -> Unit = {},
    onCancelTopicPackAudioPrecache: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var apiKeyDraft by rememberSaveable { mutableStateOf(uiState.apiKey) }
    var modelDraft by rememberSaveable { mutableStateOf(uiState.modelName) }
    var activeSheet by rememberSaveable { mutableStateOf<SettingsModalSheet?>(null) }
    var isMaintenanceOpen by rememberSaveable { mutableStateOf(false) }
    var showTimePickerDialog by rememberSaveable { mutableStateOf(false) }
    var activeDangerDialog by rememberSaveable { mutableStateOf<SettingsDangerDialog?>(null) }
    var pendingNotificationAction by remember { mutableStateOf<PendingNotificationAction?>(null) }

    LaunchedEffect(uiState.apiKey, uiState.modelName) {
        apiKeyDraft = uiState.apiKey
        modelDraft = uiState.modelName
    }

    LaunchedEffect(uiState.widgetSheetRequestVersion) {
        if (uiState.widgetSheetRequestVersion > 0) {
            isMaintenanceOpen = false
            activeSheet = SettingsModalSheet.WIDGET
        }
    }

    // Intercept system back when the Maintenance sub-page is open before popping the Settings tab
    BackHandler(enabled = isMaintenanceOpen) {
        isMaintenanceOpen = false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        if (granted) {
            when (action) {
                PendingNotificationAction.ENABLE_REMINDER -> onSetReminderEnabled(true)
                PendingNotificationAction.SEND_TEST -> onSendTestReminder()
                null -> Unit
            }
        } else {
            onNotificationPermissionDenied()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            onExportBackupUri(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportBackupUri(uri)
        }
    }

    val importOfflineDeckLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportOfflineDeckUri(uri)
        }
    }

    val importAudioPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportAudioPackUri(uri)
        }
    }

    val bindSyncFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            onBindSyncFolderUri(treeUri)
        }
    }

    fun requestNotificationThenRun(action: PendingNotificationAction) {
        if (ReminderNotificationHelper.hasNotificationPermission(context)) {
            when (action) {
                PendingNotificationAction.ENABLE_REMINDER -> onSetReminderEnabled(true)
                PendingNotificationAction.SEND_TEST -> onSendTestReminder()
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotificationAction = action
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.onFailure {
                pendingNotificationAction = null
                onNotificationPermissionDenied()
            }
        } else {
            onNotificationPermissionDenied()
        }
    }

    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = isMaintenanceOpen,
        transitionSpec = {
            AppMotion.hierarchicalTransform(
                isForward = targetState,
                reducedMotion = reducedMotion,
            )
        },
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
        label = "settings_subpage_transition",
    ) { maintenanceVisible ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (maintenanceVisible) {
                SettingsMaintenanceScreen(
                    uiState = uiState,
                    ttsStatus = ttsStatus,
                    onBack = { isMaintenanceOpen = false },
                    onOpenDeckBrowser = onOpenDeckBrowser,
                    onPrefetchOfflineCards = onPrefetchOfflineCards,
                    onRequestImportOfflineDeck = {
                        runCatching {
                            importOfflineDeckLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }.onFailure {
                            onSystemPickerUnavailable()
                        }
                    },
                    onLoadSampleTestData = onLoadSampleTestData,
                    onSendTestReminderClick = {
                        requestNotificationThenRun(PendingNotificationAction.SEND_TEST)
                    },
                    onRequestClearPrefetchQueue = {
                        activeDangerDialog = SettingsDangerDialog.CLEAR_PREFETCH_QUEUE
                    },
                    onRequestClearTtsCache = {
                        activeDangerDialog = SettingsDangerDialog.CLEAR_TTS_CACHE
                    },
                    onRequestClearCustomDeck = {
                        activeDangerDialog = SettingsDangerDialog.CLEAR_CUSTOM_DECK
                    },
                    onRequestClearAllCards = {
                        activeDangerDialog = SettingsDangerDialog.CLEAR_ALL_CARDS
                    },
                    onRefreshTopicAudioCoverage = onRefreshTopicAudioCoverage,
                    onStartTopicPackAudioPrecache = onStartTopicPackAudioPrecache,
                    onCancelTopicPackAudioPrecache = onCancelTopicPackAudioPrecache,
                )
            } else {
                SettingsHomeContent(
                    uiState = uiState,
                    ttsStatus = ttsStatus,
                    speakingText = speakingText,
                    onOpenAppearanceSheet = { activeSheet = SettingsModalSheet.APPEARANCE },
                    onOpenVoiceSheet = { activeSheet = SettingsModalSheet.VOICE },
                    onTestTtsVoice = onTestTtsVoice,
                    onToggleReminder = { checked ->
                        if (checked) {
                            requestNotificationThenRun(PendingNotificationAction.ENABLE_REMINDER)
                        } else {
                            onSetReminderEnabled(false)
                        }
                    },
                    onOpenTimePicker = { showTimePickerDialog = true },
                    onOpenWidgetSheet = { activeSheet = SettingsModalSheet.WIDGET },
                    onOpenAiConfigSheet = { activeSheet = SettingsModalSheet.AI_CONFIG },
                    onOpenDeckBrowser = { onOpenDeckBrowser(DeckSourceFilter.ALL) },
                    onOpenBackupSheet = { activeSheet = SettingsModalSheet.BACKUP },
                    onOpenMaintenance = { isMaintenanceOpen = true },
                )
            }
        }
    }

    // Sleek ModalBottomSheet Host
    val currentSheet = activeSheet
    if (currentSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            when (currentSheet) {
                SettingsModalSheet.APPEARANCE -> {
                    SettingsAppearanceSheetContent(
                        appLanguage = uiState.appLanguage,
                        themeMode = uiState.themeMode,
                        fontScale = uiState.fontScale,
                        onSelectAppLanguage = onSelectAppLanguage,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectFontScale = onSelectFontScale,
                    )
                }

                SettingsModalSheet.VOICE -> {
                    SettingsVoiceSheetContent(
                        uiState = uiState,
                        ttsStatus = ttsStatus,
                        speakingText = speakingText,
                        onSelectTtsSpeechSpeed = onSelectTtsSpeechSpeed,
                        onSelectTtsPreferredVoice = onSelectTtsPreferredVoice,
                        onSelectTtsPlaybackMode = onSelectTtsPlaybackMode,
                        onSelectGeminiTtsVoice = onSelectGeminiTtsVoice,
                        onTestTtsVoice = onTestTtsVoice,
                        onOpenAiConfig = { activeSheet = SettingsModalSheet.AI_CONFIG },
                        onImportAudioPackClick = {
                            runCatching {
                                importAudioPackLauncher.launch(
                                    arrayOf(
                                        "application/zip",
                                        "application/x-zip-compressed",
                                        "application/octet-stream",
                                        "*/*",
                                    ),
                                )
                            }.onFailure {
                                onSystemPickerUnavailable()
                            }
                        },
                        onRequestClearImportedAudioPack = {
                            activeSheet = null
                            activeDangerDialog = SettingsDangerDialog.CLEAR_IMPORTED_AUDIO_PACK
                        },
                        onRequestClearTtsCache = {
                            activeSheet = null
                            activeDangerDialog = SettingsDangerDialog.CLEAR_TTS_CACHE
                        },
                        onOpenSystemTtsSettings = onOpenSystemTtsSettings,
                    )
                }

                SettingsModalSheet.WIDGET -> {
                    SettingsWidgetSheetContent(
                        uiState = uiState,
                        onSelectFeedMode = onSelectWidgetFeedMode,
                        onSelectVisualStyle = onSelectWidgetVisualStyle,
                        onSetRecallMaskEnabled = onSetWidgetRecallMaskEnabled,
                        onSetShowKana = onSetWidgetShowKana,
                        onSetAutoRotateEnabled = onSetWidgetAutoRotateEnabled,
                        onRequestPinWidget = onRequestPinWidget,
                    )
                }

                SettingsModalSheet.AI_CONFIG -> {
                    SettingsAiConfigSheetContent(
                        savedApiKey = uiState.apiKey,
                        savedModelName = uiState.modelName,
                        apiKeyDraft = apiKeyDraft,
                        modelDraft = modelDraft,
                        isOnline = uiState.isOnline,
                        liveAvailableModels = uiState.liveAvailableModels,
                        isFetchingModels = uiState.isFetchingModels,
                        quotaForModel = uiState::quotaSnapshotFor,
                        onApiKeyDraftChange = { apiKeyDraft = it },
                        onModelDraftChange = { modelDraft = it },
                        onFetchLiveModels = onFetchLiveModels,
                        onUpdateModelDailyLimit = onUpdateModelDailyLimit,
                        onCalibrateModelUsedCount = onCalibrateModelUsedCount,
                        onSaveClick = {
                            val trimmedDraft = apiKeyDraft.trim()
                            if (uiState.apiKey.isNotBlank() && trimmedDraft.isEmpty()) {
                                activeSheet = null
                                activeDangerDialog = SettingsDangerDialog.CLEAR_API_KEY
                            } else {
                                onSaveApiConfig(trimmedDraft, modelDraft)
                                activeSheet = null
                            }
                        },
                    )
                }

                SettingsModalSheet.BACKUP -> {
                    SettingsBackupSheetContent(
                        uiState = uiState,
                        onRequestBindFolder = {
                            runCatching {
                                bindSyncFolderLauncher.launch(null)
                            }.onFailure {
                                onSystemPickerUnavailable()
                            }
                        },
                        onSetFolderAutoSyncEnabled = onSetFolderAutoSyncEnabled,
                        onSyncFolderNow = onSyncFolderNow,
                        onRequestUnbindFolder = {
                            activeSheet = null
                            activeDangerDialog = SettingsDangerDialog.UNBIND_SYNC_FOLDER
                        },
                        onRequestExportBackup = {
                            activeSheet = null
                            val dateStamp = CardJsonCodec.todayDateString().replace("-", "")
                            runCatching {
                                exportLauncher.launch("it_jp_cards_backup_$dateStamp.json")
                            }.onFailure {
                                onSystemPickerUnavailable()
                            }
                        },
                        onRequestImportBackup = {
                            activeSheet = null
                            runCatching {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            }.onFailure {
                                onSystemPickerUnavailable()
                            }
                        },
                    )
                }
            }
        }
    }

    if (showTimePickerDialog) {
        val canScheduleExact = DailyReminderScheduler.canScheduleExactAlarms(context)
        ReminderTimePickerDialog(
            initialHour = uiState.reminderHour,
            initialMinute = uiState.reminderMinute,
            skipWhenCompleted = uiState.reminderSkipWhenCompleted,
            onSetSkipWhenCompleted = onSetReminderSkipWhenCompleted,
            showExactAlarmPrompt = !canScheduleExact,
            onOpenExactAlarmSettings = {
                DailyReminderScheduler.buildExactAlarmSettingsIntent(context)?.let { intent ->
                    runCatching { context.startActivity(intent) }
                }
            },
            onConfirm = { hour, minute ->
                showTimePickerDialog = false
                onSetReminderTime(hour, minute)
                if (!uiState.reminderEnabled && !ReminderNotificationHelper.hasNotificationPermission(context)) {
                    requestNotificationThenRun(PendingNotificationAction.ENABLE_REMINDER)
                }
            },
            onDismiss = { showTimePickerDialog = false },
        )
    }

    SettingsDangerDialogsHost(
        activeDangerDialog = activeDangerDialog,
        uiState = uiState,
        ttsStatus = ttsStatus,
        onDismiss = { activeDangerDialog = null },
        onDismissClearApiKey = {
            activeDangerDialog = null
            apiKeyDraft = uiState.apiKey
        },
        onConfirmClearAllCards = {
            activeDangerDialog = null
            onClearAllCards()
        },
        onConfirmClearCustomDeck = {
            activeDangerDialog = null
            onClearCustomOfflineDeck()
        },
        onConfirmClearPrefetchQueue = {
            activeDangerDialog = null
            onClearPrefetchQueue()
        },
        onConfirmClearTtsCache = {
            activeDangerDialog = null
            onClearTtsAudioCache()
        },
        onConfirmClearImportedAudioPack = {
            activeDangerDialog = null
            onClearImportedAudioPack()
        },
        onConfirmClearApiKey = {
            activeDangerDialog = null
            onSaveApiConfig("", modelDraft)
        },
        onConfirmUnbindSyncFolder = {
            activeDangerDialog = null
            onUnbindSyncFolder()
        },
    )
}

/**
 * Smart compaction for the "Display & Language" home value-echo:
 * - Deduplicates double "System" (e.g. `跟随系统 · 1.0×` instead of `跟随系统 · 1.0× · 跟随系统`).
 * - Shortens system theme label when an explicit language is selected (e.g. `自动 · 1.0× · 日本語`).
 */
internal fun formatDisplayAndLanguageSummary(
    themeMode: AppThemeMode,
    appLanguage: AppLanguage,
    fontScale: ReadingFontScale,
    themeFullLabel: String,
    themeSystemShortLabel: String,
    languageLabel: String,
): String {
    val scaleBadge = if (fontScale == ReadingFontScale.LARGE) "1.16×" else "1.0×"
    if (appLanguage == AppLanguage.SYSTEM) {
        return "$themeFullLabel · $scaleBadge"
    }
    val compactTheme = if (themeMode == AppThemeMode.SYSTEM) themeSystemShortLabel else themeFullLabel
    return "$compactTheme · $scaleBadge · $languageLabel"
}

@Composable
private fun SettingsHomeContent(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    speakingText: String?,
    onOpenAppearanceSheet: () -> Unit,
    onOpenVoiceSheet: () -> Unit,
    onTestTtsVoice: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onOpenTimePicker: () -> Unit,
    onOpenWidgetSheet: () -> Unit,
    onOpenAiConfigSheet: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    onOpenBackupSheet: () -> Unit,
    onOpenMaintenance: () -> Unit,
) {
    val isTestingSample = speakingText == JapaneseTtsManager.SAMPLE_IT_JAPANESE_SENTENCE
    val displaySummary = formatDisplayAndLanguageSummary(
        themeMode = uiState.themeMode,
        appLanguage = uiState.appLanguage,
        fontScale = uiState.fontScale,
        themeFullLabel = stringResource(uiState.themeMode.labelRes()),
        themeSystemShortLabel = stringResource(R.string.theme_mode_system_short),
        languageLabel = stringResource(uiState.appLanguage.segmentLabelRes()),
    )
    val voicePrimaryLabel = if (ttsStatus.importedAudioCount > 0 || ttsStatus.bundledAudioCount > 0) {
        stringResource(R.string.settings_voice_builtin_offline)
    } else {
        ttsStatus.fallbackEngineBadge
    }
    val shortModelLabel = uiState.modelName.removePrefix("gemini-").ifBlank { uiState.modelName }
    val totalDeckPool = uiState.totalBuiltInDeckCount + uiState.totalCustomDeckCount + uiState.prefetchQueueCount
    val maintPrefetchPart = if (uiState.prefetchQueueCount > 0) {
        stringResource(R.string.settings_maint_prefetch_part, uiState.prefetchQueueCount)
    } else {
        null
    }
    val maintCustomPart = if (uiState.totalCustomDeckCount > 0) {
        stringResource(R.string.settings_maint_custom_part, uiState.totalCustomDeckCount)
    } else {
        null
    }
    val maintCachePart = if (ttsStatus.cachedAudioCount > 0) {
        stringResource(R.string.settings_maint_cache_part, ttsStatus.cachedAudioCount)
    } else {
        null
    }
    val maintParts = listOfNotNull(maintPrefetchPart, maintCustomPart, maintCachePart)
    val maintenanceValue = if (maintParts.isNotEmpty()) {
        maintParts.take(2).joinToString(" · ")
    } else {
        stringResource(R.string.settings_maint_default_value)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Slim Single-Row Brand & Mastery Progress Header
        SettingsOverviewHeader(
            totalCards = uiState.allCards.size,
            masteredCards = uiState.totalMasteredCount,
            isOnline = uiState.isOnline,
            isApiConfigured = uiState.apiKey.isNotBlank(),
            onAiStatusClick = onOpenAiConfigSheet,
        )

        // 2. Group 1 — Study Experience (Gestalt: 16dp between groups, 6dp header-to-card)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.settings_group_experience))
            SettingsGroupCard(
                modifier = Modifier.testTag("appearance_settings_card"),
            ) {
                SettingsValueRow(
                    icon = Icons.Rounded.Contrast,
                    title = stringResource(R.string.settings_row_display_language),
                    valueText = displaySummary,
                    onClick = onOpenAppearanceSheet,
                    modifier = Modifier.testTag("appearance_settings_row"),
                )

                SettingsInsetDivider()

                SettingsValueRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = stringResource(R.string.settings_row_voice),
                    valueText = if (isTestingSample) {
                        stringResource(R.string.settings_voice_testing)
                    } else {
                        "$voicePrimaryLabel · ${uiState.ttsSpeechSpeed.rateBadge}"
                    },
                    valueColor = if (isTestingSample) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    trailing = {
                        val view = LocalView.current
                        val testBtnInteraction = remember { MutableInteractionSource() }
                        val testTtsCd = stringResource(R.string.cd_test_tts_voice)
                        // Outer 48dp accessible hit box + inner crisp 30dp circular surface (no double-ring/ripple clipping)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = testBtnInteraction,
                                    indication = androidx.compose.material3.ripple(bounded = false, radius = 20.dp),
                                    role = Role.Button,
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onTestTtsVoice()
                                    },
                                )
                                .semantics { contentDescription = testTtsCd }
                                .testTag("test_tts_voice_button"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isTestingSample) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = 0.55.dp,
                                    color = if (isTestingSample) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
                                    },
                                ),
                                modifier = Modifier
                                    .size(30.dp)
                                    .pressScale(testBtnInteraction, pressedScale = 0.90f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AnimatedContent(
                                        targetState = isTestingSample,
                                        transitionSpec = {
                                            fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                                        },
                                        label = "settings_tts_sample_icon",
                                    ) { speaking ->
                                        if (speaking) {
                                            StationeryAudioWave(
                                                isPlaying = true,
                                                color = MaterialTheme.colorScheme.primary,
                                                size = 14.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onClick = onOpenVoiceSheet,
                    modifier = Modifier.testTag("tts_settings_card"),
                )

                SettingsInsetDivider()

                // Integrated single-row Daily Reminder (Time Pill + Switch) aligned strictly to 54dp rhythm
                SettingsValueRow(
                    icon = if (uiState.reminderEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsNone
                    },
                    title = stringResource(R.string.settings_row_reminder),
                    showChevron = false,
                    trailing = {
                        val view = LocalView.current
                        val timePillInteraction = remember { MutableInteractionSource() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = timePillInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            onOpenTimePicker()
                                        },
                                    )
                                    .testTag("reminder_time_row"),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = 0.55.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    ),
                                    modifier = Modifier.pressScale(timePillInteraction, pressedScale = 0.94f),
                                ) {
                                    Text(
                                        text = DailyReminderScheduler.formatTime(
                                            uiState.reminderHour,
                                            uiState.reminderMinute,
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                        color = if (uiState.reminderEnabled) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                            .testTag("reminder_time_text"),
                                    )
                                }
                            }
                            StationerySwitch(
                                checked = uiState.reminderEnabled,
                                onCheckedChange = onToggleReminder,
                                modifier = Modifier.testTag("daily_reminder_switch"),
                            )
                        }
                    },
                    modifier = Modifier.testTag("daily_reminder_card"),
                )

                SettingsInsetDivider()

                val widgetFeedShort = stringResource(uiState.widgetFeedMode.shortLabelRes())
                val widgetRowValue = if (uiState.activeWidgetCount > 0) {
                    stringResource(R.string.settings_widget_value_added, uiState.activeWidgetCount, widgetFeedShort)
                } else {
                    stringResource(R.string.settings_widget_value_unadded, widgetFeedShort)
                }
                SettingsValueRow(
                    icon = Icons.Rounded.Widgets,
                    title = stringResource(R.string.settings_row_widget),
                    valueText = widgetRowValue,
                    valueDotColor = if (uiState.activeWidgetCount > 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        null
                    },
                    onClick = onOpenWidgetSheet,
                    modifier = Modifier.testTag("widget_settings_row"),
                )
            }
        }

        // 3. Group 2 — AI & Vocabulary Decks
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.settings_group_ai_deck))
            SettingsGroupCard {
                val currentQuota = uiState.currentModelQuota
                val isAiConfigured = uiState.apiKey.isNotBlank()
                val isAiExhausted = isAiConfigured && currentQuota.statusLevel == AiQuotaStatusLevel.EXHAUSTED
                val aiRowValue = when {
                    !isAiConfigured -> stringResource(R.string.settings_value_ai_not_configured)
                    isAiExhausted -> stringResource(R.string.settings_ai_row_exhausted, shortModelLabel)
                    else -> stringResource(
                        R.string.settings_ai_row_value,
                        shortModelLabel,
                        currentQuota.remainingToday,
                        currentQuota.dailyLimit,
                    )
                }
                val aiDotColor = if (isAiConfigured) {
                    quotaStatusAccentColor(currentQuota.statusLevel)
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
                SettingsValueRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = stringResource(R.string.settings_row_ai_engine),
                    valueText = aiRowValue,
                    isMonoValue = isAiConfigured,
                    valueColor = if (isAiExhausted) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    valueDotColor = aiDotColor,
                    onClick = onOpenAiConfigSheet,
                    modifier = Modifier.testTag("api_config_expand_row"),
                )

                SettingsInsetDivider()

                SettingsValueRow(
                    icon = Icons.Rounded.LibraryBooks,
                    title = stringResource(R.string.settings_row_all_decks),
                    valueText = stringResource(
                        R.string.settings_all_decks_value,
                        uiState.totalOfflineAvailableCount,
                        totalDeckPool,
                    ),
                    isMonoValue = true,
                    onClick = onOpenDeckBrowser,
                    modifier = Modifier.testTag("open_deck_browser_button"),
                )
            }
        }

        // 4. Group 3 — Data & Maintenance
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsSectionHeader(title = stringResource(R.string.settings_group_data_maintenance))
            SettingsGroupCard {
                val backupRowValue = when {
                    !uiState.isFolderSyncBound ->
                        stringResource(R.string.settings_backup_local_cards, uiState.allCards.size)
                    uiState.folderSyncStatus == FolderSyncStatus.SYNCING ->
                        stringResource(R.string.settings_folder_sync_row_syncing)
                    uiState.folderSyncStatus == FolderSyncStatus.PERMISSION_LOST ->
                        stringResource(R.string.settings_folder_sync_row_permission_lost)
                    uiState.folderSyncStatus == FolderSyncStatus.ERROR ->
                        stringResource(R.string.settings_folder_sync_row_error)
                    uiState.folderSyncAutoEnabled && uiState.folderSyncLastSyncedAtMillis > 0L ->
                        stringResource(
                            R.string.settings_folder_sync_row_auto_time,
                            formatSyncShortTime(uiState.folderSyncLastSyncedAtMillis),
                        )
                    else -> stringResource(R.string.settings_folder_sync_row_bound)
                }
                val backupDotColor = if (uiState.isFolderSyncBound) {
                    folderSyncStatusColor(uiState.folderSyncStatus)
                } else {
                    null
                }
                SettingsValueRow(
                    icon = Icons.Rounded.SyncAlt,
                    title = stringResource(R.string.settings_row_backup_restore),
                    valueText = backupRowValue,
                    isMonoValue = !uiState.isFolderSyncBound ||
                        (uiState.folderSyncAutoEnabled && uiState.folderSyncLastSyncedAtMillis > 0L),
                    valueDotColor = backupDotColor,
                    onClick = onOpenBackupSheet,
                    modifier = Modifier.testTag("backup_sheet_row"),
                )

                SettingsInsetDivider()

                SettingsValueRow(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.settings_row_advanced_maintenance),
                    valueText = maintenanceValue,
                    onClick = onOpenMaintenance,
                    modifier = Modifier.testTag("advanced_maintenance_row"),
                )
            }
        }

        // Quiet Stationery Colophon
        Text(
            text = stringResource(R.string.settings_colophon_compact),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
            ),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.58f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.dp, bottom = 10.dp),
        )
    }
}

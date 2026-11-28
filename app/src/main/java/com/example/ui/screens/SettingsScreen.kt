package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CardJsonCodec
import com.example.model.AppThemeMode
import com.example.model.DeckSourceFilter
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.reminder.ReminderNotificationHelper
import com.example.tts.TtsEngineStatus
import com.example.ui.components.SettingsOverviewHeader
import com.example.viewmodel.StudyUiState

private enum class PendingNotificationAction {
    ENABLE_REMINDER,
    SEND_TEST,
}

@Composable
fun SettingsScreen(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    speakingText: String?,
    onSaveApiConfig: (apiKey: String, modelName: String) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
    onSelectTtsSpeechSpeed: (TtsSpeechSpeed) -> Unit,
    onSelectTtsPreferredVoice: (String) -> Unit,
    onSelectTtsPlaybackMode: (TtsPlaybackMode) -> Unit,
    onSelectGeminiTtsVoice: (GeminiTtsVoice) -> Unit,
    onTestTtsVoice: () -> Unit,
    onClearTtsAudioCache: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (hour: Int, minute: Int) -> Unit,
    onSendTestReminder: () -> Unit,
    onNotificationPermissionDenied: () -> Unit,
    onPrefetchOfflineCards: () -> Unit,
    onClearPrefetchQueue: () -> Unit,
    onOpenDeckBrowser: (DeckSourceFilter) -> Unit,
    onImportOfflineDeckUri: (Uri) -> Unit,
    onClearCustomOfflineDeck: () -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onImportBackupUri: (Uri) -> Unit,
    onLoadSampleTestData: () -> Unit,
    onClearAllCards: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var apiKeyDraft by rememberSaveable { mutableStateOf(uiState.apiKey) }
    var modelDraft by rememberSaveable { mutableStateOf(uiState.modelName) }
    var isApiEditorExpanded by rememberSaveable { mutableStateOf(uiState.apiKey.isBlank()) }
    var showTimePickerDialog by rememberSaveable { mutableStateOf(false) }
    var activeDangerDialog by rememberSaveable { mutableStateOf<SettingsDangerDialog?>(null) }
    var pendingNotificationAction by remember { mutableStateOf<PendingNotificationAction?>(null) }

    LaunchedEffect(uiState.apiKey, uiState.modelName) {
        apiKeyDraft = uiState.apiKey
        modelDraft = uiState.modelName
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

    fun requestNotificationThenRun(action: PendingNotificationAction) {
        if (ReminderNotificationHelper.hasNotificationPermission(context)) {
            when (action) {
                PendingNotificationAction.ENABLE_REMINDER -> onSetReminderEnabled(true)
                PendingNotificationAction.SEND_TEST -> onSendTestReminder()
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onNotificationPermissionDenied()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Architectural Workspace Overview Banner
            SettingsOverviewHeader(
                totalCards = uiState.allCards.size,
                masteredCards = uiState.totalMasteredCount,
                prefetchCount = uiState.totalOfflineAvailableCount,
                isOnline = uiState.isOnline,
                isApiConfigured = uiState.apiKey.isNotBlank(),
            )

            // 2. AI Engine Group
            SettingsAiEngineSection(
                savedApiKey = uiState.apiKey,
                savedModelName = uiState.modelName,
                apiKeyDraft = apiKeyDraft,
                modelDraft = modelDraft,
                isApiEditorExpanded = isApiEditorExpanded,
                onToggleExpanded = { isApiEditorExpanded = !isApiEditorExpanded },
                onApiKeyDraftChange = { apiKeyDraft = it },
                onModelDraftChange = { modelDraft = it },
                onSaveClick = {
                    val trimmedDraft = apiKeyDraft.trim()
                    if (uiState.apiKey.isNotBlank() && trimmedDraft.isEmpty()) {
                        activeDangerDialog = SettingsDangerDialog.CLEAR_API_KEY
                    } else {
                        onSaveApiConfig(trimmedDraft, modelDraft)
                        if (trimmedDraft.isNotBlank()) {
                            isApiEditorExpanded = false
                        }
                    }
                },
            )

            // 3. Appearance & Reading Experience Group
            SettingsAppearanceSection(
                themeMode = uiState.themeMode,
                fontScale = uiState.fontScale,
                onSelectThemeMode = onSelectThemeMode,
                onSelectFontScale = onSelectFontScale,
            )

            // 3.5. Hybrid Cloud & Native Japanese TTS Group
            SettingsTtsSection(
                uiState = uiState,
                ttsStatus = ttsStatus,
                speakingText = speakingText,
                onSelectTtsSpeechSpeed = onSelectTtsSpeechSpeed,
                onSelectTtsPreferredVoice = onSelectTtsPreferredVoice,
                onSelectTtsPlaybackMode = onSelectTtsPlaybackMode,
                onSelectGeminiTtsVoice = onSelectGeminiTtsVoice,
                onTestTtsVoice = onTestTtsVoice,
                onRequestClearTtsCache = { activeDangerDialog = SettingsDangerDialog.CLEAR_TTS_CACHE },
                onOpenSystemTtsSettings = onOpenSystemTtsSettings,
            )

            // 4. Daily Study Rhythm Group
            SettingsReminderSection(
                reminderEnabled = uiState.reminderEnabled,
                reminderHour = uiState.reminderHour,
                reminderMinute = uiState.reminderMinute,
                onToggleReminder = { checked ->
                    if (checked) {
                        requestNotificationThenRun(PendingNotificationAction.ENABLE_REMINDER)
                    } else {
                        onSetReminderEnabled(false)
                    }
                },
                onOpenTimePicker = { showTimePickerDialog = true },
                onSendTestReminderClick = {
                    requestNotificationThenRun(PendingNotificationAction.SEND_TEST)
                },
            )

            // 5. Offline Large Deck & Commute Prefetch Group
            SettingsOfflineDeckSection(
                uiState = uiState,
                onPrefetchOfflineCards = onPrefetchOfflineCards,
                onOpenDeckBrowser = onOpenDeckBrowser,
                onRequestImportOfflineDeck = {
                    importOfflineDeckLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onRequestClearCustomDeck = { activeDangerDialog = SettingsDangerDialog.CLEAR_CUSTOM_DECK },
                onRequestClearPrefetchQueue = { activeDangerDialog = SettingsDangerDialog.CLEAR_PREFETCH_QUEUE },
            )

            // 6. Local Data, Backup & Sample Deck Group
            SettingsBackupAndDataSection(
                totalCards = uiState.allCards.size,
                onRequestExportBackup = {
                    val dateStamp = CardJsonCodec.todayDateString().replace("-", "")
                    exportLauncher.launch("it_jp_cards_backup_$dateStamp.json")
                },
                onRequestImportBackup = {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onLoadSampleTestData = onLoadSampleTestData,
                onRequestClearAllCards = { activeDangerDialog = SettingsDangerDialog.CLEAR_ALL_CARDS },
            )

            // Quiet Stationery Colophon
            Text(
                text = "IT 日语随身卡 · LOCAL-FIRST · TOKYO STATIONERY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp,
                ),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
            )
        }
    }

    if (showTimePickerDialog) {
        ReminderTimePickerDialog(
            initialHour = uiState.reminderHour,
            initialMinute = uiState.reminderMinute,
            onConfirm = { hour, minute ->
                showTimePickerDialog = false
                onSetReminderTime(hour, minute)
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
        onConfirmClearApiKey = {
            activeDangerDialog = null
            onSaveApiConfig("", modelDraft)
        },
    )
}

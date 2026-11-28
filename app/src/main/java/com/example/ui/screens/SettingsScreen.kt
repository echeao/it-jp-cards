package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CardJsonCodec
import com.example.model.AppThemeMode
import com.example.model.DeckSourceFilter
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
import com.example.tts.JapaneseTtsManager
import com.example.tts.TtsEngineStatus
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsIconBadge
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsOverviewHeader
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState

private enum class PendingNotificationAction {
    ENABLE_REMINDER,
    SEND_TEST,
}

private enum class SettingsDangerDialog {
    CLEAR_ALL_CARDS,
    CLEAR_CUSTOM_DECK,
    CLEAR_PREFETCH_QUEUE,
    CLEAR_TTS_CACHE,
    CLEAR_API_KEY,
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var isApiEditorExpanded by rememberSaveable { mutableStateOf(uiState.apiKey.isBlank()) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var voiceDropdownExpanded by remember { mutableStateOf(false) }
    var geminiVoiceDropdownExpanded by remember { mutableStateOf(false) }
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

    val hasUnsavedApiChanges = apiKeyDraft.trim() != uiState.apiKey.trim() ||
        modelDraft != uiState.modelName
    val apiChevronRotation by animateFloatAsState(
        targetValue = if (isApiEditorExpanded) 180f else 0f,
        animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate),
        label = "api_editor_chevron_rotation",
    )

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

            // 2. AI Engine Group (Collapsible to eliminate form clutter when configured)
            SettingsSectionHeader(
                title = "AI 生成引擎",
                trailing = "GEMINI REST",
            )
            SettingsGroupCard {
                SettingsActionRow(
                    icon = Icons.Rounded.Key,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    title = "Gemini API 与模型",
                    subtitle = if (uiState.apiKey.isNotBlank()) {
                        "${uiState.modelName} · 已配置密钥"
                    } else {
                        "未配置 API Key，点击展开填写"
                    },
                    showChevron = false,
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(apiChevronRotation),
                        )
                    },
                    onClick = { isApiEditorExpanded = !isApiEditorExpanded },
                    modifier = Modifier.testTag("api_config_expand_row"),
                )

                AnimatedVisibility(
                    visible = isApiEditorExpanded,
                    enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SettingsInsetDivider(insetStart = false)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = { apiKeyDraft = it },
                                label = { Text("Gemini API Key") },
                                placeholder = { Text("输入 Google AI Studio API Key") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                visualTransformation = if (showApiKey) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showApiKey = !showApiKey },
                                        modifier = Modifier.testTag("toggle_api_key_visibility_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (showApiKey) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("api_key_input"),
                            )

                            ExposedDropdownMenuBox(
                                expanded = modelDropdownExpanded,
                                onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded },
                            ) {
                                OutlinedTextField(
                                    value = modelDraft,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("生成模型") },
                                    shape = RoundedCornerShape(14.dp),
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = modelDropdownExpanded,
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                        .testTag("model_dropdown"),
                                )
                                ExposedDropdownMenu(
                                    expanded = modelDropdownExpanded,
                                    onDismissRequest = { modelDropdownExpanded = false },
                                ) {
                                    GeminiModelOptions.supportedModels.forEach { model ->
                                        DropdownMenuItem(
                                            text = {
                                                val suffix = if (model == GeminiModelOptions.DEFAULT_MODEL) {
                                                    "（推荐）"
                                                } else {
                                                    ""
                                                }
                                                Text(
                                                    text = "$model$suffix",
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                    ),
                                                )
                                            },
                                            onClick = {
                                                modelDraft = model
                                                modelDropdownExpanded = false
                                            },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "仅存本机私有存储，直连 Gemini API，不经第三方中转。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Button(
                                onClick = {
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("save_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (hasUnsavedApiChanges) "保存配置" else "确认配置")
                            }
                        }
                    }
                }
            }

            // 3. Appearance & Reading Experience Group
            SettingsSectionHeader(
                title = "外观与阅读",
                trailing = "DISPLAY",
            )
            SettingsGroupCard(
                modifier = Modifier.testTag("appearance_settings_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingsIconBadge(
                            icon = Icons.Rounded.Palette,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        )
                        Column {
                            Text(
                                text = "主题外观",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "浅色和纸 / 午夜深蓝",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    StationerySegmentedControl(
                        options = AppThemeMode.entries,
                        selectedOption = uiState.themeMode,
                        labelFor = { it.label },
                        tagFor = { "theme_mode_${it.name.lowercase()}" },
                        onSelect = onSelectThemeMode,
                        modifier = Modifier.testTag("theme_mode_segmented"),
                    )
                }

                SettingsInsetDivider(insetStart = false)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingsIconBadge(
                                icon = Icons.Rounded.FormatSize,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            )
                            Column {
                                Text(
                                    text = "卡片阅读字号",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "等比缩放假名、例句与解析",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = if (uiState.fontScale == ReadingFontScale.LARGE) "Aa · 1.16×" else "Aa · 1.0×",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    StationerySegmentedControl(
                        options = ReadingFontScale.entries,
                        selectedOption = uiState.fontScale,
                        labelFor = { it.label },
                        tagFor = { "font_scale_${it.name.lowercase()}" },
                        onSelect = onSelectFontScale,
                        modifier = Modifier.testTag("font_scale_segmented"),
                    )
                }
            }

            // 3.5. Hybrid Cloud & Native Japanese TTS Group (works even on Chinese-only ROMs)
            val isTestingSample = speakingText == JapaneseTtsManager.SAMPLE_IT_JAPANESE_SENTENCE
            val selectedSystemVoiceDisplay = if (uiState.ttsPreferredVoiceId.isBlank()) {
                "智能优选（${ttsStatus.activeVoiceLabel}）"
            } else {
                ttsStatus.availableVoices
                    .firstOrNull { it.id == uiState.ttsPreferredVoiceId }
                    ?.let { "${it.displayName} · ${it.qualityBadge}" }
                    ?: ttsStatus.activeVoiceLabel
            }

            SettingsSectionHeader(
                title = "日语语音与语感",
                trailing = "NEURAL TTS",
            )
            SettingsGroupCard(
                modifier = Modifier.testTag("tts_settings_card"),
            ) {
                // Active Engine Status + Live Sample Audition
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBadge(
                        icon = Icons.Rounded.RecordVoiceOver,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = ttsStatus.engineLabel,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = ttsStatus.activeVoiceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FilledTonalButton(
                        onClick = onTestTtsVoice,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .testTag("test_tts_voice_button"),
                    ) {
                        Icon(
                            imageVector = if (isTestingSample) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_test_tts_voice),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isTestingSample) "停止" else "试听",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                SettingsInsetDivider(insetStart = false)

                // Voice Engine Mode Selector (Cloud AI Human / Free Cloud / System Native)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "发音引擎方案",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val ttsModeSubtitle = when (uiState.ttsPlaybackMode) {
                            TtsPlaybackMode.AUTO -> if (uiState.apiKey.isNotBlank()) {
                                "优先调用 Gemini 大模型真人发音并永久离线缓存，断网也能秒播"
                            } else {
                                "未配 Key 时暂走免 Key 云端实时朗读（不缓存）；配置 Key 后自动启用大模型真人缓存"
                            }
                            TtsPlaybackMode.CLOUD_FREE -> "免 Key 在线实时朗读标准东京音（仅在线播报，不占用本机离线缓存）"
                            TtsPlaybackMode.SYSTEM_ONLY -> "仅使用本机系统语音引擎（离线可用，需手机已安装日语语音包）"
                        }
                        Text(
                            text = ttsModeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    StationerySegmentedControl(
                        options = TtsPlaybackMode.entries,
                        selectedOption = uiState.ttsPlaybackMode,
                        labelFor = { it.label },
                        tagFor = { "tts_mode_${it.name.lowercase()}" },
                        onSelect = onSelectTtsPlaybackMode,
                        modifier = Modifier.testTag("tts_mode_segmented"),
                    )

                    if (uiState.ttsPlaybackMode == TtsPlaybackMode.AUTO) {
                        ExposedDropdownMenuBox(
                            expanded = geminiVoiceDropdownExpanded,
                            onExpandedChange = { geminiVoiceDropdownExpanded = !geminiVoiceDropdownExpanded },
                        ) {
                            OutlinedTextField(
                                value = uiState.geminiTtsVoice.displayName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Gemini 真人音色（已配 Key 时启用）") },
                                shape = RoundedCornerShape(14.dp),
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                        expanded = geminiVoiceDropdownExpanded,
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("gemini_tts_voice_dropdown"),
                            )
                            ExposedDropdownMenu(
                                expanded = geminiVoiceDropdownExpanded,
                                onDismissRequest = { geminiVoiceDropdownExpanded = false },
                            ) {
                                GeminiTtsVoice.entries.forEach { voice ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = voice.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        onClick = {
                                            onSelectGeminiTtsVoice(voice)
                                            geminiVoiceDropdownExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        if (uiState.apiKey.isBlank()) {
                            Text(
                                text = "提示：尚未填写 Gemini API Key，当前会自动回退至免 Key 云端实时朗读且不进行本地缓存。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }

                SettingsInsetDivider(insetStart = false)

                // Natural Speech Speed Preset Selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Speed,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            )
                            Column {
                                Text(
                                    text = "朗读语速",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "保留原生音高重音，贴近真人节奏",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = uiState.ttsSpeechSpeed.rateBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    StationerySegmentedControl(
                        options = TtsSpeechSpeed.entries,
                        selectedOption = uiState.ttsSpeechSpeed,
                        labelFor = { it.label },
                        tagFor = { "tts_speed_${it.name.lowercase()}" },
                        onSelect = onSelectTtsSpeechSpeed,
                        modifier = Modifier.testTag("tts_speed_segmented"),
                    )
                }

                if (uiState.ttsPlaybackMode == TtsPlaybackMode.SYSTEM_ONLY && ttsStatus.availableVoices.isNotEmpty()) {
                    SettingsInsetDivider(insetStart = false)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = voiceDropdownExpanded,
                            onExpandedChange = { voiceDropdownExpanded = !voiceDropdownExpanded },
                        ) {
                            OutlinedTextField(
                                value = selectedSystemVoiceDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("本机系统日语音色") },
                                shape = RoundedCornerShape(14.dp),
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                        expanded = voiceDropdownExpanded,
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("tts_voice_dropdown"),
                            )
                            ExposedDropdownMenu(
                                expanded = voiceDropdownExpanded,
                                onDismissRequest = { voiceDropdownExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "智能优选（自动选用最自然高清音色）",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    },
                                    onClick = {
                                        onSelectTtsPreferredVoice("")
                                        voiceDropdownExpanded = false
                                    },
                                )
                                ttsStatus.availableVoices.forEach { voice ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${voice.displayName} · ${voice.qualityBadge}",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        },
                                        onClick = {
                                            onSelectTtsPreferredVoice(voice.id)
                                            voiceDropdownExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (ttsStatus.bundledAudioCount > 0) {
                    SettingsInsetDivider()
                    SettingsActionRow(
                        icon = Icons.Rounded.OfflineBolt,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        title = "已内置离线真人语音包",
                        subtitle = "随安装包自带 ${ttsStatus.bundledAudioCount} 条压缩真人日语发音，断网零延迟秒播",
                        showChevron = false,
                        modifier = Modifier.testTag("bundled_audio_pack_status"),
                    )
                }

                AnimatedVisibility(
                    visible = ttsStatus.cachedAudioCount > 0,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column {
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            title = "清空大模型离线语音缓存",
                            subtitle = "已永久缓存 ${ttsStatus.cachedAudioCount} 条大模型真人发音（免 Key 语音不缓存）",
                            onClick = { activeDangerDialog = SettingsDangerDialog.CLEAR_TTS_CACHE },
                            modifier = Modifier.testTag("clear_tts_cache_button"),
                        )
                    }
                }

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.SettingsVoice,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    title = "本机系统语音设置（可选）",
                    subtitle = "若仅用云端真人模式则无需配置本机日语语音包",
                    onClick = onOpenSystemTtsSettings,
                    modifier = Modifier.testTag("open_tts_system_settings_button"),
                )
            }

            // 4. Daily Study Rhythm Group
            SettingsSectionHeader(
                title = "学习节律",
                trailing = "REMINDER",
            )
            SettingsGroupCard(
                modifier = Modifier.testTag("daily_reminder_card"),
            ) {
                SettingsActionRow(
                    icon = if (uiState.reminderEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsNone
                    },
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    title = "每日学习提醒",
                    subtitle = "定时推送，每天 3 分钟保持语感",
                    showChevron = false,
                    trailing = {
                        Switch(
                            checked = uiState.reminderEnabled,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    requestNotificationThenRun(PendingNotificationAction.ENABLE_REMINDER)
                                } else {
                                    onSetReminderEnabled(false)
                                }
                            },
                            modifier = Modifier.testTag("daily_reminder_switch"),
                        )
                    },
                )

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.AccessTime,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    title = "提醒时间",
                    subtitle = "点击调整每日推送时刻",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            ),
                        ) {
                            Text(
                                text = DailyReminderScheduler.formatTime(
                                    uiState.reminderHour,
                                    uiState.reminderMinute,
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("reminder_time_text"),
                            )
                        }
                    },
                    onClick = { showTimePickerDialog = true },
                    modifier = Modifier.testTag("reminder_time_row"),
                )

                AnimatedVisibility(
                    visible = uiState.reminderEnabled,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column {
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.Send,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            title = "发送测试通知",
                            subtitle = "立即验证通知通道与横幅样式",
                            onClick = {
                                requestNotificationThenRun(PendingNotificationAction.SEND_TEST)
                            },
                            modifier = Modifier.testTag("test_reminder_button"),
                        )
                    }
                }
            }

            // 5. Offline Large Deck & Commute Prefetch Group
            SettingsSectionHeader(
                title = "离线大词库与通勤缓冲",
                trailing = "OFFLINE DECK",
            )
            SettingsGroupCard(
                modifier = Modifier.testTag("offline_prefetch_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingsIconBadge(
                            icon = Icons.Rounded.OfflineBolt,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "本地离线词库池",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "已内置 ${uiState.totalBuiltInDeckCount} 张 IT 日语词库，日常优先零流量抽卡（缓冲池 → 自建库 → 内置库）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        FilledTonalButton(
                            onClick = onPrefetchOfflineCards,
                            enabled = uiState.isOnline && uiState.apiKey.isNotBlank() && !uiState.isPrefetchingOffline,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .testTag("prefetch_offline_button"),
                        ) {
                            if (uiState.isPrefetchingOffline) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "缓存中",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "预缓存 5 张",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // 3-column offline inventory metrics bar (tappable to jump straight into Deck Browser)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.BUILTIN) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("builtin_inventory_tile"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${uiState.availableBuiltInCount}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("builtin_remaining_count_text"),
                                )
                                Text(
                                    text = "内置待学/${uiState.totalBuiltInDeckCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.CUSTOM) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_inventory_tile"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${uiState.availableCustomDeckCount}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.testTag("custom_deck_remaining_count_text"),
                                )
                                Text(
                                    text = if (uiState.totalCustomDeckCount > 0) {
                                        "自建待学/${uiState.totalCustomDeckCount}"
                                    } else {
                                        "自建导入库"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.PREFETCH) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("prefetch_inventory_tile"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${uiState.prefetchQueueCount}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("prefetch_queue_count_text"),
                                )
                                Text(
                                    text = "AI 缓冲池",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (!uiState.isOnline || uiState.apiKey.isBlank()) {
                        Text(
                            text = if (!uiState.isOnline) {
                                "当前处于离线状态，仍可随时抽取内置 ${uiState.totalBuiltInDeckCount} 张词库或导入本地 JSON 词库包。"
                            } else {
                                "无需 API Key 即可使用内置 ${uiState.totalBuiltInDeckCount} 张词库；配置 Key 后可解锁 AI 预缓存、原文解析与大模型真人发音缓存。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.LibraryBooks,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    title = "浏览与检索全部词库",
                    subtitle = "查看内置 ${uiState.totalBuiltInDeckCount} 词与自建/缓冲池，随时查重、试听或加入今日学习",
                    onClick = { onOpenDeckBrowser(DeckSourceFilter.ALL) },
                    modifier = Modifier.testTag("open_deck_browser_button"),
                )

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.LibraryAdd,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    title = "导入扩展离线词库（JSON）",
                    subtitle = if (uiState.totalCustomDeckCount > 0) {
                        "已导入 ${uiState.totalCustomDeckCount} 张（待学 ${uiState.availableCustomDeckCount} 张），不污染已学历史"
                    } else {
                        "已内置 ${uiState.totalBuiltInDeckCount} 张词卡；还可继续导入自定义 JSON 词库扩充待学池"
                    },
                    onClick = {
                        importOfflineDeckLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier.testTag("import_offline_deck_button"),
                )

                AnimatedVisibility(
                    visible = uiState.totalCustomDeckCount > 0,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column {
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconTint = MaterialTheme.colorScheme.error,
                            iconContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            title = "清空自建离线词库",
                            titleColor = MaterialTheme.colorScheme.error,
                            subtitle = "移除已导入的 ${uiState.totalCustomDeckCount} 张自建待学词卡（不影响已学历史）",
                            onClick = { activeDangerDialog = SettingsDangerDialog.CLEAR_CUSTOM_DECK },
                            modifier = Modifier.testTag("clear_custom_deck_button"),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = uiState.prefetchQueueCount > 0,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column {
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteSweep,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            title = "清空通勤缓冲池",
                            subtitle = "移除待抽取的 ${uiState.prefetchQueueCount} 张 AI 预缓存卡片",
                            onClick = { activeDangerDialog = SettingsDangerDialog.CLEAR_PREFETCH_QUEUE },
                            modifier = Modifier.testTag("clear_prefetch_queue_button"),
                        )
                    }
                }
            }

            // 6. Local Data, Backup & Sample Deck Group
            SettingsSectionHeader(
                title = "数据、备份与示例",
                trailing = "LOCAL JSON",
            )
            SettingsGroupCard(
                modifier = Modifier.testTag("sample_data_card"),
            ) {
                SettingsActionRow(
                    icon = Icons.Rounded.FileUpload,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    title = "导出 JSON 备份",
                    subtitle = "备份全部 ${uiState.allCards.size} 张卡片（含掌握状态与收藏）",
                    onClick = {
                        val dateStamp = CardJsonCodec.todayDateString().replace("-", "")
                        exportLauncher.launch("it_jp_cards_backup_$dateStamp.json")
                    },
                    modifier = Modifier.testTag("export_json_button"),
                )

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.FileDownload,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    title = "导入 JSON 并合并",
                    subtitle = "按 ID 与词条智能去重，不覆盖现有记录",
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier.testTag("import_json_button"),
                )

                SettingsInsetDivider()

                SettingsActionRow(
                    icon = Icons.Rounded.Science,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    title = "一键载入 16 张示例词卡",
                    subtitle = "覆盖四大职场场景与近 7 日学习趋势数据",
                    onClick = onLoadSampleTestData,
                    modifier = Modifier.testTag("load_sample_data_button"),
                )

                AnimatedVisibility(
                    visible = uiState.allCards.isNotEmpty(),
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140)) +
                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column {
                        SettingsInsetDivider()
                        SettingsActionRow(
                            icon = Icons.Rounded.DeleteOutline,
                            iconTint = MaterialTheme.colorScheme.error,
                            iconContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            title = "清空全部本地卡片",
                            titleColor = MaterialTheme.colorScheme.error,
                            subtitle = "永久删除当前本地保存的 ${uiState.allCards.size} 张词卡",
                            onClick = { activeDangerDialog = SettingsDangerDialog.CLEAR_ALL_CARDS },
                            modifier = Modifier.testTag("clear_all_cards_button"),
                        )
                    }
                }
            }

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

    when (activeDangerDialog) {
        SettingsDangerDialog.CLEAR_ALL_CARDS -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CRITICAL,
                title = "清空全部本地卡片？",
                description = "将永久移除本地学习记录与复习进度，此操作无法撤销。建议操作前先点击上方「导出 JSON 备份」。",
                impactPoints = listOf(
                    "永久删除全部 ${uiState.allCards.size} 张已学词卡（含 ${uiState.totalMasteredCount} 张已掌握、${uiState.favoriteCards.size} 张收藏）",
                    "7 日学习趋势记录将被重置归零",
                    "内置 ${uiState.totalBuiltInDeckCount} 张离线词库与自建词库不受影响，可重新抽取",
                ),
                acknowledgeText = "我已确认永久删除全部 ${uiState.allCards.size} 张卡片且无法恢复",
                confirmLabel = "确认清空",
                dialogTestTag = "clear_all_cards_dialog",
                confirmButtonTestTag = "confirm_clear_all_cards_button",
                onConfirm = {
                    activeDangerDialog = null
                    onClearAllCards()
                },
                onDismiss = { activeDangerDialog = null },
            )
        }

        SettingsDangerDialog.CLEAR_CUSTOM_DECK -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CRITICAL,
                title = "清空自建离线词库？",
                description = "将删除通过 JSON 导入的外部离线词库池，清空后需重新选择文件导入。",
                impactPoints = listOf(
                    "移除 ${uiState.totalCustomDeckCount} 张自建待学词卡（其中未学 ${uiState.availableCustomDeckCount} 张）",
                    "已抽到主列表的历史卡片与内置 ${uiState.totalBuiltInDeckCount} 张词库不受影响",
                ),
                confirmLabel = "确认清空",
                dialogTestTag = "clear_custom_deck_dialog",
                confirmButtonTestTag = "confirm_clear_custom_deck_button",
                onConfirm = {
                    activeDangerDialog = null
                    onClearCustomOfflineDeck()
                },
                onDismiss = { activeDangerDialog = null },
            )
        }

        SettingsDangerDialog.CLEAR_PREFETCH_QUEUE -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = "清空 AI 通勤缓冲池？",
                description = "将清空已联网预拉取的待学 AI 卡片，重新预缓存会再次消耗 Gemini API 配额。",
                impactPoints = listOf(
                    "移除 ${uiState.prefetchQueueCount} 张待抽取的 AI 预缓存卡片",
                    "不影响已学历史卡片与本地内置离线词库",
                ),
                confirmLabel = "确认清空",
                dialogTestTag = "clear_prefetch_queue_dialog",
                confirmButtonTestTag = "confirm_clear_prefetch_queue_button",
                onConfirm = {
                    activeDangerDialog = null
                    onClearPrefetchQueue()
                },
                onDismiss = { activeDangerDialog = null },
            )
        }

        SettingsDangerDialog.CLEAR_TTS_CACHE -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = "清空大模型离线语音缓存？",
                description = "将删除已保存到本机磁盘的 Gemini 真人日语音频，释放存储空间。",
                impactPoints = listOf(
                    "删除 ${ttsStatus.cachedAudioCount} 条已缓存的大模型真人日语 WAV 音频",
                    "清空后再次朗读这些词条需联网并重新调用 Gemini TTS 生成",
                ),
                confirmLabel = "确认清空",
                dialogTestTag = "clear_tts_cache_dialog",
                confirmButtonTestTag = "confirm_clear_tts_cache_button",
                onConfirm = {
                    activeDangerDialog = null
                    onClearTtsAudioCache()
                },
                onDismiss = { activeDangerDialog = null },
            )
        }

        SettingsDangerDialog.CLEAR_API_KEY -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = "清除已保存的 API Key？",
                description = "输入框当前为空，确认后将移除本机已保存的 Gemini API Key。",
                impactPoints = listOf(
                    "「粘贴原文精解」、AI 预缓存与 Gemini 真人语音将暂停使用",
                    "本地内置 ${uiState.totalBuiltInDeckCount} 张离线词库与免 Key 云端语音仍可正常使用",
                ),
                confirmLabel = "确认清除",
                dialogTestTag = "clear_api_key_dialog",
                confirmButtonTestTag = "confirm_clear_api_key_button",
                onConfirm = {
                    activeDangerDialog = null
                    onSaveApiConfig("", modelDraft)
                },
                onDismiss = {
                    activeDangerDialog = null
                    apiKeyDraft = uiState.apiKey
                },
            )
        }

        null -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reminder_time_picker_dialog"),
        title = {
            Text(
                text = "选择每日提醒时间",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = timePickerState)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag("confirm_reminder_time_button"),
            ) {
                Text("确定")
            }
        },
    )
}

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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Send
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
import com.example.model.GeminiModelOptions
import com.example.model.ReadingFontScale
import com.example.reminder.DailyReminderScheduler
import com.example.reminder.ReminderNotificationHelper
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: StudyUiState,
    onSaveApiConfig: (apiKey: String, modelName: String) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (hour: Int, minute: Int) -> Unit,
    onSendTestReminder: () -> Unit,
    onNotificationPermissionDenied: () -> Unit,
    onPrefetchOfflineCards: () -> Unit,
    onClearPrefetchQueue: () -> Unit,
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
    var showTimePickerDialog by rememberSaveable { mutableStateOf(false) }
    var showClearCardsDialog by rememberSaveable { mutableStateOf(false) }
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
                prefetchCount = uiState.prefetchQueueCount,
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
                                    onSaveApiConfig(apiKeyDraft, modelDraft)
                                    if (apiKeyDraft.isNotBlank()) {
                                        isApiEditorExpanded = false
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

            // 5. Offline Commute Prefetch Group
            SettingsSectionHeader(
                title = "离线与通勤缓冲",
                trailing = "OFFLINE POOL",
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
                                text = "通勤离线缓冲池",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "断网优先从缓冲池秒级抽卡，不足时以内置库补齐",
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

                    // Compact dual inventory bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "AI 缓冲池",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${uiState.prefetchQueueCount} 张",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("prefetch_queue_count_text"),
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "内置精选剩余",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${uiState.availableBuiltInCount} 张",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("builtin_remaining_count_text"),
                                )
                            }
                        }
                    }

                    if (!uiState.isOnline || uiState.apiKey.isBlank()) {
                        Text(
                            text = if (!uiState.isOnline) {
                                "当前处于离线状态，联网后可预缓存 AI 卡片。"
                            } else {
                                "请先在上方配置 Gemini API Key 以启用 AI 离线预缓存。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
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
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            title = "清空通勤缓冲池",
                            subtitle = "移除待抽取的 ${uiState.prefetchQueueCount} 张预缓存卡片",
                            onClick = onClearPrefetchQueue,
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
                    subtitle = "备份全部 ${uiState.allCards.size} 张卡片（含掌握状态）",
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
                            subtitle = "删除当前本地保存的 ${uiState.allCards.size} 张词卡",
                            onClick = { showClearCardsDialog = true },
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

    if (showClearCardsDialog) {
        AlertDialog(
            onDismissRequest = { showClearCardsDialog = false },
            modifier = Modifier.testTag("clear_all_cards_dialog"),
            title = { Text("清空全部本地卡片？") },
            text = {
                Text("将删除当前本地保存的 ${uiState.allCards.size} 张学习卡片（建议先导出 JSON 备份）。清空后可随时重新一键载入示例词卡。")
            },
            dismissButton = {
                TextButton(onClick = { showClearCardsDialog = false }) {
                    Text("取消")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCardsDialog = false
                        onClearAllCards()
                    },
                    modifier = Modifier.testTag("confirm_clear_all_cards_button"),
                ) {
                    Text(
                        text = "确认清空",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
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

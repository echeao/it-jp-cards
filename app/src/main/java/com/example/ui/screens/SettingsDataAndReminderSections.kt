package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeckSourceFilter
import com.example.tts.TtsEngineStatus
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState

internal enum class SettingsDangerDialog {
    CLEAR_ALL_CARDS,
    CLEAR_CUSTOM_DECK,
    CLEAR_PREFETCH_QUEUE,
    CLEAR_TTS_CACHE,
    CLEAR_API_KEY,
}

@Composable
internal fun SettingsMaintenanceScreen(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    onBack: () -> Unit,
    onOpenDeckBrowser: (DeckSourceFilter) -> Unit,
    onPrefetchOfflineCards: () -> Unit,
    onRequestImportOfflineDeck: () -> Unit,
    onLoadSampleTestData: () -> Unit,
    onSendTestReminderClick: () -> Unit,
    onRequestClearPrefetchQueue: () -> Unit,
    onRequestClearTtsCache: () -> Unit,
    onRequestClearCustomDeck: () -> Unit,
    onRequestClearAllCards: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val canPrefetch = uiState.isOnline && uiState.apiKey.isNotBlank() && !uiState.isPrefetchingOffline
    val hasDangerActions = uiState.prefetchQueueCount > 0 ||
        ttsStatus.cachedAudioCount > 0 ||
        uiState.totalCustomDeckCount > 0 ||
        uiState.allCards.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_maintenance_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            // Compact stationery sub-page top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onBack()
                    },
                    interactionSource = backInteraction,
                    modifier = Modifier
                        .pressScale(backInteraction, pressedScale = 0.90f)
                        .testTag("maintenance_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_settings),
                    )
                }
                Text(
                    text = "高级与数据维护",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Offline Decks & Prefetch
                SettingsSectionHeader(title = "离线词库与缓冲")
                SettingsGroupCard(
                    modifier = Modifier.testTag("offline_prefetch_card"),
                ) {
                    // Compact 3-column tappable inventory strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MaintenanceInventoryTile(
                            count = uiState.availableBuiltInCount,
                            label = "内置/${uiState.totalBuiltInDeckCount}",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            countTestTag = "builtin_remaining_count_text",
                            tileTestTag = "builtin_inventory_tile",
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.BUILTIN) },
                            modifier = Modifier.weight(1f),
                        )
                        MaintenanceInventoryTile(
                            count = uiState.availableCustomDeckCount,
                            label = if (uiState.totalCustomDeckCount > 0) {
                                "自建/${uiState.totalCustomDeckCount}"
                            } else {
                                "自建库"
                            },
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            countTestTag = "custom_deck_remaining_count_text",
                            tileTestTag = "custom_inventory_tile",
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.CUSTOM) },
                            modifier = Modifier.weight(1f),
                        )
                        MaintenanceInventoryTile(
                            count = uiState.prefetchQueueCount,
                            label = "AI 缓冲",
                            accentColor = MaterialTheme.colorScheme.primary,
                            countTestTag = "prefetch_queue_count_text",
                            tileTestTag = "prefetch_inventory_tile",
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.PREFETCH) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    SettingsInsetDivider(insetStart = false)

                    SettingsValueRow(
                        icon = Icons.Rounded.OfflineBolt,
                        title = "预缓存 AI 卡片",
                        valueText = when {
                            uiState.isPrefetchingOffline -> null
                            !uiState.isOnline -> "离线"
                            uiState.apiKey.isBlank() -> "需配 Key"
                            else -> null
                        },
                        showChevron = false,
                        trailing = {
                            val prefetchInteraction = remember { MutableInteractionSource() }
                            FilledTonalButton(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onPrefetchOfflineCards()
                                },
                                enabled = canPrefetch,
                                interactionSource = prefetchInteraction,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .pressScale(prefetchInteraction, pressedScale = 0.94f, enabled = canPrefetch)
                                    .testTag("prefetch_offline_button"),
                            ) {
                                if (uiState.isPrefetchingOffline) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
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
                                        modifier = Modifier.size(14.dp),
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
                        },
                    )

                    SettingsInsetDivider()

                    SettingsValueRow(
                        icon = Icons.Rounded.LibraryAdd,
                        title = "导入扩展词库",
                        valueText = if (uiState.totalCustomDeckCount > 0) {
                            "${uiState.totalCustomDeckCount} 张"
                        } else {
                            "JSON"
                        },
                        isMonoValue = uiState.totalCustomDeckCount > 0,
                        onClick = onRequestImportOfflineDeck,
                        modifier = Modifier.testTag("import_offline_deck_button"),
                    )
                }

                // 2. Tools & Utilities
                SettingsSectionHeader(title = "工具与调试")
                SettingsGroupCard(
                    modifier = Modifier.testTag("sample_data_card"),
                ) {
                    SettingsValueRow(
                        icon = Icons.Rounded.Science,
                        title = "载入示例词卡",
                        valueText = "16 张",
                        isMonoValue = true,
                        onClick = onLoadSampleTestData,
                        modifier = Modifier.testTag("load_sample_data_button"),
                    )
                    SettingsInsetDivider()
                    SettingsValueRow(
                        icon = Icons.Rounded.Send,
                        title = "发送测试通知",
                        valueText = "验证通道",
                        onClick = onSendTestReminderClick,
                        modifier = Modifier.testTag("test_reminder_button"),
                    )
                }

                // 3. Cleanup & Reset (Danger Zone — strictly conditional with smooth collapse)
                AnimatedVisibility(
                    visible = hasDangerActions,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(240, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                        shrinkVertically(tween(200, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsSectionHeader(title = "清理与重置")
                        SettingsGroupCard(
                            modifier = Modifier.testTag("maintenance_danger_zone_card"),
                        ) {
                            var hasPreviousRow = false

                            if (uiState.prefetchQueueCount > 0) {
                                SettingsValueRow(
                                    icon = Icons.Rounded.DeleteSweep,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    title = "清空 AI 缓冲池",
                                    valueText = "${uiState.prefetchQueueCount} 张",
                                    isMonoValue = true,
                                    onClick = onRequestClearPrefetchQueue,
                                    modifier = Modifier.testTag("clear_prefetch_queue_button"),
                                )
                                hasPreviousRow = true
                            }

                            if (ttsStatus.cachedAudioCount > 0) {
                                if (hasPreviousRow) SettingsInsetDivider()
                                SettingsValueRow(
                                    icon = Icons.Rounded.DeleteSweep,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    title = "清空大模型语音缓存",
                                    valueText = "${ttsStatus.cachedAudioCount} 条",
                                    isMonoValue = true,
                                    onClick = onRequestClearTtsCache,
                                    modifier = Modifier.testTag("clear_tts_cache_button"),
                                )
                                hasPreviousRow = true
                            }

                            if (uiState.totalCustomDeckCount > 0) {
                                if (hasPreviousRow) SettingsInsetDivider()
                                SettingsValueRow(
                                    icon = Icons.Rounded.DeleteSweep,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    iconContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                    title = "清空自建词库",
                                    titleColor = MaterialTheme.colorScheme.error,
                                    valueText = "${uiState.totalCustomDeckCount} 张",
                                    isMonoValue = true,
                                    valueColor = MaterialTheme.colorScheme.error,
                                    onClick = onRequestClearCustomDeck,
                                    modifier = Modifier.testTag("clear_custom_deck_button"),
                                )
                                hasPreviousRow = true
                            }

                            if (uiState.allCards.isNotEmpty()) {
                                if (hasPreviousRow) SettingsInsetDivider()
                                SettingsValueRow(
                                    icon = Icons.Rounded.DeleteOutline,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    iconContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                    title = "清空全部本地卡片",
                                    titleColor = MaterialTheme.colorScheme.error,
                                    valueText = "${uiState.allCards.size} 张",
                                    isMonoValue = true,
                                    valueColor = MaterialTheme.colorScheme.error,
                                    onClick = onRequestClearAllCards,
                                    modifier = Modifier.testTag("clear_all_cards_button"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceInventoryTile(
    count: Int,
    label: String,
    accentColor: androidx.compose.ui.graphics.Color,
    countTestTag: String,
    tileTestTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.95f)
            .testTag(tileTestTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = accentColor,
                modifier = Modifier.testTag(countTestTag),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SettingsDangerDialogsHost(
    activeDangerDialog: SettingsDangerDialog?,
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    onDismiss: () -> Unit,
    onDismissClearApiKey: () -> Unit,
    onConfirmClearAllCards: () -> Unit,
    onConfirmClearCustomDeck: () -> Unit,
    onConfirmClearPrefetchQueue: () -> Unit,
    onConfirmClearTtsCache: () -> Unit,
    onConfirmClearApiKey: () -> Unit,
) {
    when (activeDangerDialog) {
        SettingsDangerDialog.CLEAR_ALL_CARDS -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CRITICAL,
                title = "清空全部本地卡片？",
                description = "将永久移除本地学习记录与复习进度，此操作无法撤销。建议操作前先导出 JSON 备份。",
                impactPoints = listOf(
                    "永久删除全部 ${uiState.allCards.size} 张已学词卡（含 ${uiState.totalMasteredCount} 张已掌握、${uiState.favoriteCards.size} 张收藏）",
                    "7 日学习趋势记录将被重置归零",
                    "内置 ${uiState.totalBuiltInDeckCount} 张离线词库与自建词库不受影响，可重新抽取",
                ),
                acknowledgeText = "我已确认永久删除全部 ${uiState.allCards.size} 张卡片且无法恢复",
                confirmLabel = "确认清空",
                dialogTestTag = "clear_all_cards_dialog",
                confirmButtonTestTag = "confirm_clear_all_cards_button",
                onConfirm = onConfirmClearAllCards,
                onDismiss = onDismiss,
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
                onConfirm = onConfirmClearCustomDeck,
                onDismiss = onDismiss,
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
                onConfirm = onConfirmClearPrefetchQueue,
                onDismiss = onDismiss,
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
                onConfirm = onConfirmClearTtsCache,
                onDismiss = onDismiss,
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
                onConfirm = onConfirmClearApiKey,
                onDismiss = onDismissClearApiKey,
            )
        }

        null -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderTimePickerDialog(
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

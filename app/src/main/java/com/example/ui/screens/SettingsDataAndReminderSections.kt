package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DeckSourceFilter
import com.example.reminder.DailyReminderScheduler
import com.example.tts.TtsEngineStatus
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsIconBadge
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSectionHeader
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
internal fun SettingsReminderSection(
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onToggleReminder: (Boolean) -> Unit,
    onOpenTimePicker: () -> Unit,
    onSendTestReminderClick: () -> Unit,
) {
    SettingsSectionHeader(
        title = "学习节律",
        trailing = "REMINDER",
    )
    SettingsGroupCard(
        modifier = Modifier.testTag("daily_reminder_card"),
    ) {
        SettingsActionRow(
            icon = if (reminderEnabled) {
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
                    checked = reminderEnabled,
                    onCheckedChange = onToggleReminder,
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
                            reminderHour,
                            reminderMinute,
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
            onClick = onOpenTimePicker,
            modifier = Modifier.testTag("reminder_time_row"),
        )

        AnimatedVisibility(
            visible = reminderEnabled,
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
                    onClick = onSendTestReminderClick,
                    modifier = Modifier.testTag("test_reminder_button"),
                )
            }
        }
    }
}

@Composable
internal fun SettingsOfflineDeckSection(
    uiState: StudyUiState,
    onPrefetchOfflineCards: () -> Unit,
    onOpenDeckBrowser: (DeckSourceFilter) -> Unit,
    onRequestImportOfflineDeck: () -> Unit,
    onRequestClearCustomDeck: () -> Unit,
    onRequestClearPrefetchQueue: () -> Unit,
) {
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
            onClick = onRequestImportOfflineDeck,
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
                    onClick = onRequestClearCustomDeck,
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
                    onClick = onRequestClearPrefetchQueue,
                    modifier = Modifier.testTag("clear_prefetch_queue_button"),
                )
            }
        }
    }
}

@Composable
internal fun SettingsBackupAndDataSection(
    totalCards: Int,
    onRequestExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit,
    onLoadSampleTestData: () -> Unit,
    onRequestClearAllCards: () -> Unit,
) {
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
            subtitle = "备份全部 $totalCards 张卡片（含掌握状态与收藏）",
            onClick = onRequestExportBackup,
            modifier = Modifier.testTag("export_json_button"),
        )

        SettingsInsetDivider()

        SettingsActionRow(
            icon = Icons.Rounded.FileDownload,
            iconTint = MaterialTheme.colorScheme.primary,
            iconContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            title = "导入 JSON 并合并",
            subtitle = "按 ID 与词条智能去重，不覆盖现有记录",
            onClick = onRequestImportBackup,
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
            visible = totalCards > 0,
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
                    subtitle = "永久删除当前本地保存的 $totalCards 张词卡",
                    onClick = onRequestClearAllCards,
                    modifier = Modifier.testTag("clear_all_cards_button"),
                )
            }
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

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
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySwitch
import com.example.ui.components.TopicAudioPrecacheCard
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState

internal enum class SettingsDangerDialog {
    CLEAR_ALL_CARDS,
    CLEAR_CUSTOM_DECK,
    CLEAR_PREFETCH_QUEUE,
    CLEAR_TTS_CACHE,
    CLEAR_IMPORTED_AUDIO_PACK,
    CLEAR_API_KEY,
    UNBIND_SYNC_FOLDER,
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
    onRefreshTopicAudioCoverage: () -> Unit = {},
    onStartTopicPackAudioPrecache: (String) -> Unit = {},
    onCancelTopicPackAudioPrecache: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val canPrefetch = uiState.isOnline && uiState.apiKey.isNotBlank() && !uiState.isPrefetchingOffline
    val hasDangerActions = uiState.prefetchQueueCount > 0 ||
        ttsStatus.cachedAudioCount > 0 ||
        uiState.totalCustomDeckCount > 0 ||
        uiState.allCards.isNotEmpty()

    LaunchedEffect(Unit) {
        onRefreshTopicAudioCoverage()
    }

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
                    text = stringResource(R.string.settings_row_advanced_maintenance),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Offline Decks & Prefetch
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionHeader(title = stringResource(R.string.settings_maint_offline_section))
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
                            label = stringResource(R.string.settings_maint_tile_builtin, uiState.totalBuiltInDeckCount),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            countTestTag = "builtin_remaining_count_text",
                            tileTestTag = "builtin_inventory_tile",
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.BUILTIN) },
                            modifier = Modifier.weight(1f),
                        )
                        MaintenanceInventoryTile(
                            count = uiState.availableCustomDeckCount,
                            label = if (uiState.totalCustomDeckCount > 0) {
                                stringResource(R.string.settings_maint_tile_custom, uiState.totalCustomDeckCount)
                            } else {
                                stringResource(R.string.deck_origin_custom)
                            },
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            countTestTag = "custom_deck_remaining_count_text",
                            tileTestTag = "custom_inventory_tile",
                            onClick = { onOpenDeckBrowser(DeckSourceFilter.CUSTOM) },
                            modifier = Modifier.weight(1f),
                        )
                        MaintenanceInventoryTile(
                            count = uiState.prefetchQueueCount,
                            label = stringResource(R.string.settings_maint_tile_prefetch),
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
                        title = stringResource(R.string.settings_maint_prefetch_row),
                        valueText = when {
                            uiState.isPrefetchingOffline -> null
                            !uiState.isOnline -> stringResource(R.string.settings_status_offline)
                            uiState.apiKey.isBlank() -> stringResource(R.string.settings_maint_need_key)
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
                                        text = stringResource(R.string.settings_maint_prefetching),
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
                                        text = stringResource(
                                            R.string.settings_maint_prefetch_dynamic,
                                            uiState.effectivePrefetchCount,
                                        ),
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
                        title = stringResource(R.string.settings_maint_import_ext_deck),
                        valueText = if (uiState.totalCustomDeckCount > 0) {
                            stringResource(R.string.unit_cards, uiState.totalCustomDeckCount)
                        } else {
                            "JSON"
                        },
                        isMonoValue = uiState.totalCustomDeckCount > 0,
                        onClick = onRequestImportOfflineDeck,
                        modifier = Modifier.testTag("import_offline_deck_button"),
                    )
                    }
                }

                // 1.5 Topic Pack On-Demand Gemini TTS Pre-Caching (Option B)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionHeader(title = stringResource(R.string.settings_maint_group_topic_audio))
                    TopicAudioPrecacheCard(
                        packs = uiState.topicAudioPacks,
                        isLoadingPacks = uiState.isLoadingTopicAudioPacks,
                        activeProgress = uiState.audioPackPrecache,
                        geminiVoice = uiState.geminiTtsVoice,
                        isOnline = uiState.isOnline,
                        isApiConfigured = uiState.apiKey.isNotBlank(),
                        onRefreshCoverage = onRefreshTopicAudioCoverage,
                        onStartPrecachePack = onStartTopicPackAudioPrecache,
                        onCancelPrecache = onCancelTopicPackAudioPrecache,
                    )
                }

                // 2. Tools & Utilities
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSectionHeader(title = stringResource(R.string.settings_maint_tools_section))
                    SettingsGroupCard(
                        modifier = Modifier.testTag("sample_data_card"),
                    ) {
                        SettingsValueRow(
                            icon = Icons.Rounded.Science,
                            title = stringResource(R.string.settings_maint_load_sample),
                            valueText = stringResource(R.string.unit_cards, 16),
                            isMonoValue = true,
                            onClick = onLoadSampleTestData,
                            modifier = Modifier.testTag("load_sample_data_button"),
                        )
                        SettingsInsetDivider()
                        SettingsValueRow(
                            icon = Icons.Rounded.Send,
                            title = stringResource(R.string.settings_maint_send_test_notify),
                            valueText = stringResource(R.string.settings_maint_verify_channel),
                            onClick = onSendTestReminderClick,
                            modifier = Modifier.testTag("test_reminder_button"),
                        )
                    }
                }

                // 3. Cleanup & Reset (Danger Zone — strictly conditional with smooth collapse)
                AnimatedVisibility(
                    visible = hasDangerActions,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(240, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                        shrinkVertically(tween(200, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingsSectionHeader(title = stringResource(R.string.settings_maint_danger_section))
                        SettingsGroupCard(
                            modifier = Modifier.testTag("maintenance_danger_zone_card"),
                        ) {
                            var hasPreviousRow = false

                            if (uiState.prefetchQueueCount > 0) {
                                SettingsValueRow(
                                    icon = Icons.Rounded.DeleteSweep,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                    title = stringResource(R.string.settings_maint_clear_prefetch),
                                    valueText = stringResource(R.string.unit_cards, uiState.prefetchQueueCount),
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
                                    title = stringResource(R.string.settings_voice_clear_ai_cache_title),
                                    valueText = stringResource(R.string.settings_voice_cache_count_unit, ttsStatus.cachedAudioCount),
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
                                    title = stringResource(R.string.settings_deck_clear_custom),
                                    titleColor = MaterialTheme.colorScheme.error,
                                    valueText = stringResource(R.string.unit_cards, uiState.totalCustomDeckCount),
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
                                    title = stringResource(R.string.settings_maint_clear_all_cards),
                                    titleColor = MaterialTheme.colorScheme.error,
                                    valueText = stringResource(R.string.unit_cards, uiState.allCards.size),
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
    onConfirmClearImportedAudioPack: () -> Unit = {},
    onConfirmClearApiKey: () -> Unit,
    onConfirmUnbindSyncFolder: () -> Unit = {},
) {
    when (activeDangerDialog) {
        SettingsDangerDialog.CLEAR_ALL_CARDS -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CRITICAL,
                title = stringResource(R.string.dialog_clear_all_title),
                description = stringResource(R.string.dialog_clear_all_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_all_impact_1, uiState.allCards.size),
                    stringResource(R.string.dialog_clear_all_impact_2, uiState.favoriteCards.size),
                    stringResource(R.string.dialog_clear_all_impact_3),
                ),
                acknowledgeText = stringResource(R.string.dialog_clear_all_ack),
                confirmLabel = stringResource(R.string.settings_backup_clear_all_confirm),
                dialogTestTag = "clear_all_cards_dialog",
                confirmButtonTestTag = "confirm_clear_all_cards_button",
                onConfirm = onConfirmClearAllCards,
                onDismiss = onDismiss,
            )
        }

        SettingsDangerDialog.CLEAR_CUSTOM_DECK -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CRITICAL,
                title = stringResource(R.string.dialog_clear_custom_title),
                description = stringResource(R.string.dialog_clear_custom_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_custom_impact_1, uiState.totalCustomDeckCount),
                    stringResource(R.string.dialog_clear_custom_impact_2),
                ),
                confirmLabel = stringResource(R.string.settings_deck_clear_custom_confirm),
                dialogTestTag = "clear_custom_deck_dialog",
                confirmButtonTestTag = "confirm_clear_custom_deck_button",
                onConfirm = onConfirmClearCustomDeck,
                onDismiss = onDismiss,
            )
        }

        SettingsDangerDialog.CLEAR_PREFETCH_QUEUE -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = stringResource(R.string.dialog_clear_prefetch_title),
                description = stringResource(R.string.dialog_clear_prefetch_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_prefetch_impact_1, uiState.prefetchQueueCount),
                    stringResource(R.string.dialog_clear_prefetch_impact_2),
                ),
                confirmLabel = stringResource(R.string.settings_deck_clear_custom_confirm),
                dialogTestTag = "clear_prefetch_queue_dialog",
                confirmButtonTestTag = "confirm_clear_prefetch_queue_button",
                onConfirm = onConfirmClearPrefetchQueue,
                onDismiss = onDismiss,
            )
        }

        SettingsDangerDialog.CLEAR_IMPORTED_AUDIO_PACK -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = stringResource(R.string.dialog_clear_audio_pack_title),
                description = stringResource(R.string.dialog_clear_audio_pack_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_audio_pack_impact_1, ttsStatus.importedAudioCount),
                    stringResource(R.string.dialog_clear_audio_pack_impact_2),
                ),
                confirmLabel = stringResource(R.string.settings_deck_clear_custom_confirm),
                dialogTestTag = "clear_imported_audio_pack_dialog",
                confirmButtonTestTag = "confirm_clear_imported_audio_pack_button",
                onConfirm = onConfirmClearImportedAudioPack,
                onDismiss = onDismiss,
            )
        }

        SettingsDangerDialog.CLEAR_TTS_CACHE -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = stringResource(R.string.dialog_clear_tts_title),
                description = stringResource(R.string.dialog_clear_tts_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_tts_impact_1, ttsStatus.cachedAudioCount),
                    stringResource(R.string.dialog_clear_tts_impact_2),
                ),
                confirmLabel = stringResource(R.string.settings_deck_clear_custom_confirm),
                dialogTestTag = "clear_tts_cache_dialog",
                confirmButtonTestTag = "confirm_clear_tts_cache_button",
                onConfirm = onConfirmClearTtsCache,
                onDismiss = onDismiss,
            )
        }

        SettingsDangerDialog.CLEAR_API_KEY -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = stringResource(R.string.dialog_clear_apikey_title),
                description = stringResource(R.string.dialog_clear_apikey_desc),
                impactPoints = listOf(
                    stringResource(R.string.dialog_clear_apikey_impact_1),
                    stringResource(R.string.dialog_clear_apikey_impact_2),
                ),
                confirmLabel = stringResource(R.string.dialog_clear_apikey_confirm),
                dialogTestTag = "clear_api_key_dialog",
                confirmButtonTestTag = "confirm_clear_api_key_button",
                onConfirm = onConfirmClearApiKey,
                onDismiss = onDismissClearApiKey,
            )
        }

        SettingsDangerDialog.UNBIND_SYNC_FOLDER -> {
            DangerousActionConfirmDialog(
                dangerLevel = DangerLevel.CAUTION,
                title = stringResource(R.string.dialog_unbind_folder_title),
                description = stringResource(R.string.dialog_unbind_folder_desc),
                impactPoints = listOf(
                    stringResource(
                        R.string.dialog_unbind_folder_impact_1,
                        uiState.folderSyncDisplayName.ifBlank { "IT_JP_Cards" },
                    ),
                    stringResource(R.string.dialog_unbind_folder_impact_2),
                ),
                confirmLabel = stringResource(R.string.dialog_unbind_folder_confirm),
                dialogTestTag = "unbind_sync_folder_dialog",
                confirmButtonTestTag = "confirm_unbind_sync_folder_button",
                onConfirm = onConfirmUnbindSyncFolder,
                onDismiss = onDismiss,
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
    skipWhenCompleted: Boolean = true,
    onSetSkipWhenCompleted: (Boolean) -> Unit = {},
    showExactAlarmPrompt: Boolean = false,
    onOpenExactAlarmSettings: () -> Unit = {},
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reminder_time_picker_dialog"),
        title = {
            Text(
                text = stringResource(R.string.dialog_reminder_time_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimePicker(state = timePickerState)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_reminder_smart_skip_title),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.dialog_reminder_smart_skip_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StationerySwitch(
                            checked = skipWhenCompleted,
                            onCheckedChange = onSetSkipWhenCompleted,
                            modifier = Modifier.testTag("reminder_smart_skip_switch"),
                        )
                    }
                }

                if (showExactAlarmPrompt) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.dialog_reminder_exact_alarm_title),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.dialog_reminder_exact_alarm_sub),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = onOpenExactAlarmSettings,
                                modifier = Modifier.testTag("reminder_exact_alarm_button"),
                            ) {
                                Text(stringResource(R.string.dialog_reminder_exact_alarm_cta))
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag("confirm_reminder_time_button"),
            ) {
                Text(stringResource(R.string.action_ok))
            }
        },
    )
}

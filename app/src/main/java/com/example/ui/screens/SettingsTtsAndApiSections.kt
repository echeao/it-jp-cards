package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.tts.JapaneseTtsManager
import com.example.tts.TtsEngineStatus
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsIconBadge
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsAiEngineSection(
    savedApiKey: String,
    savedModelName: String,
    apiKeyDraft: String,
    modelDraft: String,
    isApiEditorExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onApiKeyDraftChange: (String) -> Unit,
    onModelDraftChange: (String) -> Unit,
    onSaveClick: () -> Unit,
) {
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    val hasUnsavedApiChanges = apiKeyDraft.trim() != savedApiKey.trim() || modelDraft != savedModelName
    val apiChevronRotation by animateFloatAsState(
        targetValue = if (isApiEditorExpanded) 180f else 0f,
        animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate),
        label = "api_editor_chevron_rotation",
    )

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
            subtitle = if (savedApiKey.isNotBlank()) {
                "$savedModelName · 已配置密钥"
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
            onClick = onToggleExpanded,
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
                        onValueChange = onApiKeyDraftChange,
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
                                        onModelDraftChange(model)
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
                        onClick = onSaveClick,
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
}

@Composable
internal fun SettingsAppearanceSection(
    themeMode: AppThemeMode,
    fontScale: ReadingFontScale,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
) {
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
                selectedOption = themeMode,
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
                        text = if (fontScale == ReadingFontScale.LARGE) "Aa · 1.16×" else "Aa · 1.0×",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            StationerySegmentedControl(
                options = ReadingFontScale.entries,
                selectedOption = fontScale,
                labelFor = { it.label },
                tagFor = { "font_scale_${it.name.lowercase()}" },
                onSelect = onSelectFontScale,
                modifier = Modifier.testTag("font_scale_segmented"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTtsSection(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    speakingText: String?,
    onSelectTtsSpeechSpeed: (TtsSpeechSpeed) -> Unit,
    onSelectTtsPreferredVoice: (String) -> Unit,
    onSelectTtsPlaybackMode: (TtsPlaybackMode) -> Unit,
    onSelectGeminiTtsVoice: (GeminiTtsVoice) -> Unit,
    onTestTtsVoice: () -> Unit,
    onRequestClearTtsCache: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
) {
    var voiceDropdownExpanded by remember { mutableStateOf(false) }
    var geminiVoiceDropdownExpanded by remember { mutableStateOf(false) }

    val isTestingSample = speakingText == JapaneseTtsManager.SAMPLE_IT_JAPANESE_SENTENCE
    val availableModes = remember(ttsStatus.isSystemJapaneseAvailable) {
        if (ttsStatus.isSystemJapaneseAvailable) {
            TtsPlaybackMode.entries
        } else {
            listOf(TtsPlaybackMode.AUTO, TtsPlaybackMode.CLOUD_FREE)
        }
    }
    val effectiveMode = if (uiState.ttsPlaybackMode in availableModes) {
        uiState.ttsPlaybackMode
    } else {
        TtsPlaybackMode.AUTO
    }
    val isGeminiCurrentlyActive = effectiveMode == TtsPlaybackMode.AUTO && uiState.apiKey.isNotBlank()

    val selectedSystemVoiceDisplay = if (uiState.ttsPreferredVoiceId.isBlank()) {
        "智能优选（${ttsStatus.fallbackEngineBadge}）"
    } else {
        ttsStatus.availableVoices
            .firstOrNull { it.id == uiState.ttsPreferredVoiceId }
            ?.let { "${it.displayName} · ${it.qualityBadge}" }
            ?: ttsStatus.fallbackEngineBadge
    }

    SettingsSectionHeader(
        title = "日语语音与语感",
        trailing = "VOICE",
    )
    SettingsGroupCard(
        modifier = Modifier.testTag("tts_settings_card"),
    ) {
        // 1. Unified Active Engine Status Board + Live Sample Audition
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
                    icon = Icons.Rounded.RecordVoiceOver,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "当前生效方案",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isTestingSample && !ttsStatus.lastPlayedSourceLabel.isNullOrBlank()) {
                            "正在试听 · ${ttsStatus.lastPlayedSourceLabel}"
                        } else if (ttsStatus.bundledAudioCount > 0) {
                            "优先播放内置离线包，无需系统日语语音"
                        } else {
                            "云端日语引擎，无需系统日语语音"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isTestingSample) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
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

            // Clear 2-Tier Active Pipeline Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = androidx.compose.foundation.BorderStroke(
                    width = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (ttsStatus.bundledAudioCount > 0) {
                        TtsPipelineStatusRow(
                            stepNumber = "1",
                            title = "内置离线真人包",
                            detail = "已内置 ${ttsStatus.bundledAudioCount} 条离线真人发音，命中时断网零延迟秒播",
                            badgeText = "${ttsStatus.bundledAudioCount} 条 · 优先",
                            badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                            badgeContentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.testTag("bundled_audio_pack_status"),
                        )

                        androidx.compose.material3.HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }

                    TtsPipelineStatusRow(
                        stepNumber = if (ttsStatus.bundledAudioCount > 0) "2" else "1",
                        title = if (ttsStatus.bundledAudioCount > 0) "未命中内置包 / 新词补充" else "在线日语发音引擎",
                        detail = ttsStatus.fallbackEngineDetail,
                        badgeText = ttsStatus.fallbackEngineBadge,
                        badgeContainerColor = if (isGeminiCurrentlyActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                        },
                        badgeContentColor = if (isGeminiCurrentlyActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("active_fallback_tts_status"),
                    )
                }
            }
        }

        SettingsInsetDivider(insetStart = false)

        // 2. Supplement Engine Selector (only lists engines actually usable on this device)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "补充发音引擎",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "未命中内置离线包或新增 / 粘贴词卡时生效",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            StationerySegmentedControl(
                options = availableModes,
                selectedOption = effectiveMode,
                labelFor = { mode ->
                    when (mode) {
                        TtsPlaybackMode.AUTO -> "AI 真人"
                        TtsPlaybackMode.CLOUD_FREE -> "免 Key 云端"
                        TtsPlaybackMode.SYSTEM_ONLY -> "本机引擎"
                    }
                },
                tagFor = { "tts_mode_${it.name.lowercase()}" },
                onSelect = onSelectTtsPlaybackMode,
                modifier = Modifier.testTag("tts_mode_segmented"),
            )

            // Progressive disclosure: only show Gemini voice dropdown when API Key is actually configured
            if (effectiveMode == TtsPlaybackMode.AUTO) {
                if (uiState.apiKey.isNotBlank()) {
                    ExposedDropdownMenuBox(
                        expanded = geminiVoiceDropdownExpanded,
                        onExpandedChange = { geminiVoiceDropdownExpanded = !geminiVoiceDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = uiState.geminiTtsVoice.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Gemini 真人音色") },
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
                } else {
                    Text(
                        text = "未配置 Gemini API Key，当前自动使用免 Key 云端；上方配置 Key 后解锁大模型真人音色与永久缓存。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }

            if (effectiveMode == TtsPlaybackMode.SYSTEM_ONLY && ttsStatus.availableVoices.isNotEmpty()) {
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

        SettingsInsetDivider(insetStart = false)

        // 3. Natural Speech Speed Preset Selector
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
                            text = "同时作用于内置离线包与云端发音",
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

        // 4. Conditional LLM Cache Management (only when cached clips exist)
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
                    subtitle = "已永久缓存 ${ttsStatus.cachedAudioCount} 条 Gemini 真人发音",
                    onClick = onRequestClearTtsCache,
                    modifier = Modifier.testTag("clear_tts_cache_button"),
                )
            }
        }

        // 5. System TTS settings entry — ONLY shown when device actually has Japanese system TTS & uses it
        if (ttsStatus.isSystemJapaneseAvailable && effectiveMode == TtsPlaybackMode.SYSTEM_ONLY) {
            SettingsInsetDivider()
            SettingsActionRow(
                icon = Icons.Rounded.SettingsVoice,
                iconTint = MaterialTheme.colorScheme.tertiary,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                title = "本机系统语音设置",
                subtitle = "管理手机已安装的日语系统语音引擎",
                onClick = onOpenSystemTtsSettings,
                modifier = Modifier.testTag("open_tts_system_settings_button"),
            )
        }
    }
}

@Composable
private fun TtsPipelineStatusRow(
    stepNumber: String,
    title: String,
    detail: String,
    badgeText: String,
    badgeContainerColor: androidx.compose.ui.graphics.Color,
    badgeContentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = badgeContainerColor,
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = badgeContentColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeContainerColor,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = badgeContentColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

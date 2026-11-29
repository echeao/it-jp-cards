package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsVoice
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.GeminiModelOptions
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.tts.JapaneseTtsManager
import com.example.tts.TtsEngineStatus
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.viewmodel.StudyUiState

@Composable
internal fun SettingsAppearanceSheetContent(
    themeMode: AppThemeMode,
    fontScale: ReadingFontScale,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = fontScale.multiplier,
        animationSpec = if (reducedMotion) {
            tween(AppMotion.DURATION_INSTANT)
        } else {
            AppMotion.gentleSpring()
        },
        label = "appearance_preview_font_scale",
    )
    SettingsSheetContainer(
        title = "外观与字号",
        modifier = Modifier.testTag("appearance_sheet_content"),
    ) {
        // Live mini reading scale preview
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) {
                        tween(AppMotion.DURATION_INSTANT)
                    } else {
                        AppMotion.gentleSpring()
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "切り分け",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (16f * scale).sp,
                            lineHeight = (22f * scale).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (fontScale == ReadingFontScale.LARGE) "Aa · 1.16×" else "Aa · 1.0×",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "故障定位 · 原因の切り分けを進めています。",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = (12.5f * scale).sp,
                        lineHeight = (18f * scale).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "主题外观",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StationerySegmentedControl(
                options = AppThemeMode.entries,
                selectedOption = themeMode,
                labelFor = { it.label },
                tagFor = { "theme_mode_${it.name.lowercase()}" },
                onSelect = onSelectThemeMode,
                modifier = Modifier.testTag("theme_mode_segmented"),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "卡片字号",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
internal fun SettingsVoiceSheetContent(
    uiState: StudyUiState,
    ttsStatus: TtsEngineStatus,
    speakingText: String?,
    onSelectTtsSpeechSpeed: (TtsSpeechSpeed) -> Unit,
    onSelectTtsPreferredVoice: (String) -> Unit,
    onSelectTtsPlaybackMode: (TtsPlaybackMode) -> Unit,
    onSelectGeminiTtsVoice: (GeminiTtsVoice) -> Unit,
    onTestTtsVoice: () -> Unit,
    onOpenAiConfig: () -> Unit,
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

    val selectedSystemVoiceDisplay = if (uiState.ttsPreferredVoiceId.isBlank()) {
        "智能优选（${ttsStatus.fallbackEngineBadge}）"
    } else {
        ttsStatus.availableVoices
            .firstOrNull { it.id == uiState.ttsPreferredVoiceId }
            ?.let { "${it.displayName} · ${it.qualityBadge}" }
            ?: ttsStatus.fallbackEngineBadge
    }

    val view = LocalView.current
    val testTtsCd = stringResource(R.string.cd_test_tts_voice)
    SettingsSheetContainer(
        title = "日语语音",
        trailingAction = {
            val testBtnInteraction = remember { MutableInteractionSource() }
            FilledTonalButton(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onTestTtsVoice()
                },
                interactionSource = testBtnInteraction,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(36.dp)
                    .pressScale(testBtnInteraction, pressedScale = 0.94f)
                    .testTag("sheet_test_tts_voice_button"),
            ) {
                AnimatedContent(
                    targetState = isTestingSample,
                    transitionSpec = {
                        fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                    },
                    label = "sheet_test_tts_icon",
                ) { speaking ->
                    if (speaking) {
                        StationeryAudioWave(
                            isPlaying = true,
                            color = MaterialTheme.colorScheme.primary,
                            size = 15.dp,
                            modifier = Modifier.semantics {
                                contentDescription = testTtsCd
                            },
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = testTtsCd,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isTestingSample) "停止" else "试听",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        modifier = Modifier.testTag("voice_sheet_content"),
    ) {
        // Concise active source summary strip (zero explanatory walls)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ttsStatus.bundledAudioCount > 0) {
                    Text(
                        text = "内置离线 · ${ttsStatus.bundledAudioCount} 条",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        modifier = Modifier.testTag("bundled_audio_pack_status"),
                    )
                }
                Text(
                    text = if (isTestingSample && !ttsStatus.lastPlayedSourceLabel.isNullOrBlank()) {
                        "播放中 · ${ttsStatus.lastPlayedSourceLabel}"
                    } else {
                        "新词补充 · ${ttsStatus.fallbackEngineBadge}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isTestingSample) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("active_fallback_tts_status"),
                )
            }
        }

        // Speech Speed
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "朗读语速",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = uiState.ttsSpeechSpeed.rateBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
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

        // Supplement Engine
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "新词补充引擎",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

            AnimatedVisibility(
                visible = effectiveMode == TtsPlaybackMode.AUTO,
                enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(130, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                if (uiState.apiKey.isNotBlank()) {
                    ExposedDropdownMenuBox(
                        expanded = geminiVoiceDropdownExpanded,
                        onExpandedChange = { geminiVoiceDropdownExpanded = !geminiVoiceDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = uiState.geminiTtsVoice.displayName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Gemini 音色") },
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
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onOpenAiConfig),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "未配 Key（当前走免 Key 云端）· 去配置 →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = effectiveMode == TtsPlaybackMode.SYSTEM_ONLY && ttsStatus.availableVoices.isNotEmpty(),
                enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(130, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                ExposedDropdownMenuBox(
                    expanded = voiceDropdownExpanded,
                    onExpandedChange = { voiceDropdownExpanded = !voiceDropdownExpanded },
                ) {
                    OutlinedTextField(
                        value = selectedSystemVoiceDisplay,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("本机日语音色") },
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
                            text = { Text("智能优选", style = MaterialTheme.typography.bodyMedium) },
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

        // Conditional Cache & System TTS Actions
        val hasFooterActions = ttsStatus.cachedAudioCount > 0 ||
            (ttsStatus.isSystemJapaneseAvailable && effectiveMode == TtsPlaybackMode.SYSTEM_ONLY)
        AnimatedVisibility(
            visible = hasFooterActions,
            enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(130, easing = AppMotion.EmphasizedAccelerate)) +
                shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
        ) {
            SettingsGroupCard {
                if (ttsStatus.cachedAudioCount > 0) {
                    SettingsValueRow(
                        icon = Icons.Rounded.DeleteSweep,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        title = "清空大模型语音缓存",
                        valueText = "${ttsStatus.cachedAudioCount} 条",
                        isMonoValue = true,
                        onClick = onRequestClearTtsCache,
                        modifier = Modifier.testTag("sheet_clear_tts_cache_button"),
                    )
                }
                if (ttsStatus.cachedAudioCount > 0 &&
                    ttsStatus.isSystemJapaneseAvailable &&
                    effectiveMode == TtsPlaybackMode.SYSTEM_ONLY
                ) {
                    SettingsInsetDivider()
                }
                if (ttsStatus.isSystemJapaneseAvailable && effectiveMode == TtsPlaybackMode.SYSTEM_ONLY) {
                    SettingsValueRow(
                        icon = Icons.Rounded.SettingsVoice,
                        title = "本机系统语音设置",
                        onClick = onOpenSystemTtsSettings,
                        modifier = Modifier.testTag("open_tts_system_settings_button"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsAiConfigSheetContent(
    savedApiKey: String,
    savedModelName: String,
    apiKeyDraft: String,
    modelDraft: String,
    onApiKeyDraftChange: (String) -> Unit,
    onModelDraftChange: (String) -> Unit,
    onSaveClick: () -> Unit,
) {
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var isCustomModelMode by remember(savedModelName) {
        mutableStateOf(!GeminiModelOptions.isPresetModel(savedModelName))
    }
    val hasUnsavedApiChanges = apiKeyDraft.trim() != savedApiKey.trim() ||
        GeminiModelOptions.sanitizeModelName(modelDraft) != savedModelName

    SettingsSheetContainer(
        title = "Gemini AI 引擎",
        modifier = Modifier.testTag("ai_config_sheet_content"),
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

        val dropdownLabel = if (isCustomModelMode) {
            "自定义模型 ID"
        } else {
            val badge = GeminiModelOptions.modelBadge(modelDraft)
            if (badge.isNotBlank()) "$modelDraft（$badge）" else modelDraft
        }

        ExposedDropdownMenuBox(
            expanded = modelDropdownExpanded,
            onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded },
        ) {
            OutlinedTextField(
                value = dropdownLabel,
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
                    val badge = GeminiModelOptions.modelBadge(model)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (badge.isNotBlank()) "$model（$badge）" else model,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                            )
                        },
                        onClick = {
                            isCustomModelMode = false
                            onModelDraftChange(model)
                            modelDropdownExpanded = false
                        },
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "自定义模型 ID…",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = {
                        isCustomModelMode = true
                        modelDropdownExpanded = false
                    },
                    modifier = Modifier.testTag("model_option_custom"),
                )
            }
        }

        AnimatedVisibility(
            visible = isCustomModelMode,
            enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(120)) +
                shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
        ) {
            OutlinedTextField(
                value = modelDraft,
                onValueChange = onModelDraftChange,
                label = { Text("自定义模型 ID") },
                placeholder = { Text("例如：gemini-2.5-flash-preview-05-20") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                ),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_model_input"),
            )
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
                text = "仅存本机 · 直连 Google API",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val saveView = LocalView.current
        val saveInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                StationeryHaptics.confirm(saveView)
                onSaveClick()
            },
            interactionSource = saveInteraction,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pressScale(saveInteraction, pressedScale = 0.97f)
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

@Composable
internal fun SettingsBackupSheetContent(
    totalCards: Int,
    onRequestExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit,
) {
    SettingsSheetContainer(
        title = "备份与恢复",
        modifier = Modifier.testTag("backup_sheet_content"),
    ) {
        SettingsGroupCard {
            SettingsValueRow(
                icon = Icons.Rounded.FileUpload,
                title = "导出 JSON 备份",
                valueText = "$totalCards 张",
                isMonoValue = true,
                onClick = onRequestExportBackup,
                modifier = Modifier.testTag("export_json_button"),
            )
            SettingsInsetDivider()
            SettingsValueRow(
                icon = Icons.Rounded.FileDownload,
                title = "导入 JSON 并合并",
                valueText = "自动去重",
                onClick = onRequestImportBackup,
                modifier = Modifier.testTag("import_json_button"),
            )
        }
    }
}

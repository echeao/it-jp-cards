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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.SettingsVoice
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.displayNameRes
import com.example.data.labelRes
import com.example.data.segmentLabelRes
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.GeminiTtsVoice
import com.example.model.ReadingFontScale
import com.example.model.TtsPlaybackMode
import com.example.model.TtsSpeechSpeed
import com.example.tts.JapaneseTtsManager
import com.example.tts.TtsEngineStatus
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.SettingsSheetSectionLabel
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.FuriganaText
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.formatMixedMonoText
import com.example.ui.components.pressScale
import com.example.ui.components.stationeryOutlinedTextFieldColors
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.viewmodel.StudyUiState

@Composable
internal fun SettingsAppearanceSheetContent(
    appLanguage: AppLanguage,
    themeMode: AppThemeMode,
    fontScale: ReadingFontScale,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectFontScale: (ReadingFontScale) -> Unit,
) {
    val context = LocalContext.current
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
        title = stringResource(R.string.settings_display_sheet_title),
        modifier = Modifier.testTag("appearance_sheet_content"),
    ) {
        // Live mini reading scale preview (intentionally keeps Japanese term + Chinese meaning preview)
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
                    FuriganaText(
                        text = "切り分け",
                        kanaReading = "きりわけ",
                        showKana = true,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (16f * scale).sp,
                            lineHeight = (22f * scale).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        rubyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        rubyGap = 1.dp,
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
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_language_section))
            StationerySegmentedControl(
                options = AppLanguage.entries,
                selectedOption = appLanguage,
                labelFor = { context.getString(it.segmentLabelRes()) },
                tagFor = { "app_language_${it.name.lowercase()}" },
                onSelect = onSelectAppLanguage,
                modifier = Modifier.testTag("app_language_segmented"),
            )
            Text(
                text = stringResource(R.string.settings_language_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_theme_section))
            StationerySegmentedControl(
                options = AppThemeMode.entries,
                selectedOption = themeMode,
                labelFor = { context.getString(it.labelRes()) },
                tagFor = { "theme_mode_${it.name.lowercase()}" },
                onSelect = onSelectThemeMode,
                modifier = Modifier.testTag("theme_mode_segmented"),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_font_section))
            StationerySegmentedControl(
                options = ReadingFontScale.entries,
                selectedOption = fontScale,
                labelFor = { context.getString(it.labelRes()) },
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
    onImportAudioPackClick: () -> Unit = {},
    onRequestClearImportedAudioPack: () -> Unit = {},
    onRequestClearTtsCache: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
) {
    val context = LocalContext.current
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
        stringResource(R.string.settings_voice_smart_pick_with_badge, ttsStatus.fallbackEngineBadge)
    } else {
        ttsStatus.availableVoices
            .firstOrNull { it.id == uiState.ttsPreferredVoiceId }
            ?.let { "${it.displayName} · ${it.qualityBadge}" }
            ?: ttsStatus.fallbackEngineBadge
    }

    val view = LocalView.current
    val testTtsCd = stringResource(R.string.cd_test_tts_voice)
    SettingsSheetContainer(
        title = stringResource(R.string.settings_voice_sheet_title),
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
                    text = if (isTestingSample) {
                        stringResource(R.string.settings_voice_btn_stop)
                    } else {
                        stringResource(R.string.settings_voice_btn_test)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        modifier = Modifier.testTag("voice_sheet_content"),
    ) {
        // Two-tier Routing Priority Card (clear #1 Offline Pack -> #2 New-Word Fallback)
        val totalOfflinePackCount = ttsStatus.importedAudioCount + ttsStatus.bundledAudioCount
        val packSizeLabel = if (ttsStatus.importedAudioCount > 0) {
            val mb = ttsStatus.importedAudioBytes / (1024.0 * 1024.0)
            String.format(java.util.Locale.US, "%.1f MB", mb.coerceAtLeast(0.1))
        } else {
            null
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (totalOfflinePackCount > 0) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                        )
                        Text(
                            text = stringResource(R.string.settings_voice_route_primary_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val primaryValueText = if (totalOfflinePackCount > 0) {
                        if (packSizeLabel != null) {
                            stringResource(
                                R.string.settings_voice_import_pack_summary,
                                totalOfflinePackCount,
                                packSizeLabel,
                            )
                        } else {
                            stringResource(R.string.settings_voice_bundled_strip, totalOfflinePackCount)
                        }
                    } else {
                        stringResource(R.string.settings_voice_route_primary_empty)
                    }
                    Text(
                        text = remember(primaryValueText) { formatMixedMonoText(primaryValueText, monoFontSize = 11.5.sp) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (totalOfflinePackCount > 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("bundled_audio_pack_status"),
                    )
                }

                SettingsInsetDivider(insetStart = false)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isTestingSample) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    },
                                ),
                        )
                        Text(
                            text = stringResource(
                                if (isTestingSample) {
                                    R.string.settings_voice_route_testing_label
                                } else {
                                    R.string.settings_voice_route_fallback_label
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isTestingSample) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    val fallbackStripText = if (isTestingSample && !ttsStatus.lastPlayedSourceLabel.isNullOrBlank()) {
                        ttsStatus.lastPlayedSourceLabel
                    } else {
                        ttsStatus.fallbackEngineBadge
                    }
                    Text(
                        text = remember(fallbackStripText) { formatMixedMonoText(fallbackStripText, monoFontSize = 11.5.sp) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isTestingSample) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("active_fallback_tts_status"),
                    )
                }
            }
        }

        // Offline Audio Pack (.zip one-click import)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_voice_audio_pack_section))
            SettingsGroupCard {
                val packSummaryValue = if (ttsStatus.importedAudioCount > 0) {
                    val mb = ttsStatus.importedAudioBytes / (1024.0 * 1024.0)
                    val sizeLabel = String.format(java.util.Locale.US, "%.1f MB", mb.coerceAtLeast(0.1))
                    stringResource(
                        R.string.settings_voice_import_pack_summary,
                        ttsStatus.importedAudioCount,
                        sizeLabel,
                    )
                } else {
                    stringResource(R.string.settings_voice_import_pack_empty)
                }
                SettingsValueRow(
                    icon = Icons.Rounded.FolderZip,
                    iconTint = if (ttsStatus.importedAudioCount > 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    iconContainerColor = if (ttsStatus.importedAudioCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    title = stringResource(R.string.settings_voice_import_pack_title),
                    valueText = packSummaryValue,
                    isMonoValue = ttsStatus.importedAudioCount > 0,
                    onClick = onImportAudioPackClick,
                    modifier = Modifier.testTag("import_audio_pack_button"),
                )
                if (ttsStatus.importedAudioCount > 0) {
                    SettingsInsetDivider()
                    SettingsValueRow(
                        icon = Icons.Rounded.DeleteSweep,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        title = stringResource(R.string.settings_voice_clear_pack_title),
                        valueText = stringResource(R.string.settings_voice_cache_count_unit, ttsStatus.importedAudioCount),
                        isMonoValue = true,
                        onClick = onRequestClearImportedAudioPack,
                        modifier = Modifier.testTag("clear_imported_audio_pack_button"),
                    )
                }
            }
        }

        // Speech Speed
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(
                title = stringResource(R.string.settings_voice_speed_section),
                trailing = {
                    Text(
                        text = uiState.ttsSpeechSpeed.rateBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            StationerySegmentedControl(
                options = TtsSpeechSpeed.entries,
                selectedOption = uiState.ttsSpeechSpeed,
                labelFor = { context.getString(it.labelRes()) },
                tagFor = { "tts_speed_${it.name.lowercase()}" },
                onSelect = onSelectTtsSpeechSpeed,
                modifier = Modifier.testTag("tts_speed_segmented"),
            )
        }

        // Supplement Engine
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_voice_fallback_engine_section))
            StationerySegmentedControl(
                options = availableModes,
                selectedOption = effectiveMode,
                labelFor = { mode ->
                    when (mode) {
                        TtsPlaybackMode.AUTO -> context.getString(R.string.settings_voice_mode_auto_short)
                        TtsPlaybackMode.CLOUD_FREE -> context.getString(R.string.tts_mode_cloud_free)
                        TtsPlaybackMode.SYSTEM_ONLY -> context.getString(R.string.settings_voice_mode_system_short)
                    }
                },
                tagFor = { "tts_mode_${it.name.lowercase()}" },
                onSelect = onSelectTtsPlaybackMode,
                modifier = Modifier.testTag("tts_mode_segmented"),
            )

            val modeHintRes = when (effectiveMode) {
                TtsPlaybackMode.AUTO -> if (uiState.apiKey.isNotBlank()) {
                    R.string.settings_voice_mode_hint_gemini
                } else {
                    R.string.settings_voice_mode_hint_google_free
                }
                TtsPlaybackMode.CLOUD_FREE -> R.string.settings_voice_mode_hint_google_free
                TtsPlaybackMode.SYSTEM_ONLY -> R.string.settings_voice_mode_hint_system
            }
            Text(
                text = stringResource(modeHintRes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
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
                            value = stringResource(uiState.geminiTtsVoice.displayNameRes()),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.settings_voice_gemini_dropdown_label)) },
                            shape = RoundedCornerShape(14.dp),
                            colors = stationeryOutlinedTextFieldColors(),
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
                                            text = stringResource(voice.displayNameRes()),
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
                                text = stringResource(R.string.settings_voice_no_key_cta),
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
                        label = { Text(stringResource(R.string.settings_voice_system_dropdown_label)) },
                        shape = RoundedCornerShape(14.dp),
                        colors = stationeryOutlinedTextFieldColors(),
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
                                    stringResource(R.string.settings_voice_system_auto_badge),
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
                        title = stringResource(R.string.settings_voice_clear_ai_cache_title),
                        valueText = stringResource(R.string.settings_voice_cache_count_unit, ttsStatus.cachedAudioCount),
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
                        title = stringResource(R.string.settings_voice_system_tts_row),
                        onClick = onOpenSystemTtsSettings,
                        modifier = Modifier.testTag("open_tts_system_settings_button"),
                    )
                }
            }
        }
    }
}


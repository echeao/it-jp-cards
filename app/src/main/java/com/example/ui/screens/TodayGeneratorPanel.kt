package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteSearch
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GeminiModelOptions
import com.example.model.StudyScenario
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens

private enum class GeneratorPanelMode(val label: String) {
    OFFLINE_DRAW("离线抽卡"),
    PASTE_ANALYZE("粘贴原文"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeneratorBottomSheet(
    selectedScenario: StudyScenario,
    batchCount: Int,
    isGenerating: Boolean,
    isOnline: Boolean,
    hasApiKey: Boolean,
    modelName: String,
    prefetchQueueCount: Int,
    availableCustomDeckCount: Int,
    availableBuiltInCount: Int,
    pasteSourceText: String,
    autoFavoritePastedCards: Boolean,
    pasteModeRequestVersion: Int,
    onSelectScenario: (StudyScenario) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onUpdatePasteSourceText: (String) -> Unit,
    onSetAutoFavoritePastedCards: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onExtractFromPastedText: () -> Unit,
    onDrawOffline: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    onGoToSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var scenarioMenuExpanded by remember { mutableStateOf(false) }
    var panelMode by rememberSaveable { mutableStateOf(GeneratorPanelMode.OFFLINE_DRAW) }
    val totalOfflineAvailable = prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount
    val favoriteColors = favoriteColorTokens()

    LaunchedEffect(pasteModeRequestVersion) {
        if (pasteModeRequestVersion > 0) {
            panelMode = GeneratorPanelMode.PASTE_ANALYZE
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SettingsSheetContainer(
            title = "抽取今日卡片",
            trailingAction = {
                val deckBtnInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onDismiss()
                        onOpenDeckBrowser()
                    },
                    interactionSource = deckBtnInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(deckBtnInteraction, pressedScale = 0.94f)
                        .testTag("today_open_deck_browser_button"),
                ) {
                    Text(
                        text = "查词库 →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generator_panel"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                StationerySegmentedControl(
                    options = GeneratorPanelMode.entries,
                    selectedOption = panelMode,
                    labelFor = { it.label },
                    tagFor = { "generator_mode_${it.name.lowercase()}" },
                    onSelect = { if (!isGenerating) panelMode = it },
                    modifier = Modifier.testTag("generator_mode_segmented"),
                )

                AnimatedContent(
                    targetState = panelMode,
                    transitionSpec = {
                        AppMotion.hierarchicalTransform(
                            isForward = targetState.ordinal >= initialState.ordinal,
                            reducedMotion = reducedMotion,
                        )
                    },
                    modifier = Modifier.clipToBounds(),
                    label = "generator_mode_content",
                ) { mode ->
                    when (mode) {
                        GeneratorPanelMode.OFFLINE_DRAW -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ExposedDropdownMenuBox(
                                    expanded = scenarioMenuExpanded,
                                    onExpandedChange = {
                                        if (!isGenerating) scenarioMenuExpanded = !scenarioMenuExpanded
                                    },
                                ) {
                                    OutlinedTextField(
                                        value = selectedScenario.displayName,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("训练场景") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(
                                                expanded = scenarioMenuExpanded,
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                            .testTag("scenario_dropdown"),
                                    )
                                    ExposedDropdownMenu(
                                        expanded = scenarioMenuExpanded,
                                        onDismissRequest = { scenarioMenuExpanded = false },
                                    ) {
                                        StudyScenario.entries.forEach { scenario ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = scenario.displayName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                    )
                                                },
                                                onClick = {
                                                    onSelectScenario(scenario)
                                                    scenarioMenuExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "抽取张数",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val inventoryLabel = buildString {
                                            append("库存 $totalOfflineAvailable")
                                            if (availableCustomDeckCount > 0) {
                                                append("（自建 $availableCustomDeckCount · 内置 $availableBuiltInCount")
                                                if (prefetchQueueCount > 0) append(" · 缓冲 $prefetchQueueCount")
                                                append("）")
                                            } else if (prefetchQueueCount > 0) {
                                                append("（内置 $availableBuiltInCount · 缓冲 $prefetchQueueCount）")
                                            }
                                        }
                                        Text(
                                            text = inventoryLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    StationerySegmentedControl(
                                        options = GeminiModelOptions.batchCounts,
                                        selectedOption = batchCount,
                                        labelFor = { "${it} 张" },
                                        tagFor = { "batch_count_$it" },
                                        onSelect = { if (!isGenerating) onSelectBatchCount(it) },
                                        modifier = Modifier.testTag("batch_count_segmented"),
                                    )
                                }

                                val offlineDrawInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onDrawOffline()
                                    },
                                    enabled = !isGenerating && totalOfflineAvailable > 0,
                                    interactionSource = offlineDrawInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(
                                            offlineDrawInteraction,
                                            pressedScale = 0.97f,
                                            enabled = !isGenerating && totalOfflineAvailable > 0,
                                        )
                                        .testTag("offline_draw_primary_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OfflineBolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (totalOfflineAvailable > 0) {
                                            "离线抽取 $batchCount 张"
                                        } else {
                                            "本地词库已学完"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (isOnline) {
                                    val aiGenInteraction = remember { MutableInteractionSource() }
                                    OutlinedButton(
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            if (hasApiKey) {
                                                onGenerate()
                                            } else {
                                                onDismiss()
                                                onGoToSettings()
                                            }
                                        },
                                        enabled = !isGenerating,
                                        interactionSource = aiGenInteraction,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .pressScale(
                                                aiGenInteraction,
                                                pressedScale = 0.97f,
                                                enabled = !isGenerating,
                                            )
                                            .testTag("generate_cards_button"),
                                    ) {
                                        if (isGenerating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("生成中…")
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (hasApiKey) {
                                                    "AI 随机补充 $batchCount 张 · $modelName"
                                                } else {
                                                    "配置 API Key 解锁 AI 生成"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        GeneratorPanelMode.PASTE_ANALYZE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = pasteSourceText,
                                    onValueChange = onUpdatePasteSourceText,
                                    enabled = !isGenerating,
                                    label = { Text("日语原文 / 工作片段") },
                                    placeholder = {
                                        Text("粘贴仕様書、PR 评论、障害日志或 Teams 消息…")
                                    },
                                    minLines = 3,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(14.dp),
                                    trailingIcon = {
                                        if (pasteSourceText.isNotEmpty() && !isGenerating) {
                                            IconButton(
                                                onClick = { onUpdatePasteSourceText("") },
                                                modifier = Modifier.testTag("clear_paste_source_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "清空粘贴原文",
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("paste_source_input"),
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "最多提取",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    StationerySegmentedControl(
                                        options = GeminiModelOptions.batchCounts,
                                        selectedOption = batchCount,
                                        labelFor = { "${it} 张" },
                                        tagFor = { "paste_extract_count_$it" },
                                        onSelect = { if (!isGenerating) onSelectBatchCount(it) },
                                        modifier = Modifier.testTag("paste_extract_count_segmented"),
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = favoriteColors.accent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "解析后自动收藏",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Switch(
                                            checked = autoFavoritePastedCards,
                                            onCheckedChange = onSetAutoFavoritePastedCards,
                                            enabled = !isGenerating,
                                            modifier = Modifier.testTag("auto_favorite_pasted_switch"),
                                        )
                                    }
                                }

                                if (!isOnline || !hasApiKey) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = if (!isOnline) {
                                                    "离线中，联网后可用 AI 解析"
                                                } else {
                                                    "需先配置 Gemini API Key"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (!hasApiKey) {
                                                TextButton(
                                                    onClick = {
                                                        onDismiss()
                                                        onGoToSettings()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.testTag("goto_settings_inline_button"),
                                                ) {
                                                    Text("去配置")
                                                }
                                            }
                                        }
                                    }
                                }

                                val extractInteraction = remember { MutableInteractionSource() }
                                val extractEnabled = !isGenerating && pasteSourceText.isNotBlank() && isOnline && hasApiKey
                                Button(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onExtractFromPastedText()
                                    },
                                    enabled = extractEnabled,
                                    interactionSource = extractInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(
                                            extractInteraction,
                                            pressedScale = 0.97f,
                                            enabled = extractEnabled,
                                        )
                                        .testTag("extract_from_text_button"),
                                ) {
                                    if (isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("解析中（$modelName）…")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPasteSearch,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("AI 解析并制卡")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptyTodayState(
    hasApiKey: Boolean,
    isOnline: Boolean,
    offlineTotalAvailable: Int,
    batchCount: Int,
    onDrawOffline: () -> Unit,
    onOpenGeneratorSheet: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val entranceProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            entranceProgress.snapTo(1f)
        } else {
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AppMotion.DURATION_EMPHASIZED,
                    easing = AppMotion.EmphasizedDecelerate,
                ),
            )
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .graphicsLayer {
                val p = entranceProgress.value
                alpha = 0.2f + 0.8f * p
                translationY = (1f - p) * 14.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_cards_1795828146989),
            contentDescription = stringResource(R.string.cd_empty_illustration),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 240.dp)
                .height(162.dp)
                .clip(RoundedCornerShape(20.dp)),
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "今日尚无学习卡片",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                !isOnline -> "离线模式 · 本地词库余 $offlineTotalAvailable 张，即抽即学"
                hasApiKey -> "可一键离线抽卡，或通过抽卡面板粘贴日语原文精准制卡"
                else -> "内置离线词库余 $offlineTotalAvailable 张，开箱即学"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))

        val primaryCtaInteraction = remember { MutableInteractionSource() }
        if (offlineTotalAvailable > 0) {
            Button(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onDrawOffline()
                },
                interactionSource = primaryCtaInteraction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .widthIn(min = 200.dp)
                    .height(48.dp)
                    .pressScale(primaryCtaInteraction, pressedScale = 0.96f)
                    .testTag("empty_draw_offline_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OfflineBolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("抽取今日 $batchCount 张")
            }
        } else {
            Button(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onOpenGeneratorSheet()
                },
                interactionSource = primaryCtaInteraction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .widthIn(min = 200.dp)
                    .height(48.dp)
                    .pressScale(primaryCtaInteraction, pressedScale = 0.96f)
                    .testTag("empty_draw_offline_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("打开抽卡面板")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onOpenGeneratorSheet,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text("自定义 / 粘贴原文")
            }
            TextButton(
                onClick = onOpenDailySummary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_summary_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Summarize,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("今日小结")
            }
        }

        if (!hasApiKey) {
            TextButton(
                onClick = onGoToSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("empty_goto_settings_button"),
            ) {
                Text(
                    text = "配置 API Key 解锁 AI 解析",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

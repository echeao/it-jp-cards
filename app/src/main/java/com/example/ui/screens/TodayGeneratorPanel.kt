package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GeminiModelOptions
import com.example.model.StudyScenario
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.favoriteColorTokens

private enum class GeneratorPanelMode(val label: String) {
    OFFLINE_DRAW("离线优先抽卡"),
    PASTE_ANALYZE("粘贴原文精解"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeneratorPanel(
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
) {
    var scenarioMenuExpanded by remember { mutableStateOf(false) }
    var panelMode by rememberSaveable { mutableStateOf(GeneratorPanelMode.OFFLINE_DRAW) }
    val totalOfflineAvailable = prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount
    val favoriteColors = favoriteColorTokens()

    LaunchedEffect(pasteModeRequestVersion) {
        if (pasteModeRequestVersion > 0) {
            panelMode = GeneratorPanelMode.PASTE_ANALYZE
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("generator_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Dual-mode pill: Offline-First Daily Draw vs Paste Workplace Text for AI Extraction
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
                transitionSpec = { AppMotion.stateRevealTransform() },
                label = "generator_mode_content",
            ) { mode ->
                when (mode) {
                    GeneratorPanelMode.OFFLINE_DRAW -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExposedDropdownMenuBox(
                                expanded = scenarioMenuExpanded,
                                onExpandedChange = { if (!isGenerating) scenarioMenuExpanded = !scenarioMenuExpanded },
                            ) {
                                OutlinedTextField(
                                    value = selectedScenario.displayName,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("训练场景") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = scenarioMenuExpanded)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "抽卡数量",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.testTag("batch_count_segmented"),
                                ) {
                                    GeminiModelOptions.batchCounts.forEachIndexed { index, count ->
                                        SegmentedButton(
                                            selected = batchCount == count,
                                            onClick = { onSelectBatchCount(count) },
                                            enabled = !isGenerating,
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = GeminiModelOptions.batchCounts.size,
                                            ),
                                            label = { Text("${count} 张") },
                                            modifier = Modifier.testTag("batch_count_$count"),
                                        )
                                    }
                                }
                            }

                            // Offline Deck Inventory Summary Line + Quick Browse Deck Pill
                            val inventorySummary = buildString {
                                if (availableCustomDeckCount > 0) {
                                    append("自建库余 $availableCustomDeckCount")
                                    append(" · ")
                                }
                                append("内置库余 $availableBuiltInCount")
                                if (prefetchQueueCount > 0) {
                                    append(" · 缓冲池 $prefetchQueueCount")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "本地离线库存：$inventorySummary",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )

                                Surface(
                                    onClick = onOpenDeckBrowser,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("today_open_deck_browser_button"),
                                ) {
                                    Text(
                                        text = "查词库 →",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            // Primary Action: Offline-First Draw (always top priority!)
                            Button(
                                onClick = onDrawOffline,
                                enabled = !isGenerating && totalOfflineAvailable > 0,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("offline_draw_primary_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OfflineBolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (totalOfflineAvailable > 0) {
                                        "离线抽取 ${batchCount} 张（余 $totalOfflineAvailable 张）"
                                    } else {
                                        "离线词库已全部学完（可导入 500+ 词库）"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            // Secondary Action when online: Optional AI Random Generation
                            if (isOnline) {
                                OutlinedButton(
                                    onClick = onGenerate,
                                    enabled = !isGenerating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("generate_cards_button"),
                                ) {
                                    if (isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("正在调用 $modelName 生成…")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (hasApiKey) {
                                                "或用 AI 随机补充 ${batchCount} 张（$modelName）"
                                            } else {
                                                "AI 补充生成（需先配置 API Key）"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GeneratorPanelMode.PASTE_ANALYZE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = pasteSourceText,
                                onValueChange = onUpdatePasteSourceText,
                                enabled = !isGenerating,
                                label = { Text("粘贴日语原文 / 工作片段 / 生词") },
                                placeholder = {
                                    Text("例如：粘贴一段仕様書条款、PR 评论、障害日志或 Teams 消息，AI 自动精准拆解并制卡入库…")
                                },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(12.dp),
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "最多提取",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.testTag("paste_extract_count_segmented"),
                                ) {
                                    GeminiModelOptions.batchCounts.forEachIndexed { index, count ->
                                        SegmentedButton(
                                            selected = batchCount == count,
                                            onClick = { onSelectBatchCount(count) },
                                            enabled = !isGenerating,
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = GeminiModelOptions.batchCounts.size,
                                            ),
                                            label = { Text("${count} 张") },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = favoriteColors.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "解析入库后自动加入收藏夹",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = autoFavoritePastedCards,
                                    onCheckedChange = onSetAutoFavoritePastedCards,
                                    enabled = !isGenerating,
                                    modifier = Modifier.testTag("auto_favorite_pasted_switch"),
                                )
                            }

                            if (!isOnline || !hasApiKey) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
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
                                                "当前离线，联网后可使用 AI 原文解析"
                                            } else {
                                                "需配置 Gemini API Key 以启用原文解析"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!hasApiKey) {
                                            TextButton(
                                                onClick = onGoToSettings,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("goto_settings_inline_button"),
                                            ) {
                                                Text("去配置")
                                            }
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onExtractFromPastedText,
                                enabled = !isGenerating && pasteSourceText.isNotBlank() && isOnline && hasApiKey,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("extract_from_text_button"),
                            ) {
                                if (isGenerating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("正在深度解析原文（$modelName）…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPasteSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AI 精准解析并制卡入库")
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
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_cards_1795828146989),
            contentDescription = stringResource(R.string.cd_empty_illustration),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .height(175.dp)
                .clip(RoundedCornerShape(18.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "今日尚无学习卡片",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                !isOnline -> "当前处于离线状态，可直接从内置 500+ 离线词库秒抽卡片开始复习。"
                hasApiKey -> "日常推荐优先直接离线抽卡（零流量零费用）；遇到工作中的日语难点，可切换上方「粘贴原文精解」由 AI 精准拆解入库。"
                else -> "已内置 500+ 离线词库可直接抽卡学习；前往「设置 / 备份」配置 Gemini API Key 后可解锁原文精解与大模型真人发音缓存。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (offlineTotalAvailable > 0) {
                FilledTonalButton(
                    onClick = onDrawOffline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_draw_offline_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflineBolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("离线抽 ${batchCount} 张")
                }
            }
            if (!hasApiKey) {
                OutlinedButton(
                    onClick = onGoToSettings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_goto_settings_button"),
                ) {
                    Text("配置 API Key")
                }
            }
        }
    }
}

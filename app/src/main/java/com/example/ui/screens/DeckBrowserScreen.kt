package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.StudyScenario
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyUiState

@Composable
fun DeckBrowserScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSourceFilter: (DeckSourceFilter) -> Unit,
    onSelectStatusFilter: (DeckStudyStatusFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onOpenEntryPreview: (String) -> Unit,
    onCloseEntryPreview: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onRemoveUnlearnedEntry: (normalizedKey: String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onJumpToAiPasteWithTerm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewEntry = uiState.previewingDeckEntry
    var pendingRemoveEntry by remember { mutableStateOf<DeckCatalogEntry?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = previewEntry != null,
            transitionSpec = { AppMotion.stateRevealTransform() },
            modifier = Modifier.fillMaxSize(),
            label = "deck_browser_mode_transition",
        ) { isPreviewing ->
            if (isPreviewing && previewEntry != null) {
                DeckEntryPreviewView(
                    entry = previewEntry,
                    uiState = uiState,
                    speakingText = speakingText,
                    onBack = onCloseEntryPreview,
                    onToggleGlobalKana = onToggleGlobalKana,
                    onSpeakJapanese = onSpeakJapanese,
                    onAddEntryToToday = onAddEntryToToday,
                    onRequestRemoveUnlearned = { pendingRemoveEntry = it },
                    onSelectQuizOption = onSelectQuizOption,
                    onResetQuiz = onResetQuiz,
                    onToggleMastered = onToggleMastered,
                    onToggleFavorite = onToggleFavorite,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                DeckBrowserListView(
                    uiState = uiState,
                    speakingText = speakingText,
                    onBack = onBack,
                    onToggleGlobalKana = onToggleGlobalKana,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectSourceFilter = onSelectSourceFilter,
                    onSelectStatusFilter = onSelectStatusFilter,
                    onSelectScenarioFilter = onSelectScenarioFilter,
                    onResetFilters = onResetFilters,
                    onOpenEntryPreview = onOpenEntryPreview,
                    onSpeakJapanese = onSpeakJapanese,
                    onAddEntryToToday = onAddEntryToToday,
                    onToggleFavorite = onToggleFavorite,
                    onRequestRemoveUnlearned = { pendingRemoveEntry = it },
                    onJumpToAiPasteWithTerm = onJumpToAiPasteWithTerm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    pendingRemoveEntry?.let { entryToRemove ->
        DangerousActionConfirmDialog(
            dangerLevel = DangerLevel.CAUTION,
            title = "移除词条「${entryToRemove.card.targetTerm}」？",
            description = "将从「${entryToRemove.origin.label}」待学池中移除这张未抽学词卡。",
            impactPoints = listOf(
                "仅影响${entryToRemove.origin.label}中的未抽学词条，不影响其他词库与已学历史",
                "内置 549 词库受只读保护，不会被修改",
            ),
            confirmLabel = "确认移除",
            dialogTestTag = "remove_deck_entry_dialog",
            confirmButtonTestTag = "confirm_remove_deck_entry_button",
            onConfirm = {
                pendingRemoveEntry = null
                onRemoveUnlearnedEntry(entryToRemove.normalizedKey)
            },
            onDismiss = { pendingRemoveEntry = null },
        )
    }
}

@Composable
private fun DeckBrowserListView(
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSourceFilter: (DeckSourceFilter) -> Unit,
    onSelectStatusFilter: (DeckStudyStatusFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onOpenEntryPreview: (String) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onRequestRemoveUnlearned: (DeckCatalogEntry) -> Unit,
    onJumpToAiPasteWithTerm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredEntries = uiState.filteredDeckEntries
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val learnedRatio = if (uiState.deckTotalCount == 0) {
        0f
    } else {
        (uiState.deckLearnedCount.toFloat() / uiState.deckTotalCount.toFloat()).coerceIn(0f, 1f)
    }
    val animatedCoverage by animateFloatAsState(
        targetValue = learnedRatio,
        animationSpec = tween(AppMotion.DURATION_EMPHASIZED, easing = AppMotion.EmphasizedDecelerate),
        label = "deck_coverage_progress",
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Compact Header Row (No bulky TopAppBar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("deck_browser_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "词库总览与检索",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "共 ${uiState.deckTotalCount} 词 · 已学 ${uiState.deckLearnedCount} · 待学 ${uiState.deckUnlearnedCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("deck_browser_summary_text"),
                    )
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Luminous Coverage & Source Overview Strip
            val glowColor = MaterialTheme.colorScheme.primary
            val arcColor = MaterialTheme.colorScheme.outlineVariant
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.36f else 0.52f,
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deck_browser_overview_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = if (isDarkSurface) 0.14f else 0.08f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.15f),
                                    radius = size.width * 0.65f,
                                ),
                            )
                            drawCircle(
                                color = arcColor.copy(alpha = if (isDarkSurface) 0.12f else 0.22f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.94f, size.height * 0.08f),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "全库学习覆盖率",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val pct = (learnedRatio * 100f).toInt()
                        Text(
                            text = "$pct%（${uiState.deckLearnedCount}/${uiState.deckTotalCount}）",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { animatedCoverage },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeCap = StrokeCap.Round,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Instant Full-Catalog Search Box
            OutlinedTextField(
                value = uiState.deckSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("检索全库词条、假名、中文释义或例句…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = uiState.deckSearchQuery.isNotEmpty(),
                        enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                    ) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("deck_browser_clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deck_browser_search_input"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Source Pool Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sourceCountMap = mapOf(
                    DeckSourceFilter.ALL to uiState.deckTotalCount,
                    DeckSourceFilter.BUILTIN to uiState.deckBuiltInCount,
                    DeckSourceFilter.CUSTOM to uiState.deckCustomCount,
                    DeckSourceFilter.PREFETCH to uiState.deckPrefetchCount,
                    DeckSourceFilter.PERSONAL to uiState.deckPersonalCount,
                )
                DeckSourceFilter.entries.forEach { source ->
                    val count = sourceCountMap[source] ?: 0
                    FilterChip(
                        selected = uiState.deckSourceFilter == source,
                        onClick = { onSelectSourceFilter(source) },
                        label = { Text("${source.label} ($count)") },
                        modifier = Modifier.testTag("deck_source_filter_${source.name.lowercase()}"),
                    )
                }
            }

            // Secondary Status + Scenario Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckStudyStatusFilter.entries.forEach { status ->
                    FilterChip(
                        selected = uiState.deckStatusFilter == status,
                        onClick = { onSelectStatusFilter(status) },
                        label = {
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier.testTag("deck_status_filter_${status.name.lowercase()}"),
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                StudyScenario.entries.forEach { scenario ->
                    val chipLabel = if (scenario == StudyScenario.MIXED) "全部场景" else scenario.shortLabel
                    FilterChip(
                        selected = uiState.deckScenarioFilter == scenario,
                        onClick = { onSelectScenarioFilter(scenario) },
                        label = {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier.testTag("deck_scenario_filter_${scenario.name.lowercase()}"),
                    )
                }
            }

            // Match count indicator
            val queryTrimmed = uiState.deckSearchQuery.trim()
            val hasActiveFilter = queryTrimmed.isNotEmpty() ||
                uiState.deckSourceFilter != DeckSourceFilter.ALL ||
                uiState.deckStatusFilter != DeckStudyStatusFilter.ALL ||
                uiState.deckScenarioFilter != StudyScenario.MIXED

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (queryTrimmed.isNotEmpty()) {
                        if (filteredEntries.isNotEmpty()) {
                            "已命中 ${filteredEntries.size} 条匹配「$queryTrimmed」的词条"
                        } else {
                            "全库未找到「$queryTrimmed」"
                        }
                    } else {
                        "当前展示 ${filteredEntries.size} 条（点击卡片预览完整解析与例句）"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (queryTrimmed.isNotEmpty() && filteredEntries.isNotEmpty()) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("deck_browser_match_text"),
                )

                if (hasActiveFilter) {
                    Surface(
                        onClick = onResetFilters,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.testTag("deck_reset_filters_inline_button"),
                    ) {
                        Text(
                            text = "重置",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Body: Loading / Empty / List
            val bodyState = when {
                uiState.isDeckCatalogLoading -> 0
                filteredEntries.isEmpty() -> 1
                else -> 2
            }

            AnimatedContent(
                targetState = bodyState,
                transitionSpec = { AppMotion.stateRevealTransform() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "deck_browser_body_transition",
            ) { stateIdx ->
                when (stateIdx) {
                    0 -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("deck_browser_empty_state"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryBooks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(44.dp),
                                )
                                Text(
                                    text = if (queryTrimmed.isNotEmpty()) {
                                        "词库暂未收录「$queryTrimmed」"
                                    } else {
                                        "当前筛选条件下暂无词条"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (queryTrimmed.isNotEmpty()) {
                                        "可直接带入今日页「粘贴原文精解」，让 AI 立刻为你解析并收录为新闪卡。"
                                    } else {
                                        "尝试切换词库来源、学习状态或场景筛选条件。"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                if (queryTrimmed.isNotEmpty()) {
                                    Button(
                                        onClick = { onJumpToAiPasteWithTerm(queryTrimmed) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("deck_jump_to_ai_paste_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "用 AI 精解生成「${queryTrimmed.take(16)}」",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (hasActiveFilter) {
                                    OutlinedButton(
                                        onClick = onResetFilters,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("deck_reset_filters_button"),
                                    ) {
                                        Text("清空全部筛选")
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("deck_browser_list"),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = filteredEntries,
                                key = { it.normalizedKey },
                            ) { entry ->
                                DeckCatalogCardItem(
                                    entry = entry,
                                    showKana = uiState.showKana,
                                    isSpeaking = speakingText != null && speakingText == entry.card.targetTerm.trim(),
                                    onClick = { onOpenEntryPreview(entry.normalizedKey) },
                                    onSpeak = { onSpeakJapanese(entry.card.targetTerm) },
                                    onQuickAddToToday = {
                                        onAddEntryToToday(entry.normalizedKey, false)
                                    },
                                    onToggleFavorite = {
                                        entry.learnedCardId?.let(onToggleFavorite)
                                    },
                                    onRequestRemoveUnlearned = {
                                        onRequestRemoveUnlearned(entry)
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(200, easing = AppMotion.EmphasizedDecelerate),
                                        placementSpec = AppMotion.listPlacementSpring,
                                        fadeOutSpec = tween(150, easing = AppMotion.EmphasizedAccelerate),
                                    ),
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
private fun DeckCatalogCardItem(
    entry: DeckCatalogEntry,
    showKana: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onQuickAddToToday: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestRemoveUnlearned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = entry.card
    val scenarioColors = scenarioColorTokensFor(card.category)
    val favoriteColors = favoriteColorTokens()
    val haptic = LocalHapticFeedback.current
    val canDeleteUnlearned = !entry.isLearned &&
        (entry.origin == DeckOrigin.CUSTOM || entry.origin == DeckOrigin.PREFETCH)

    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("deck_item_${entry.normalizedKey.hashCode()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 11.dp, end = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    // Scenario tag
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scenarioColors.container,
                        contentColor = scenarioColors.content,
                    ) {
                        Text(
                            text = card.category,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        )
                    }

                    // Origin micro-badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = entry.origin.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                        )
                    }

                    // Learning status pill
                    when {
                        entry.isMastered -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "已掌握",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        entry.isLearned -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = "学习中",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }

                        else -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 0.7.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Text(
                                    text = "未抽学",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                // Right action buttons: Speak + Quick Add / Star (+ Delete for unlearned custom/prefetch)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSpeak()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_deck_item_${entry.normalizedKey.hashCode()}"),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isSpeaking) R.string.cd_stop_speaking else R.string.cd_speak_term,
                            ),
                            tint = if (isSpeaking) MaterialTheme.colorScheme.primary else scenarioColors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (entry.isLearned) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(
                                    if (entry.isFavorite) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
                                )
                                onToggleFavorite()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("favorite_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(
                                    if (entry.isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                                ),
                                tint = if (entry.isFavorite) {
                                    favoriteColors.accent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuickAddToToday()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "加入今日学习",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    if (canDeleteUnlearned) {
                        IconButton(
                            onClick = onRequestRemoveUnlearned,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移出待学词库",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = card.targetTerm,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                AnimatedVisibility(
                    visible = showKana && card.kanaReading.isNotBlank(),
                    enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                        shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Text(
                        text = card.kanaReading,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Text(
                    text = card.meaningCn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DeckEntryPreviewView(
    entry: DeckCatalogEntry,
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onRequestRemoveUnlearned: (DeckCatalogEntry) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val learnedId = entry.learnedCardId
    var localPreviewQuizSelection by remember(entry.normalizedKey) { mutableStateOf<Int?>(null) }
    val selectedQuizOption = if (learnedId != null) {
        uiState.quizSelections[learnedId]
    } else {
        localPreviewQuizSelection
    }
    val canDeleteUnlearned = !entry.isLearned &&
        (entry.origin == DeckOrigin.CUSTOM || entry.origin == DeckOrigin.PREFETCH)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Dark Inverse Preview Top Bar (consistent with History / Favorites review banners)
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("deck_preview_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("deck_preview_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回词库列表",
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "${entry.origin.label} · 词卡预览",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            entry.isMastered -> "已在学习库 · 已掌握"
                            entry.isLearned -> "已在学习库 · 待复习"
                            else -> "尚未抽学 · 可直接试听、自测或加入今日学习"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                    onInverseSurface = true,
                )
            }
        }

        // Full FlashcardView Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            FlashcardView(
                card = entry.card,
                showKana = uiState.showKana,
                speakingText = speakingText,
                fontScale = uiState.fontScale,
                selectedQuizOption = selectedQuizOption,
                onSpeakJapanese = onSpeakJapanese,
                onSelectQuizOption = { optionIdx ->
                    if (learnedId != null) {
                        onSelectQuizOption(learnedId, optionIdx)
                    } else {
                        localPreviewQuizSelection = optionIdx
                    }
                },
                onResetQuiz = {
                    if (learnedId != null) {
                        onResetQuiz(learnedId)
                    } else {
                        localPreviewQuizSelection = null
                    }
                },
                onToggleMastered = {
                    if (learnedId != null) {
                        onToggleMastered(learnedId)
                    } else {
                        onAddEntryToToday(entry.normalizedKey, false)
                    }
                },
                onToggleFavorite = {
                    if (learnedId != null) {
                        onToggleFavorite(learnedId)
                    } else {
                        onAddEntryToToday(entry.normalizedKey, true)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Contextual Bottom Dock for Unlearned Entries
        if (!entry.isLearned) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (canDeleteUnlearned) {
                        IconButton(
                            onClick = { onRequestRemoveUnlearned(entry) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("deck_preview_remove_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移出待学词库",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { onAddEntryToToday(entry.normalizedKey, true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("deck_preview_add_favorite_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "加入并收藏",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Button(
                        onClick = { onAddEntryToToday(entry.normalizedKey, false) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("deck_preview_add_today_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "加入今日学习",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

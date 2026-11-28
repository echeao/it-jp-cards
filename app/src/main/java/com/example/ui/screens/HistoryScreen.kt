package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HistoryFilter
import com.example.model.StudyCard
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.KanaTogglePill
import com.example.ui.theme.AppMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyUiState

@Composable
fun HistoryScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (HistoryFilter) -> Unit,
    onCardClick: (cardId: String) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onDeleteCard: (cardId: String) -> Unit,
    onOpenDeckBrowserWithQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredCards = uiState.filteredHistoryCards
    var pendingDeleteCard by remember { mutableStateOf<StudyCard?>(null) }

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
            Spacer(modifier = Modifier.height(12.dp))

            // Search Input
            OutlinedTextField(
                value = uiState.historySearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("搜索词条、假名、中文释义或解析…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = uiState.historySearchQuery.isNotEmpty(),
                        enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                    ) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("clear_search_button"),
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
                    .testTag("history_search_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips + Inline Kana Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.historyFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                        )
                    }
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                )
            }

            // Stats Line + Quick Jump to Full Deck Catalog
            val statsText = buildString {
                append("共 ${uiState.allCards.size} 张 · 已掌握 ${uiState.totalMasteredCount} · 待复习 ${uiState.totalPendingCount}")
                if (uiState.historySearchQuery.isNotBlank() || uiState.historyFilter != HistoryFilter.ALL) {
                    append("（匹配 ${filteredCards.size}）")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = statsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_stats_text"),
                )

                Surface(
                    onClick = { onOpenDeckBrowserWithQuery(uiState.historySearchQuery.trim()) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.testTag("history_open_deck_browser_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryBooks,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "搜全库",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = filteredCards.isEmpty(),
                transitionSpec = { AppMotion.stateRevealTransform() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "history_list_state_transition",
            ) { isEmpty ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = if (uiState.allCards.isEmpty()) "还没有任何历史卡片" else "已学历史中未找到匹配卡片",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (uiState.allCards.isEmpty()) {
                                    "在「今日卡片」抽卡或生成词条后，所有记录都会自动归档在这里方便随时复习。"
                                } else {
                                    "该词可能尚未抽学，仍位于内置 ${uiState.totalBuiltInDeckCount} 词库或自建导入词库中。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            val queryTrimmed = uiState.historySearchQuery.trim()
                            if (queryTrimmed.isNotEmpty() || uiState.totalBuiltInDeckCount > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                FilledTonalButton(
                                    onClick = { onOpenDeckBrowserWithQuery(queryTrimmed) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("history_empty_search_all_decks_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryBooks,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (queryTrimmed.isNotEmpty()) {
                                            "去全量词库（${uiState.totalBuiltInDeckCount}+）检索「${queryTrimmed.take(12)}」"
                                        } else {
                                            "浏览全部词库（${uiState.totalBuiltInDeckCount}+）"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("history_list"),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(items = filteredCards, key = { it.id }) { card ->
                            HistoryCardItem(
                                card = card,
                                showKana = uiState.showKana,
                                isSpeaking = speakingText != null && speakingText == card.targetTerm.trim(),
                                onClick = { onCardClick(card.id) },
                                onSpeak = { onSpeakJapanese(card.targetTerm) },
                                onToggleFavorite = { onToggleFavorite(card.id) },
                                onDelete = { pendingDeleteCard = card },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(
                                        durationMillis = 220,
                                        easing = AppMotion.EmphasizedDecelerate,
                                    ),
                                    placementSpec = AppMotion.listPlacementSpring,
                                    fadeOutSpec = tween(
                                        durationMillis = 160,
                                        easing = AppMotion.EmphasizedAccelerate,
                                    ),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteCard?.let { cardToDelete ->
        val statusTags = buildList {
            if (cardToDelete.isFavorite) add("已收藏星标")
            if (cardToDelete.isMastered) add("已掌握") else add("待复习")
        }.joinToString(" · ")

        DangerousActionConfirmDialog(
            dangerLevel = DangerLevel.CAUTION,
            title = "删除词卡「${cardToDelete.targetTerm}」？",
            description = "将从本地学习历史中移除这张卡片（删除后仍可在底部提示条点击「撤销」快速恢复）。",
            impactPoints = listOf(
                "当前状态：$statusTags（${cardToDelete.category}）",
                "若该词条属于内置或自建离线词库，删除后将重新回到待学池",
            ),
            confirmLabel = "确认删除",
            dialogTestTag = "delete_card_confirm_dialog",
            confirmButtonTestTag = "confirm_delete_card_button",
            onConfirm = {
                pendingDeleteCard = null
                onDeleteCard(cardToDelete.id)
            },
            onDismiss = { pendingDeleteCard = null },
        )
    }
}

@Composable
private fun HistoryCardItem(
    card: StudyCard,
    showKana: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scenarioColors = scenarioColorTokensFor(card.category)
    val favoriteColors = favoriteColorTokens()
    val haptic = LocalHapticFeedback.current

    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_item_${card.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    Text(
                        text = card.createdDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (card.isMastered) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            border = BorderStroke(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "已掌握",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSpeak()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_history_item_${card.id}"),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isSpeaking) R.string.cd_stop_speaking else R.string.cd_speak_term,
                            ),
                            tint = if (isSpeaking) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                scenarioColors.accent
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(
                                if (card.isFavorite) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
                            )
                            onToggleFavorite()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("favorite_history_item_${card.id}"),
                    ) {
                        Icon(
                            imageVector = if (card.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = stringResource(
                                if (card.isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                            ),
                            tint = if (card.isFavorite) {
                                favoriteColors.accent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_history_item_${card.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_card),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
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

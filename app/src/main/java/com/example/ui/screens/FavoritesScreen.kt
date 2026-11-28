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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Style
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.HistoryFilter
import com.example.model.StudyCard
import com.example.ui.components.KanaTogglePill
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyUiState

@Composable
fun FavoritesScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (HistoryFilter) -> Unit,
    onResetFilters: () -> Unit,
    onStartReview: (startCardId: String?) -> Unit,
    onExitReview: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onToggleFavoriteFromList: (cardId: String) -> Unit,
    onToggleFavoriteInReview: (cardId: String) -> Unit,
    onGoToToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reviewDeck = uiState.activeFavoriteReviewCards
    val isReviewing = reviewDeck.isNotEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            AnimatedContent(
                targetState = isReviewing,
                transitionSpec = { AppMotion.stateRevealTransform() },
                modifier = Modifier.fillMaxSize(),
                label = "favorites_mode_transition",
            ) { inReviewMode ->
                if (inReviewMode) {
                    FavoritesDeckReviewView(
                        reviewCards = reviewDeck,
                        initialIndex = uiState.favoriteReviewInitialIndex.coerceIn(0, (reviewDeck.size - 1).coerceAtLeast(0)),
                        showKana = uiState.showKana,
                        speakingText = speakingText,
                        fontScale = uiState.fontScale,
                        quizSelections = uiState.quizSelections,
                        isQuickSwipeMarkEnabled = uiState.isQuickSwipeMarkEnabled,
                        onToggleGlobalKana = onToggleGlobalKana,
                        onToggleQuickSwipeMark = onToggleQuickSwipeMark,
                        onExitReview = onExitReview,
                        onSpeakJapanese = onSpeakJapanese,
                        onSelectQuizOption = onSelectQuizOption,
                        onResetQuiz = onResetQuiz,
                        onToggleMastered = onToggleMastered,
                        onSetCardMastered = onSetCardMastered,
                        onToggleFavorite = onToggleFavoriteInReview,
                    )
                } else {
                    FavoritesListView(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = onToggleGlobalKana,
                        onSearchQueryChange = onSearchQueryChange,
                        onSelectFilter = onSelectFilter,
                        onResetFilters = onResetFilters,
                        onStartReview = onStartReview,
                        onSpeakJapanese = onSpeakJapanese,
                        onToggleFavoriteFromList = onToggleFavoriteFromList,
                        onGoToToday = onGoToToday,
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesListView(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (HistoryFilter) -> Unit,
    onResetFilters: () -> Unit,
    onStartReview: (startCardId: String?) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onToggleFavoriteFromList: (cardId: String) -> Unit,
    onGoToToday: () -> Unit,
) {
    val favoriteCards = uiState.favoriteCards
    val filteredCards = uiState.filteredFavoriteCards

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        FavoritesOverviewHeader(
            totalFavorites = favoriteCards.size,
            pendingFavorites = uiState.favoritePendingCount,
            masteredFavorites = uiState.favoriteMasteredCount,
            filteredCount = filteredCards.size,
            hasActiveFilter = uiState.favoritesSearchQuery.isNotBlank() || uiState.favoritesFilter != HistoryFilter.ALL,
            onStartReview = { onStartReview(null) },
        )

        if (favoriteCards.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.favoritesSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("搜索收藏词条、假名或释义…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = uiState.favoritesSearchQuery.isNotEmpty(),
                        enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                    ) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("clear_favorites_search_button"),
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
                    .testTag("favorites_search_input"),
            )

            Spacer(modifier = Modifier.height(8.dp))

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
                            selected = uiState.favoritesFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("favorites_filter_${filter.name.lowercase()}"),
                        )
                    }
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        AnimatedContent(
            targetState = filteredCards.isEmpty(),
            transitionSpec = { AppMotion.stateRevealTransform() },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "favorites_list_state_transition",
        ) { isEmpty ->
            if (isEmpty) {
                FavoritesEmptyState(
                    hasAnyFavorites = favoriteCards.isNotEmpty(),
                    onResetFilters = onResetFilters,
                    onGoToToday = onGoToToday,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("favorites_list"),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = filteredCards, key = { it.id }) { card ->
                        FavoriteCardItem(
                            card = card,
                            showKana = uiState.showKana,
                            isSpeaking = speakingText != null && speakingText == card.targetTerm.trim(),
                            onClick = { onStartReview(card.id) },
                            onSpeak = { onSpeakJapanese(card.targetTerm) },
                            onUnfavorite = { onToggleFavoriteFromList(card.id) },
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

@Composable
private fun FavoritesOverviewHeader(
    totalFavorites: Int,
    pendingFavorites: Int,
    masteredFavorites: Int,
    filteredCount: Int,
    hasActiveFilter: Boolean,
    onStartReview: () -> Unit,
) {
    val favoriteColors = favoriteColorTokens()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceColor,
        tonalElevation = 1.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("favorites_overview_header"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val glowCenter = Offset(size.width * 0.90f, -size.height * 0.12f)
                    val glowRadius = (size.width * 0.65f).coerceAtLeast(160f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.16f else 0.09f),
                                favoriteColors.container.copy(alpha = if (isDarkSurface) 0.08f else 0.28f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = glowRadius,
                        ),
                    )
                    val arcCenter = Offset(size.width * 0.96f, -size.height * 0.06f)
                    val strokeColor = favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.14f else 0.09f)
                    drawCircle(
                        color = strokeColor,
                        radius = size.height * 0.78f,
                        center = arcCenter,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                    drawCircle(
                        color = strokeColor.copy(alpha = strokeColor.alpha * 0.55f),
                        radius = size.height * 1.18f,
                        center = arcCenter,
                        style = Stroke(width = 0.7.dp.toPx()),
                    )
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(favoriteColors.container.copy(alpha = if (isDarkSurface) 0.85f else 0.95f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = favoriteColors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tab_favorites),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "STARRED · 重点词汇本",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 0.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (totalFavorites > 0) {
                    FilledTonalButton(
                        onClick = onStartReview,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("start_favorites_review_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "开始复习",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            val statsText = buildString {
                append("共 $totalFavorites 张 · 待复习 $pendingFavorites · 已掌握 $masteredFavorites")
                if (hasActiveFilter) {
                    append("（当前匹配 $filteredCount 张）")
                }
            }
            Text(
                text = statsText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("favorites_stats_text"),
            )
        }
    }
}

@Composable
private fun FavoriteCardItem(
    card: StudyCard,
    showKana: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onUnfavorite: () -> Unit,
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
            .testTag("favorite_item_${card.id}"),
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
                        text = card.createdDate.replace("-", "·"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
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
                            .testTag("speak_favorite_item_${card.id}"),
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
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUnfavorite()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_favorite_item_${card.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.cd_remove_favorite),
                            tint = favoriteColors.accent,
                            modifier = Modifier.size(22.dp),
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

@Composable
private fun FavoritesEmptyState(
    hasAnyFavorites: Boolean,
    onResetFilters: () -> Unit,
    onGoToToday: () -> Unit,
) {
    val favoriteColors = favoriteColorTokens()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("favorites_empty_state"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(favoriteColors.container.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (hasAnyFavorites) Icons.Rounded.Search else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = favoriteColors.accent,
                    modifier = Modifier.size(32.dp),
                )
            }

            Text(
                text = if (hasAnyFavorites) "没有符合筛选条件的收藏" else "还没有收藏的词条",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (hasAnyFavorites) {
                    "尝试切换状态筛选或清空搜索关键词。"
                } else {
                    "点击闪卡右上角的星标图标，即可将高频难点 IT 日语词汇收入收藏夹，随时集中复习。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (hasAnyFavorites) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_favorites_filter_button"),
                ) {
                    Text("重置筛选")
                }
            } else {
                FilledTonalButton(
                    onClick = onGoToToday,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("goto_today_from_favorites_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Style,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("前往今日卡片")
                }
            }
        }
    }
}

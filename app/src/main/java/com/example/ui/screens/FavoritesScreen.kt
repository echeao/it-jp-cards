package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LocalAppLanguage
import com.example.model.HistoryFilter
import com.example.model.StudyCard
import com.example.tts.JapaneseTtsManager
import com.example.ui.components.FuriganaText
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.HistorySrsBadgeInfo
import com.example.viewmodel.HistorySrsStatusType
import com.example.viewmodel.StudyCardOperations
import com.example.viewmodel.StudyUiState
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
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
    onSavePersonalNote: (cardId: String, note: String) -> Unit,
    onGoToToday: () -> Unit,
    onReviewPageChanged: (Int) -> Unit = {},
    ttsManager: JapaneseTtsManager? = null,
    onUpdateCommuteAutoPlayConfig: (pendingOnly: Boolean, repeatPerCard: Int, loopDeck: Boolean) -> Unit = { _, _, _ -> },
    onAutoPlayMessage: (String) -> Unit = {},
    onEditCard: ((StudyCard) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val reviewDeck = uiState.activeFavoriteReviewCards
    val isReviewing = reviewDeck.isNotEmpty()
    val reducedMotion = LocalReducedMotion.current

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
                transitionSpec = {
                    AppMotion.hierarchicalTransform(
                        isForward = targetState,
                        reducedMotion = reducedMotion,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                label = "favorites_mode_transition",
            ) { inReviewMode ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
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
                        isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                        onToggleRecallMask = onToggleRecallMask,
                        onSavePersonalNote = onSavePersonalNote,
                        onCurrentPageChanged = onReviewPageChanged,
                        ttsManager = ttsManager,
                        commuteAutoPlayConfig = uiState.commuteAutoPlayConfig,
                        onUpdateCommuteAutoPlayConfig = onUpdateCommuteAutoPlayConfig,
                        onAutoPlayMessage = onAutoPlayMessage,
                        onEditCard = onEditCard,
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
    val appLanguage = LocalAppLanguage.current
    val favoriteCards = uiState.favoriteCards
    val filteredCards = uiState.filteredFavoriteCards
    val hasActiveFilter = uiState.favoritesSearchQuery.isNotBlank() || uiState.favoritesFilter != HistoryFilter.ALL

    if (favoriteCards.isEmpty()) {
        FavoritesEmptyState(
            hasAnyFavorites = false,
            onResetFilters = onResetFilters,
            onGoToToday = onGoToToday,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // ==================== 1. 紧凑单行搜索栏 + 假名开关（对齐历史页） ====================
        FavoritesCompactToolbar(
            searchQuery = uiState.favoritesSearchQuery,
            showKana = uiState.showKana,
            onSearchQueryChange = onSearchQueryChange,
            onToggleGlobalKana = onToggleGlobalKana,
        )

        Spacer(modifier = Modifier.height(4.dp))

        // ==================== 2. 轻量状态筛选胶囊 + 条件一键重置 ====================
        FavoritesFilterRow(
            selectedFilter = uiState.favoritesFilter,
            totalCount = favoriteCards.size,
            pendingCount = uiState.favoritePendingCount,
            masteredCount = uiState.favoriteMasteredCount,
            hasActiveFilter = hasActiveFilter,
            onSelectFilter = onSelectFilter,
            onResetFilters = onResetFilters,
        )

        // ==================== 3. 列表区：概览卡随滚动让位 + 极细描边文具词卡 ====================
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("favorites_list"),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "favorites_overview_header") {
                FavoritesOverviewHeader(
                    totalFavorites = favoriteCards.size,
                    pendingFavorites = uiState.favoritePendingCount,
                    masteredFavorites = uiState.favoriteMasteredCount,
                    filteredCount = filteredCards.size,
                    hasActiveFilter = hasActiveFilter,
                    onStartReview = { onStartReview(null) },
                )
            }

            if (filteredCards.isEmpty()) {
                item(key = "favorites_filtered_empty") {
                    FavoritesEmptyState(
                        hasAnyFavorites = true,
                        onResetFilters = onResetFilters,
                        onGoToToday = onGoToToday,
                        compactInline = true,
                    )
                }
            } else {
                items(items = filteredCards, key = { it.id }) { card ->
                    val isDue = remember(card.id, card.isMastered, card.nextReviewDate, uiState.todayDate) {
                        StudyCardOperations.isDueForReview(card, uiState.todayDate)
                    }
                    val srsInfo = remember(
                        card.id,
                        card.isMastered,
                        card.reviewCount,
                        card.nextReviewDate,
                        uiState.todayDate,
                        appLanguage,
                    ) {
                        StudyCardOperations.buildSrsStatusInfo(card, uiState.todayDate, appLanguage)
                    }
                    FavoriteCardItem(
                        card = card,
                        showKana = uiState.showKana,
                        isDueForReview = isDue,
                        srsInfo = srsInfo,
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

@Composable
private fun FavoritesCompactToolbar(
    searchQuery: String,
    showKana: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleGlobalKana: () -> Unit,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isSearchFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (isSearchFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.72f else 0.65f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.48f else 0.65f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "fav_search_border",
    )
    val searchIconTint by animateColorAsState(
        targetValue = if (isSearchFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "fav_search_icon_tint",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (isSearchFocused) 1.15.dp else 0.9.dp, borderColor),
            modifier = Modifier
                .weight(1f)
                .height(42.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = searchIconTint,
                    modifier = Modifier.size(18.dp),
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.favorites_search_hint),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isSearchFocused = it.isFocused }
                            .testTag("favorites_search_input"),
                    )
                }

                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                ) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .size(34.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("clear_favorites_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        KanaTogglePill(
            showKana = showKana,
            onToggle = onToggleGlobalKana,
        )
    }
}

@Composable
private fun FavoritesFilterRow(
    selectedFilter: HistoryFilter,
    totalCount: Int,
    pendingCount: Int,
    masteredCount: Int,
    hasActiveFilter: Boolean,
    onSelectFilter: (HistoryFilter) -> Unit,
    onResetFilters: () -> Unit,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val filters = listOf(
        Triple(HistoryFilter.ALL, stringResource(R.string.favorites_filter_all), totalCount),
        Triple(HistoryFilter.PENDING, stringResource(R.string.badge_pending_review), pendingCount),
        Triple(HistoryFilter.MASTERED, stringResource(R.string.badge_mastered), masteredCount),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            filters.forEach { (filter, label, count) ->
                val isSelected = selectedFilter == filter
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                    label = "fav_filter_bg_${filter.name}",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                    label = "fav_filter_text_${filter.name}",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.35f else 0.25f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                    },
                    animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                    label = "fav_filter_border_${filter.name}",
                )

                val pillView = LocalView.current
                val pillInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(pillInteraction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = pillInteraction,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                StationeryHaptics.lightTap(pillView)
                                onSelectFilter(filter)
                            },
                        )
                        .testTag("favorites_filter_${filter.name.lowercase()}"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        contentColor = textColor,
                        border = BorderStroke(0.75.dp, borderColor),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = textColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = hasActiveFilter,
            enter = fadeIn(tween(AppMotion.DURATION_FAST)),
            exit = fadeOut(tween(120)),
        ) {
            TextButton(
                onClick = onResetFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("favorites_inline_reset_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_reset),
                    style = MaterialTheme.typography.labelMedium,
                )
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
        shape = RoundedCornerShape(20.dp),
        color = surfaceColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 0.85.dp,
            color = outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.56f),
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
                    val glowRadius = (size.width * 0.62f).coerceAtLeast(150f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.15f else 0.085f),
                                favoriteColors.container.copy(alpha = if (isDarkSurface) 0.07f else 0.24f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = glowRadius,
                        ),
                    )
                    val arcCenter = Offset(size.width * 0.96f, -size.height * 0.08f)
                    val strokeColor = favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.13f else 0.085f)
                    drawCircle(
                        color = strokeColor,
                        radius = size.height * 0.80f,
                        center = arcCenter,
                        style = Stroke(width = 0.75.dp.toPx()),
                    )
                    drawCircle(
                        color = strokeColor.copy(alpha = strokeColor.alpha * 0.55f),
                        radius = size.height * 1.22f,
                        center = arcCenter,
                        style = Stroke(width = 0.65.dp.toPx()),
                    )
                }
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(favoriteColors.container.copy(alpha = if (isDarkSurface) 0.85f else 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = favoriteColors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.favorites_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val baseStats = stringResource(
                        R.string.favorites_stats_fmt,
                        totalFavorites,
                        pendingFavorites,
                        masteredFavorites,
                    )
                    val matchedSuffix = if (hasActiveFilter) {
                        stringResource(R.string.stats_matched_suffix, filteredCount)
                    } else {
                        ""
                    }
                    val statsText = baseStats + matchedSuffix
                    Text(
                        text = statsText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("favorites_stats_text"),
                    )
                }

                if (totalFavorites > 0) {
                    val reviewBtnView = LocalView.current
                    val reviewBtnInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .pressScale(reviewBtnInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = reviewBtnInteraction,
                                indication = null,
                                onClick = {
                                    StationeryHaptics.lightTap(reviewBtnView)
                                    onStartReview()
                                },
                            )
                            .testTag("start_favorites_review_button"),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            ),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.action_start_review),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    softWrap = false,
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
private fun FavoriteCardItem(
    card: StudyCard,
    showKana: Boolean,
    isDueForReview: Boolean,
    srsInfo: HistorySrsBadgeInfo,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onUnfavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scenarioColors = scenarioColorTokensFor(card.category)
    val favoriteColors = favoriteColorTokens()
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val coroutineScope = rememberCoroutineScope()
    val cardInteractionSource = remember { MutableInteractionSource() }

    val enterProgress = remember(card.id) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(card.id, reducedMotion) {
        if (reducedMotion) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 220,
                    easing = AppMotion.EmphasizedDecelerate,
                ),
            )
        }
    }

    val starScale = remember(card.id) { Animatable(1f) }
    val cardBorderColor = if (isDueForReview) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = if (isDarkSurface) 0.35f else 0.28f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.62f)
    }

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = cardInteractionSource,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.85.dp, cardBorderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(cardInteractionSource, pressedScale = 0.985f)
            .graphicsLayer {
                if (!reducedMotion) {
                    val p = enterProgress.value
                    alpha = 0.25f + 0.75f * p
                    translationY = (1f - p) * 10.dp.toPx()
                    val scale = 0.988f + 0.012f * p
                    scaleX = scale
                    scaleY = scale
                }
            }
            .testTag("favorite_item_${card.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 11.dp, end = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 顶栏：场景语义圆点标 + 状态微标 | 右侧：朗读 + 星标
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
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = scenarioColors.container,
                        contentColor = scenarioColors.content,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.5.dp)
                                    .clip(CircleShape)
                                    .background(scenarioColors.accent),
                            )
                            Text(
                                text = card.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (isDueForReview) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_due),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else if (card.isMastered) {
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
                                    text = stringResource(R.string.badge_mastered),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    if (card.wrongCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_wrong_compact, card.wrongCount),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val stopSpeakingCd = stringResource(R.string.cd_stop_speaking)
                    val speakTermCd = stringResource(R.string.cd_speak_term)
                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSpeak()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("speak_favorite_item_${card.id}"),
                    ) {
                        AnimatedContent(
                            targetState = isSpeaking,
                            transitionSpec = {
                                fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                            },
                            label = "fav_speak_icon_${card.id}",
                        ) { speaking ->
                            if (speaking) {
                                StationeryAudioWave(
                                    isPlaying = true,
                                    color = MaterialTheme.colorScheme.primary,
                                    size = 18.dp,
                                    modifier = Modifier.semantics {
                                        contentDescription = stopSpeakingCd
                                    },
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = speakTermCd,
                                    tint = scenarioColors.accent,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            if (!reducedMotion) {
                                coroutineScope.launch {
                                    starScale.animateTo(
                                        targetValue = 0.80f,
                                        animationSpec = tween(70, easing = AppMotion.EmphasizedAccelerate),
                                    )
                                    starScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                            onUnfavorite()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_favorite_item_${card.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.cd_remove_favorite),
                            tint = favoriteColors.accent,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = starScale.value
                                    scaleY = starScale.value
                                },
                        )
                    }
                }
            }

            // 正文核心信息：词条 + 假名 + 释义
            Column(
                modifier = Modifier.padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FuriganaText(
                    text = card.targetTerm,
                    kanaReading = card.kanaReading,
                    showKana = showKana,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    rubyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    rubyGap = 1.dp,
                    lineGap = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = card.meaningCn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            // 个人项目备注单行浅底预览（与历史页视觉统一）
            if (card.personalNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp)
                        .testTag("favorite_note_preview_${card.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.cd_personal_note),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = card.personalNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 极细等宽足标：日期 · SRS 复习排期/逾期状态
            val srsColor = when (srsInfo.type) {
                HistorySrsStatusType.DUE -> MaterialTheme.colorScheme.tertiary
                HistorySrsStatusType.SCHEDULED -> MaterialTheme.colorScheme.secondary
                HistorySrsStatusType.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1.dp, end = 6.dp)
                    .testTag("favorite_srs_footer_${card.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = card.createdDate.replace("-", "·"),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Text(
                    text = srsInfo.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (srsInfo.type == HistorySrsStatusType.DUE) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = srsColor,
                    maxLines = 1,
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
    compactInline: Boolean = false,
) {
    val favoriteColors = favoriteColorTokens()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (compactInline) Modifier.padding(vertical = 36.dp) else Modifier.fillMaxSize())
            .testTag("favorites_empty_state"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(favoriteColors.container.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (hasAnyFavorites) Icons.Rounded.Search else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = favoriteColors.accent,
                    modifier = Modifier.size(28.dp),
                )
            }

            Text(
                text = if (hasAnyFavorites) {
                    stringResource(R.string.favorites_empty_filtered_title)
                } else {
                    stringResource(R.string.favorites_empty_title)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (hasAnyFavorites) {
                    stringResource(R.string.favorites_empty_filtered_desc)
                } else {
                    stringResource(R.string.favorites_empty_desc)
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
                    Text(stringResource(R.string.action_reset_filters))
                }
            } else {
                val ctaView = LocalView.current
                val ctaInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        StationeryHaptics.lightTap(ctaView)
                        onGoToToday()
                    },
                    interactionSource = ctaInteraction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .pressScale(ctaInteraction, pressedScale = 0.96f)
                        .testTag("goto_today_from_favorites_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Style,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_goto_today))
                }
            }
        }
    }
}

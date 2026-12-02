package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LocalAppLanguage
import com.example.model.HistoryFilter
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.tts.JapaneseTtsManager
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.viewmodel.StudyCardOperations
import com.example.viewmodel.StudyUiState

@Composable
fun HistoryScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (HistoryFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onStartDueReview: (startCardId: String?) -> Unit,
    onExitDueReview: () -> Unit,
    onCardClick: (cardId: String) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onSavePersonalNote: (cardId: String, note: String) -> Unit,
    onDeleteCard: (cardId: String) -> Unit,
    onOpenDeckBrowserWithQuery: (String) -> Unit,
    onDueReviewPageChanged: (Int) -> Unit = {},
    ttsManager: JapaneseTtsManager? = null,
    onUpdateCommuteAutoPlayConfig: (pendingOnly: Boolean, repeatPerCard: Int, loopDeck: Boolean) -> Unit = { _, _, _ -> },
    onAutoPlayMessage: (String) -> Unit = {},
    onEditCard: ((StudyCard) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dueReviewDeck = uiState.activeHistoryDueReviewCards
    val isReviewingDue = dueReviewDeck.isNotEmpty()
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
                targetState = isReviewingDue,
                transitionSpec = {
                    AppMotion.hierarchicalTransform(
                        isForward = targetState,
                        reducedMotion = reducedMotion,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                label = "history_due_review_mode_transition",
            ) { inDueReview ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                if (inDueReview) {
                    FavoritesDeckReviewView(
                        reviewCards = dueReviewDeck,
                        initialIndex = uiState.historyDueReviewInitialIndex.coerceIn(
                            0,
                            (dueReviewDeck.size - 1).coerceAtLeast(0),
                        ),
                        showKana = uiState.showKana,
                        speakingText = speakingText,
                        fontScale = uiState.fontScale,
                        quizSelections = uiState.quizSelections,
                        isQuickSwipeMarkEnabled = uiState.isQuickSwipeMarkEnabled,
                        onToggleGlobalKana = onToggleGlobalKana,
                        onToggleQuickSwipeMark = onToggleQuickSwipeMark,
                        onExitReview = onExitDueReview,
                        onSpeakJapanese = onSpeakJapanese,
                        onSelectQuizOption = onSelectQuizOption,
                        onResetQuiz = onResetQuiz,
                        onToggleMastered = onToggleMastered,
                        onSetCardMastered = onSetCardMastered,
                        onToggleFavorite = onToggleFavorite,
                        isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                        onToggleRecallMask = onToggleRecallMask,
                        onSavePersonalNote = onSavePersonalNote,
                        onCurrentPageChanged = onDueReviewPageChanged,
                        ttsManager = ttsManager,
                        commuteAutoPlayConfig = uiState.commuteAutoPlayConfig,
                        onUpdateCommuteAutoPlayConfig = onUpdateCommuteAutoPlayConfig,
                        onAutoPlayMessage = onAutoPlayMessage,
                        onEditCard = onEditCard,
                        bannerTitle = stringResource(R.string.history_due_review_banner_title),
                        bannerTestTag = "history_due_review_mode_banner",
                    )
                } else {
                    HistoryListContent(
                        uiState = uiState,
                        speakingText = speakingText,
                        onToggleGlobalKana = onToggleGlobalKana,
                        onSearchQueryChange = onSearchQueryChange,
                        onSelectFilter = onSelectFilter,
                        onSelectScenarioFilter = onSelectScenarioFilter,
                        onResetFilters = onResetFilters,
                        onStartDueReview = onStartDueReview,
                        onCardClick = onCardClick,
                        onSpeakJapanese = onSpeakJapanese,
                        onToggleFavorite = onToggleFavorite,
                        onDeleteCard = onDeleteCard,
                        onOpenDeckBrowserWithQuery = onOpenDeckBrowserWithQuery,
                    )
                }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryListContent(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (HistoryFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onStartDueReview: (startCardId: String?) -> Unit,
    onCardClick: (cardId: String) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onDeleteCard: (cardId: String) -> Unit,
    onOpenDeckBrowserWithQuery: (String) -> Unit,
) {
    val appLanguage = LocalAppLanguage.current
    val filteredCards = uiState.filteredHistoryCards
    val groupedSections = remember(filteredCards, uiState.todayDate, appLanguage) {
        StudyCardOperations.groupHistoryCardsByDate(filteredCards, uiState.todayDate, appLanguage)
    }
    var pendingDeleteCard by remember { mutableStateOf<StudyCard?>(null) }
    var isScenarioDrawerExpanded by rememberSaveable { mutableStateOf(false) }

    val hasActiveFilter = uiState.historySearchQuery.isNotBlank() ||
        uiState.historyFilter != HistoryFilter.ALL ||
        uiState.historyScenarioFilter != StudyScenario.MIXED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // 固定顶部极简工具栏（42dp 紧凑搜索胶囊 + 假名开关 + 全库入口）
        HistoryCompactToolbar(
            searchQuery = uiState.historySearchQuery,
            showKana = uiState.showKana,
            onSearchQueryChange = onSearchQueryChange,
            onToggleGlobalKana = onToggleGlobalKana,
            onOpenDeckBrowser = { onOpenDeckBrowserWithQuery(uiState.historySearchQuery.trim()) },
        )

        Spacer(modifier = Modifier.height(8.dp))

        // 固定单排轻量状态胶囊 + 右侧可折叠场景筛选抽屉
        HistoryFilterBar(
            selectedFilter = uiState.historyFilter,
            selectedScenario = uiState.historyScenarioFilter,
            dueCount = uiState.dueReviewCount,
            mistakeCount = uiState.mistakeCount,
            isScenarioDrawerExpanded = isScenarioDrawerExpanded,
            onSelectFilter = onSelectFilter,
            onToggleScenarioDrawer = { isScenarioDrawerExpanded = !isScenarioDrawerExpanded },
            onSelectScenarioFilter = { scenario ->
                onSelectScenarioFilter(scenario)
            },
        )

        Spacer(modifier = Modifier.height(6.dp))

        val reducedMotion = LocalReducedMotion.current
        AnimatedContent(
            targetState = filteredCards.isEmpty(),
            transitionSpec = { AppMotion.stateRevealTransform(reducedMotion = reducedMotion) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "history_list_state_transition",
        ) { isEmpty ->
            if (isEmpty) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (uiState.allCards.isNotEmpty()) {
                        HistoryArchiveOverviewCard(
                            totalCount = uiState.allCards.size,
                            masteredCount = uiState.totalMasteredCount,
                            pendingCount = uiState.totalPendingCount,
                            dueCount = uiState.dueReviewCount,
                            mistakeCount = uiState.mistakeCount,
                            filteredCount = 0,
                            hasActiveFilter = hasActiveFilter,
                            onStartDueReview = { onStartDueReview(null) },
                            onResetFilters = {
                                isScenarioDrawerExpanded = false
                                onResetFilters()
                            },
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }

                    HistoryEmptyState(
                        uiState = uiState,
                        hasActiveFilter = hasActiveFilter,
                        onResetFilters = {
                            isScenarioDrawerExpanded = false
                            onResetFilters()
                        },
                        onOpenDeckBrowserWithQuery = onOpenDeckBrowserWithQuery,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("history_list"),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    // 可随列表平滑滚走的微光档案概览卡（含 SRS 到期复习入口 + 统计）
                    item(key = "history_archive_overview") {
                        HistoryArchiveOverviewCard(
                            totalCount = uiState.allCards.size,
                            masteredCount = uiState.totalMasteredCount,
                            pendingCount = uiState.totalPendingCount,
                            dueCount = uiState.dueReviewCount,
                            mistakeCount = uiState.mistakeCount,
                            filteredCount = filteredCards.size,
                            hasActiveFilter = hasActiveFilter,
                            onStartDueReview = { onStartDueReview(null) },
                            onResetFilters = {
                                isScenarioDrawerExpanded = false
                                onResetFilters()
                            },
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }

                    // 按学习日期吸顶分组展示词卡
                    groupedSections.forEach { section ->
                        stickyHeader(key = "date_header_${section.dateKey}") {
                            HistoryDateSectionHeader(
                                dateKey = section.dateKey,
                                displayLabel = section.displayLabel,
                                count = section.cards.size,
                            )
                        }

                        items(items = section.cards, key = { it.id }) { card ->
                            val isDue = StudyCardOperations.isDueForReview(card, uiState.todayDate)
                            val srsInfo = remember(
                                card.id,
                                card.isMastered,
                                card.reviewCount,
                                card.nextReviewDate,
                                card.createdDate,
                                uiState.todayDate,
                                appLanguage,
                            ) {
                                StudyCardOperations.buildSrsStatusInfo(card, uiState.todayDate, appLanguage)
                            }
                            HistoryCardItem(
                                card = card,
                                showKana = uiState.showKana,
                                isDueForReview = isDue,
                                srsInfo = srsInfo,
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
        val favLabel = stringResource(R.string.badge_favorited_star)
        val statusLabel = stringResource(
            if (cardToDelete.isMastered) R.string.badge_mastered else R.string.badge_pending_review,
        )
        val statusTags = buildList {
            if (cardToDelete.isFavorite) add(favLabel)
            add(statusLabel)
        }.joinToString(" · ")

        DangerousActionConfirmDialog(
            dangerLevel = DangerLevel.CAUTION,
            title = stringResource(R.string.history_delete_card_title, cardToDelete.targetTerm),
            description = stringResource(R.string.history_delete_card_desc),
            impactPoints = listOf(
                stringResource(
                    R.string.history_delete_card_impact_status,
                    statusTags,
                    "（${cardToDelete.category}）",
                ),
                stringResource(R.string.history_delete_card_impact_pool),
            ),
            confirmLabel = stringResource(R.string.history_delete_confirm),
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
private fun HistoryEmptyState(
    uiState: StudyUiState,
    hasActiveFilter: Boolean,
    onResetFilters: () -> Unit,
    onOpenDeckBrowserWithQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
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
                text = when {
                    uiState.allCards.isEmpty() -> stringResource(R.string.history_empty_no_cards_title)
                    uiState.historyFilter == HistoryFilter.DUE -> stringResource(R.string.history_empty_no_due_title)
                    uiState.historyFilter == HistoryFilter.MISTAKES -> stringResource(R.string.history_empty_no_mistakes_title)
                    else -> stringResource(R.string.history_empty_no_match_title)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    uiState.allCards.isEmpty() -> stringResource(R.string.history_empty_no_cards_desc)
                    uiState.historyFilter == HistoryFilter.DUE -> stringResource(R.string.history_empty_no_due_desc)
                    uiState.historyFilter == HistoryFilter.MISTAKES -> stringResource(R.string.history_empty_no_mistakes_desc)
                    else -> stringResource(R.string.history_empty_no_match_desc)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (hasActiveFilter) {
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.testTag("history_reset_filters_button"),
                ) {
                    Text(stringResource(R.string.deck_browser_reset_filters))
                }
            }

            val queryTrimmed = uiState.historySearchQuery.trim()
            if (queryTrimmed.isNotEmpty() || uiState.totalBuiltInDeckCount > 0) {
                val view = LocalView.current
                val btnInteraction = remember { MutableInteractionSource() }
                Spacer(modifier = Modifier.height(2.dp))
                FilledTonalButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onOpenDeckBrowserWithQuery(queryTrimmed)
                    },
                    interactionSource = btnInteraction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(btnInteraction, pressedScale = 0.96f)
                        .testTag("history_empty_search_all_decks_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (queryTrimmed.isNotEmpty()) {
                            stringResource(R.string.history_empty_search_all_decks_query, queryTrimmed.take(12))
                        } else {
                            stringResource(R.string.history_empty_browse_all_decks)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

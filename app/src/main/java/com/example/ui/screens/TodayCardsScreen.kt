package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.model.StudyScenario
import com.example.ui.components.DailySummaryDialog
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.ShimmerFlashcardSkeleton
import com.example.ui.components.SwipeableMarkCard
import com.example.ui.components.WeeklyTrendChip
import com.example.ui.components.WeeklyTrendExpandedPanel
import com.example.ui.theme.AppMotion
import com.example.ui.theme.MonoCounterStyle
import com.example.viewmodel.StudyUiState
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private enum class TodayBodyMode {
    GENERATING,
    EMPTY,
    CARDS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayCardsScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onToggleGeneratorPanel: () -> Unit,
    onToggleTrendExpanded: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
    onSelectScenario: (StudyScenario) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onUpdatePasteSourceText: (String) -> Unit,
    onSetAutoFavoritePastedCards: (Boolean) -> Unit,
    onGenerateCards: () -> Unit,
    onExtractCardsFromPastedText: () -> Unit,
    onDrawOfflineCards: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onExitHistoryReview: () -> Unit,
    onGoToSettings: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onRefreshDailySummary: () -> Unit,
    onDismissDailySummary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val reviewingCard = uiState.reviewingHistoryCard

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            // Real-Time Offline Status Banner
            AnimatedVisibility(
                visible = !uiState.isOnline,
                enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        .testTag("offline_status_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "当前离线 · 本地离线词库余 ${uiState.totalOfflineAvailableCount} 张（支持零流量抽卡）",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // History Review Mode Dark Banner (with inline Kana toggle + Back)
            AnimatedVisibility(
                visible = reviewingCard != null,
                enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                Surface(
                    onClick = onExitHistoryReview,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        .testTag("history_review_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回今日",
                                tint = MaterialTheme.colorScheme.inversePrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "历史复习 · 返回今日",
                                style = MaterialTheme.typography.labelLarge,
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
            }

            AnimatedContent(
                targetState = reviewingCard,
                contentKey = { it?.id ?: "today_mode" },
                transitionSpec = { AppMotion.stateRevealTransform() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "review_mode_transition",
            ) { activeReviewCard ->
                if (activeReviewCard != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        FlashcardView(
                            card = activeReviewCard,
                            showKana = uiState.showKana,
                            speakingText = speakingText,
                            fontScale = uiState.fontScale,
                            selectedQuizOption = uiState.quizSelections[activeReviewCard.id],
                            onSpeakJapanese = onSpeakJapanese,
                            onSelectQuizOption = { idx -> onSelectQuizOption(activeReviewCard.id, idx) },
                            onResetQuiz = { onResetQuiz(activeReviewCard.id) },
                            onToggleMastered = { onToggleMastered(activeReviewCard.id) },
                            onToggleFavorite = { onToggleFavorite(activeReviewCard.id) },
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        val todayCards = uiState.todayCards
                        val totalToday = todayCards.size
                        val masteredToday = uiState.todayMasteredCount
                        val targetProgress = if (totalToday == 0) 0f else masteredToday.toFloat() / totalToday.toFloat()
                        val animatedProgress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = tween(
                                durationMillis = AppMotion.DURATION_EMPHASIZED,
                                easing = AppMotion.EmphasizedDecelerate,
                            ),
                            label = "today_progress",
                        )

                        val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shadowElevation = if (isDarkSurface) 0.dp else 1.dp,
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDarkSurface) 0.36f else 0.52f,
                                ),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "今日 $masteredToday/$totalToday",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.testTag("today_progress_text"),
                                            )

                                            WeeklyTrendChip(
                                                weeklyMasteredCount = uiState.weeklyMasteredCount,
                                                weeklyStreakDays = uiState.weeklyStreakDays,
                                                isExpanded = uiState.isTrendExpanded,
                                                onToggleExpanded = onToggleTrendExpanded,
                                            )
                                        }

                                        LinearProgressIndicator(
                                            progress = { animatedProgress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.5.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = MaterialTheme.colorScheme.secondary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            strokeCap = StrokeCap.Round,
                                        )
                                    }

                                    KanaTogglePill(
                                        showKana = uiState.showKana,
                                        onToggle = onToggleGlobalKana,
                                    )

                                    if (todayCards.isNotEmpty() && !uiState.isGenerating) {
                                        val swipePillContainer by animateColorAsState(
                                            targetValue = if (uiState.isQuickSwipeMarkEnabled) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                                            label = "swipe_pill_container",
                                        )
                                        val swipePillContent by animateColorAsState(
                                            targetValue = if (uiState.isQuickSwipeMarkEnabled) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                                            label = "swipe_pill_content",
                                        )
                                        Surface(
                                            onClick = onToggleQuickSwipeMark,
                                            shape = RoundedCornerShape(10.dp),
                                            color = swipePillContainer,
                                            contentColor = swipePillContent,
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("quick_swipe_mode_toggle"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                    contentDescription = if (uiState.isQuickSwipeMarkEnabled) {
                                                        "切换为自由滑页"
                                                    } else {
                                                        "开启左右划卡标记"
                                                    },
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = if (uiState.isQuickSwipeMarkEnabled) "划卡" else "滑页",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }

                                    FilledTonalButton(
                                        onClick = onToggleGeneratorPanel,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("toggle_generator_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isGeneratorExpanded) {
                                                Icons.Rounded.ExpandLess
                                            } else {
                                                Icons.Rounded.Add
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = if (uiState.isGeneratorExpanded) "收起" else "抽卡",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                WeeklyTrendExpandedPanel(
                                    stats = uiState.lastSevenDaysStats,
                                    weeklyMasteredCount = uiState.weeklyMasteredCount,
                                    weeklyStreakDays = uiState.weeklyStreakDays,
                                    isExpanded = uiState.isTrendExpanded,
                                )

                                AnimatedVisibility(
                                    visible = uiState.isGeneratorExpanded,
                                    enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                                        expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                                    exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                                        shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                                ) {
                                    GeneratorPanel(
                                        selectedScenario = uiState.selectedScenario,
                                        batchCount = uiState.dailyBatchCount,
                                        isGenerating = uiState.isGenerating,
                                        isOnline = uiState.isOnline,
                                        hasApiKey = uiState.apiKey.isNotBlank(),
                                        modelName = uiState.modelName,
                                        prefetchQueueCount = uiState.prefetchQueueCount,
                                        availableCustomDeckCount = uiState.availableCustomDeckCount,
                                        availableBuiltInCount = uiState.availableBuiltInCount,
                                        pasteSourceText = uiState.pasteSourceText,
                                        autoFavoritePastedCards = uiState.autoFavoritePastedCards,
                                        pasteModeRequestVersion = uiState.pasteModeRequestVersion,
                                        onSelectScenario = onSelectScenario,
                                        onSelectBatchCount = onSelectBatchCount,
                                        onUpdatePasteSourceText = onUpdatePasteSourceText,
                                        onSetAutoFavoritePastedCards = onSetAutoFavoritePastedCards,
                                        onGenerate = onGenerateCards,
                                        onExtractFromPastedText = onExtractCardsFromPastedText,
                                        onDrawOffline = onDrawOfflineCards,
                                        onOpenDeckBrowser = onOpenDeckBrowser,
                                        onGoToSettings = onGoToSettings,
                                    )
                                }
                            }
                        }

                        val bodyMode = when {
                            uiState.isGenerating -> TodayBodyMode.GENERATING
                            todayCards.isEmpty() -> TodayBodyMode.EMPTY
                            else -> TodayBodyMode.CARDS
                        }

                        AnimatedContent(
                            targetState = bodyMode,
                            transitionSpec = { AppMotion.stateRevealTransform() },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            label = "today_body_mode_transition",
                        ) { mode ->
                            when (mode) {
                                TodayBodyMode.GENERATING -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        ShimmerFlashcardSkeleton(
                                            batchCount = uiState.dailyBatchCount,
                                            modelName = uiState.modelName,
                                        )
                                    }
                                }

                                TodayBodyMode.EMPTY -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        EmptyTodayState(
                                            hasApiKey = uiState.apiKey.isNotBlank(),
                                            isOnline = uiState.isOnline,
                                            offlineTotalAvailable = uiState.totalOfflineAvailableCount,
                                            batchCount = uiState.dailyBatchCount,
                                            onDrawOffline = onDrawOfflineCards,
                                            onGoToSettings = onGoToSettings,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                            ) {
                                                FilledTonalButton(
                                                    onClick = onOpenDailySummary,
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("daily_summary_button"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Summarize,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "今日小结",
                                                        style = MaterialTheme.typography.labelLarge,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                TodayBodyMode.CARDS -> {
                                    if (todayCards.isNotEmpty()) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            val pagerState = rememberPagerState(
                                                initialPage = 0,
                                                pageCount = { todayCards.size },
                                            )
                                            val flingBehavior = PagerDefaults.flingBehavior(
                                                state = pagerState,
                                                pagerSnapDistance = PagerSnapDistance.atMost(1),
                                                snapPositionalThreshold = 0.32f,
                                            )

                                            LaunchedEffect(uiState.pagerJumpVersion) {
                                                if (uiState.pagerJumpVersion > 0 && todayCards.isNotEmpty()) {
                                                    pagerState.animateScrollToPage(0)
                                                }
                                            }

                                            HorizontalPager(
                                                state = pagerState,
                                                flingBehavior = flingBehavior,
                                                beyondViewportPageCount = 1,
                                                userScrollEnabled = !uiState.isQuickSwipeMarkEnabled,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                pageSpacing = 10.dp,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .testTag("today_cards_pager"),
                                            ) { pageIndex ->
                                                val card = todayCards.getOrNull(pageIndex) ?: return@HorizontalPager
                                                val pageOffset = (
                                                    (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                                                ).absoluteValue.coerceIn(0f, 1f)

                                                SwipeableMarkCard(
                                                    cardId = card.id,
                                                    enabled = uiState.isQuickSwipeMarkEnabled,
                                                    onSwipeMastered = {
                                                        onSetCardMastered(card.id, true)
                                                        if (pageIndex < todayCards.lastIndex) {
                                                            scope.launch {
                                                                pagerState.animateScrollToPage(pageIndex + 1)
                                                            }
                                                        }
                                                    },
                                                    onSwipePending = {
                                                        onSetCardMastered(card.id, false)
                                                        if (pageIndex < todayCards.lastIndex) {
                                                            scope.launch {
                                                                pagerState.animateScrollToPage(pageIndex + 1)
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.graphicsLayer {
                                                        val scale = lerp(0.95f, 1f, 1f - pageOffset)
                                                        scaleX = scale
                                                        scaleY = scale
                                                        alpha = lerp(0.75f, 1f, 1f - pageOffset)
                                                        translationY = lerp(8f, 0f, 1f - pageOffset)
                                                    },
                                                ) {
                                                    FlashcardView(
                                                        card = card,
                                                        showKana = uiState.showKana,
                                                        speakingText = speakingText,
                                                        fontScale = uiState.fontScale,
                                                        selectedQuizOption = uiState.quizSelections[card.id],
                                                        onSpeakJapanese = onSpeakJapanese,
                                                        onSelectQuizOption = { opt -> onSelectQuizOption(card.id, opt) },
                                                        onResetQuiz = { onResetQuiz(card.id) },
                                                        onToggleMastered = { onToggleMastered(card.id) },
                                                        onToggleFavorite = { onToggleFavorite(card.id) },
                                                        showSwipeHint = uiState.isQuickSwipeMarkEnabled,
                                                    )
                                                }
                                            }

                                            // Single Sleek Bottom Dock: Prev / Rolling Counter / Next + 今日小结
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 1.dp,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        FilledTonalIconButton(
                                                            onClick = {
                                                                val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                                                scope.launch { pagerState.animateScrollToPage(prev) }
                                                            },
                                                            enabled = pagerState.currentPage > 0,
                                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                            ),
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("prev_card_button"),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                                contentDescription = "上一张",
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                        }

                                                        Surface(
                                                            shape = RoundedCornerShape(16.dp),
                                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                                    .semantics(mergeDescendants = true) {}
                                                                    .testTag("pager_counter_text"),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                AnimatedContent(
                                                                    targetState = pagerState.currentPage + 1,
                                                                    transitionSpec = {
                                                                        AppMotion.rollingNumberTransform(
                                                                            isIncrementing = targetState >= initialState,
                                                                        )
                                                                    },
                                                                    label = "pager_number_roll",
                                                                ) { pageNumber ->
                                                                    Text(
                                                                        text = "$pageNumber",
                                                                        style = MonoCounterStyle,
                                                                        color = MaterialTheme.colorScheme.onSurface,
                                                                    )
                                                                }
                                                                Text(
                                                                    text = " / ${todayCards.size}",
                                                                    style = MonoCounterStyle,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                        }

                                                        FilledTonalIconButton(
                                                            onClick = {
                                                                val next = (pagerState.currentPage + 1).coerceAtMost(todayCards.lastIndex)
                                                                scope.launch { pagerState.animateScrollToPage(next) }
                                                            },
                                                            enabled = pagerState.currentPage < todayCards.lastIndex,
                                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                            ),
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("next_card_button"),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                                contentDescription = "下一张",
                                                                modifier = Modifier.size(22.dp),
                                                            )
                                                        }
                                                    }

                                                    FilledTonalButton(
                                                        onClick = onOpenDailySummary,
                                                        shape = RoundedCornerShape(12.dp),
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .height(40.dp)
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("daily_summary_button"),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Summarize,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "今日小结",
                                                            style = MaterialTheme.typography.labelLarge,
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
                    }
                }
            }
        }

        if (uiState.isSummaryDialogVisible) {
            DailySummaryDialog(
                todayDate = uiState.todayDate,
                todayCards = uiState.todayCards,
                showKana = uiState.showKana,
                hasApiKey = uiState.apiKey.isNotBlank(),
                isGenerating = uiState.isGeneratingSummary,
                summary = uiState.dailySummary,
                errorMessage = uiState.dailySummaryError,
                onSpeakJapanese = onSpeakJapanese,
                onRefreshSummary = onRefreshDailySummary,
                onGoToSettings = onGoToSettings,
                onDismiss = onDismissDailySummary,
            )
        }
    }
}

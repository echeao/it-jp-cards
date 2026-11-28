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
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.GeminiModelOptions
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
    onGenerateCards: () -> Unit,
    onDrawOfflineCards: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onExitHistoryReview: () -> Unit,
    onGoToSettings: () -> Unit,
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
                            text = "当前离线 · 缓冲池 ${uiState.prefetchQueueCount} 张 · 精选库余 ${uiState.availableBuiltInCount} 张",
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
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Unified Slim Top Control Header (Progress + Trend Chip + Quick Swipe + Generate)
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
                                    // Left: Compact Progress Label + Inline 7-Day Trend Chip + Slim Progress Bar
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

                                    // Right: Inline Kana Toggle + Quick-Swipe Mode Pill + Generate Pill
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
                                            text = if (uiState.isGeneratorExpanded) "收起" else "生成",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                // Expandable 7-Day Learning Trend Chart Panel (Hidden by Default)
                                WeeklyTrendExpandedPanel(
                                    stats = uiState.lastSevenDaysStats,
                                    weeklyMasteredCount = uiState.weeklyMasteredCount,
                                    weeklyStreakDays = uiState.weeklyStreakDays,
                                    isExpanded = uiState.isTrendExpanded,
                                )

                                // Collapsible Generation Panel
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
                                        availableBuiltInCount = uiState.availableBuiltInCount,
                                        onSelectScenario = onSelectScenario,
                                        onSelectBatchCount = onSelectBatchCount,
                                        onGenerate = onGenerateCards,
                                        onDrawOffline = onDrawOfflineCards,
                                        onGoToSettings = onGoToSettings,
                                    )
                                }
                            }
                        }

                        // Main Content: Shimmer Skeleton while Generating -> Empty State -> HorizontalPager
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
                                            offlineTotalAvailable = uiState.prefetchQueueCount + uiState.availableBuiltInCount,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeneratorPanel(
    selectedScenario: StudyScenario,
    batchCount: Int,
    isGenerating: Boolean,
    isOnline: Boolean,
    hasApiKey: Boolean,
    modelName: String,
    prefetchQueueCount: Int,
    availableBuiltInCount: Int,
    onSelectScenario: (StudyScenario) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onGenerate: () -> Unit,
    onDrawOffline: () -> Unit,
    onGoToSettings: () -> Unit,
) {
    var scenarioMenuExpanded by remember { mutableStateOf(false) }
    val totalOfflineAvailable = prefetchQueueCount + availableBuiltInCount

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("generator_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                    text = "生成数量",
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

            if (isOnline && !hasApiKey) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "未设 API Key（可先用离线精选库）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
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

            if (!isOnline) {
                Button(
                    onClick = onDrawOffline,
                    enabled = totalOfflineAvailable > 0,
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
                            "离线抽取 ${batchCount} 张卡片（可用 $totalOfflineAvailable 张）"
                        } else {
                            "离线卡片已全部学完"
                        },
                    )
                }
            } else {
                Button(
                    onClick = onGenerate,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_cards_button"),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("正在生成 ${batchCount} 张卡片（$modelName）…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI 生成 ${batchCount} 张 IT 日语卡片")
                    }
                }

                OutlinedButton(
                    onClick = onDrawOffline,
                    enabled = !isGenerating && totalOfflineAvailable > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("offline_draw_secondary_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OfflineBolt,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "离线抽卡（缓冲池 $prefetchQueueCount · 精选库余 $availableBuiltInCount）",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTodayState(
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
                !isOnline -> "当前处于离线状态，可直接从通勤缓冲池或内置 IT 日语精选库抽取卡片开始复习。"
                hasApiKey -> "在上方选择目标场景与张数，点击 AI 生成或直接离线抽卡即可开启今日训练。"
                else -> "可直接先体验内置 IT 日语精选库离线抽卡，或前往「设置 / 备份」填入 Gemini API Key 无限生成新卡。"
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

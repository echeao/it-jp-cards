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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentPasteSearch
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.SwipeableMarkCard
import com.example.ui.components.WeeklyTrendChip
import com.example.ui.components.WeeklyTrendExpandedPanel
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoCounterStyle
import com.example.ui.theme.favoriteColorTokens
import com.example.viewmodel.StudyUiState
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private enum class TodayBodyMode {
    GENERATING,
    EMPTY,
    CARDS,
}

private enum class GeneratorPanelMode(val label: String) {
    OFFLINE_DRAW("离线优先抽卡"),
    PASTE_ANALYZE("粘贴原文精解"),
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
                                            text = if (uiState.isGeneratorExpanded) "收起" else "抽卡",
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

                                // Collapsible Offline-First Draw & Paste-to-AI Panel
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

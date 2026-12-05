package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.data.AppLocaleManager
import com.example.model.CommuteAutoPlayPhase
import com.example.model.AppTab
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.tts.JapaneseTtsManager
import com.example.ui.components.CommuteAutoPlayControlBar
import com.example.ui.components.CommuteAutoPlayCoordinatorEffect
import com.example.ui.components.CommuteAutoPlayToggleButton
import com.example.ui.components.DailySummaryDialog
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.MasteryProgressHairline
import com.example.ui.components.ParsedCardsReviewSheet
import com.example.ui.components.QuickSwipeTogglePill
import com.example.ui.components.RecallMaskTogglePill
import com.example.ui.components.RollingCounterText
import com.example.ui.components.ShimmerFlashcardSkeleton
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.SwipeableMarkCard
import com.example.ui.components.WeeklyTrendBottomSheet
import com.example.ui.components.WeeklyTrendChip
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MonoCounterStyle
import com.example.viewmodel.StudyUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private enum class TodayBodyMode {
    LOADING,
    GENERATING,
    EMPTY,
    CARDS,
}

@Composable
fun TodayCardsScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onToggleGlobalKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
    onToggleGeneratorPanel: () -> Unit,
    onToggleTrendExpanded: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
    onSelectScenario: (StudyScenario) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onUpdatePasteSourceText: (String) -> Unit,
    onSetAutoFavoritePastedCards: (Boolean) -> Unit,
    onGenerateCards: () -> Unit,
    onExtractCardsFromPastedText: () -> Unit,
    onExtractCardsFromImageUri: (Uri) -> Unit = {},
    onSystemPickerUnavailable: () -> Unit = {},
    onOpenMistakeCard: (String) -> Unit = {},
    onDrawOfflineCards: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onSavePersonalNote: (cardId: String, note: String) -> Unit,
    onStartDueReview: () -> Unit,
    onExitHistoryReview: () -> Unit,
    onGoToSettings: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onRefreshDailySummary: () -> Unit,
    onDismissDailySummary: () -> Unit,
    onToggleParsedCardSelection: (String) -> Unit = {},
    onSelectAllParsedCards: () -> Unit = {},
    onClearAllParsedCardSelections: () -> Unit = {},
    onConfirmImportParsedCards: () -> Unit = {},
    onDismissParsedCardReview: () -> Unit = {},
    onTodayPagerPositionChanged: (cardId: String?, pageIndex: Int) -> Unit = { _, _ -> },
    onConsumeTodayPagerJump: (version: Int, landedCardId: String?, landedPageIndex: Int) -> Unit = { _, _, _ -> },
    ttsManager: JapaneseTtsManager? = null,
    onUpdateCommuteAutoPlayConfig: (pendingOnly: Boolean, repeatPerCard: Int, loopDeck: Boolean) -> Unit = { _, _, _ -> },
    onAutoPlayMessage: (String) -> Unit = {},
    onEditCard: ((StudyCard) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val reviewingCard = uiState.reviewingHistoryCard
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isAutoPlayActive by rememberSaveable { mutableStateOf(false) }
    var autoPlayPhase by remember { mutableStateOf(CommuteAutoPlayPhase.IDLE) }
    var autoPlayRepeat by remember { mutableIntStateOf(1) }

    LaunchedEffect(reviewingCard != null, uiState.isGeneratorExpanded, uiState.todayCards.isEmpty()) {
        if (reviewingCard != null || uiState.isGeneratorExpanded || uiState.todayCards.isEmpty()) {
            if (isAutoPlayActive) {
                ttsManager?.stop()
                isAutoPlayActive = false
            }
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onExtractCardsFromImageUri(uri)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
        ) {
            // History Review Mode Dark Banner (with inline Kana & Recall toggles + Back)
            AnimatedVisibility(
                visible = reviewingCard != null,
                enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                val isReturningToHistory = uiState.reviewReturnTab == AppTab.HISTORY
                val backCd = stringResource(
                    if (isReturningToHistory) R.string.cd_back_history else R.string.cd_back_today,
                )
                val bannerTitle = stringResource(
                    if (isReturningToHistory) {
                        R.string.today_history_review_banner_from_history
                    } else {
                        R.string.today_history_review_banner
                    },
                )
                val backInteractionSource = remember { MutableInteractionSource() }
                // 淘汰旧版深色反色黑砖条，升级为与收藏/到期专享复习及词库总览 100% 同源的无框和纸轻顶行
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 2.dp)
                        .testTag("history_review_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .pressScale(backInteractionSource, pressedScale = 0.96f)
                            .clickable(
                                interactionSource = backInteractionSource,
                                indication = null,
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onExitHistoryReview()
                                },
                            )
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = backCd,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = bannerTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    KanaTogglePill(
                        showKana = uiState.showKana,
                        onToggle = onToggleGlobalKana,
                    )

                    RecallMaskTogglePill(
                        isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                        onToggle = onToggleRecallMask,
                    )
                }
            }

            AnimatedContent(
                targetState = reviewingCard,
                contentKey = { it?.id ?: "today_mode" },
                transitionSpec = {
                    AppMotion.hierarchicalTransform(
                        isForward = targetState != null,
                        reducedMotion = reducedMotion,
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                label = "review_mode_transition",
            ) { activeReviewCard ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                if (activeReviewCard != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                            onSavePersonalNote = { note -> onSavePersonalNote(activeReviewCard.id, note) },
                            onEditCard = onEditCard?.let { edit -> { edit(activeReviewCard) } },
                        )
                    }
                } else {
                    val todayCards = uiState.todayCards
                    val totalToday = todayCards.size
                    val masteredToday = uiState.todayMasteredCount
                    val targetProgress = if (totalToday == 0) 0f else masteredToday.toFloat() / totalToday.toFloat()
                    val isAllMastered = totalToday > 0 && masteredToday == totalToday

                    var prevMasteredToday by remember(uiState.todayDate) { mutableIntStateOf(masteredToday) }
                    var celebrationCount by remember(uiState.todayDate) { mutableIntStateOf(0) }
                    val progressPopScale = remember(uiState.todayDate) { Animatable(1f) }
                    LaunchedEffect(masteredToday, totalToday, reducedMotion) {
                        if (totalToday > 0 && masteredToday == totalToday && prevMasteredToday < totalToday) {
                            celebrationCount += 1
                            StationeryHaptics.celebrate(view)
                            if (!reducedMotion) {
                                progressPopScale.snapTo(0.94f)
                                progressPopScale.animateTo(
                                    targetValue = 1.09f,
                                    animationSpec = tween(115, easing = AppMotion.EmphasizedDecelerate),
                                )
                                progressPopScale.animateTo(1f, AppMotion.celebrationSpring())
                            }
                        }
                        prevMasteredToday = masteredToday
                    }

                    val progressLabelColor by animateColorAsState(
                        targetValue = if (isAllMastered) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                        label = "today_progress_label_color",
                    )

                    Column(modifier = Modifier.fillMaxSize()) {
                        // ==================== 极简无框顶行 + 3dp 进度发丝线 ====================
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val progressSemantics = stringResource(
                                        R.string.today_progress_semantics,
                                        masteredToday,
                                        totalToday,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = progressPopScale.value
                                                scaleY = progressPopScale.value
                                            }
                                            .clearAndSetSemantics {
                                                text = AnnotatedString(progressSemantics)
                                            }
                                            .testTag("today_progress_text"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.today_progress_prefix),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = progressLabelColor,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        // 标题前缀与数字间保留 2.dp 呼吸空隙，避免贴紧
                                        Spacer(modifier = Modifier.width(2.dp))
                                        RollingCounterText(
                                            value = masteredToday,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = progressLabelColor,
                                        )
                                        Text(
                                            text = "/$totalToday",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = progressLabelColor,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }

                                    WeeklyTrendChip(
                                        weeklyMasteredCount = uiState.weeklyMasteredCount,
                                        weeklyStreakDays = uiState.weeklyStreakDays,
                                        isExpanded = uiState.isTrendExpanded,
                                        onToggleExpanded = onToggleTrendExpanded,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (todayCards.isNotEmpty()) {
                                        CommuteAutoPlayToggleButton(
                                            isActive = isAutoPlayActive,
                                            onToggle = {
                                                if (isAutoPlayActive) {
                                                    ttsManager?.stop()
                                                    isAutoPlayActive = false
                                                } else {
                                                    isAutoPlayActive = true
                                                }
                                            },
                                        )

                                        TodayTopActionPill(
                                            label = stringResource(R.string.today_action_summary),
                                            icon = Icons.Rounded.Summarize,
                                            isPrimary = false,
                                            onClick = onOpenDailySummary,
                                            modifier = Modifier.testTag("daily_summary_button"),
                                        )
                                    }

                                    TodayTopActionPill(
                                        label = stringResource(R.string.today_action_draw),
                                        icon = Icons.Rounded.Add,
                                        isPrimary = true,
                                        onClick = onToggleGeneratorPanel,
                                        modifier = Modifier.testTag("toggle_generator_button"),
                                    )
                                }
                            }

                            MasteryProgressHairline(
                                progress = targetProgress,
                                celebrationKey = celebrationCount,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                fillColor = MaterialTheme.colorScheme.secondary,
                            )
                        }

                        // ==================== 单槽位智能状态微条（最多显示 1 条，杜绝多层叠压） ====================
                        val showDueBanner = !uiState.isLoadingInitial && uiState.dueReviewCount > 0
                        val showOfflineOnlyBanner = !uiState.isLoadingInitial && !showDueBanner && !uiState.isOnline

                        AnimatedVisibility(
                            visible = showDueBanner || showOfflineOnlyBanner,
                            enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                                expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                            exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                                shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                        ) {
                            if (showDueBanner) {
                                val dueInteractionSource = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onStartDueReview()
                                    },
                                    interactionSource = dueInteractionSource,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(
                                        alpha = if (isDarkSurface) 0.48f else 0.62f,
                                    ),
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 6.dp)
                                        .pressScale(dueInteractionSource, pressedScale = 0.985f)
                                        .testTag("today_due_review_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            val duePrefix = stringResource(
                                                R.string.today_due_banner_prefix,
                                                uiState.dueReviewCount,
                                            )
                                            val dueMistakes = if (uiState.mistakeCount > 0) {
                                                stringResource(R.string.today_due_banner_mistakes, uiState.mistakeCount)
                                            } else {
                                                ""
                                            }
                                            val dueOffline = if (!uiState.isOnline) {
                                                stringResource(R.string.today_due_banner_offline)
                                            } else {
                                                ""
                                            }
                                            val dueLabel = duePrefix + dueMistakes + dueOffline
                                            Text(
                                                text = dueLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.today_due_banner_cta),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = MaterialTheme.colorScheme.tertiary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 6.dp)
                                        .testTag("offline_status_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.today_offline_banner,
                                                uiState.totalOfflineAvailableCount,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // ==================== 主内容区（超大主卡视口） ====================
                        val bodyMode = when {
                            uiState.isLoadingInitial -> TodayBodyMode.LOADING
                            uiState.isGenerating -> TodayBodyMode.GENERATING
                            todayCards.isEmpty() -> TodayBodyMode.EMPTY
                            else -> TodayBodyMode.CARDS
                        }

                        AnimatedContent(
                            targetState = bodyMode,
                            transitionSpec = {
                                if (initialState == TodayBodyMode.LOADING) {
                                    fadeIn(tween(if (reducedMotion) 0 else 120)) togetherWith
                                        fadeOut(tween(if (reducedMotion) 0 else 80))
                                } else {
                                    AppMotion.stateRevealTransform(reducedMotion = reducedMotion)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            label = "today_body_mode_transition",
                        ) { mode ->
                            when (mode) {
                                TodayBodyMode.LOADING -> {
                                    InitialTodayLoadingPlaceholder(
                                        isDarkSurface = isDarkSurface,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("today_initial_loading_placeholder"),
                                    )
                                }

                                TodayBodyMode.GENERATING -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        ShimmerFlashcardSkeleton(
                                            batchCount = uiState.effectiveBatchCount,
                                            modelName = uiState.modelName,
                                            isPasteAnalysis = uiState.isGeneratingFromPaste,
                                            isImageAnalysis = uiState.isGeneratingFromImage,
                                        )
                                    }
                                }

                                TodayBodyMode.EMPTY -> {
                                    EmptyTodayState(
                                        hasApiKey = uiState.apiKey.isNotBlank(),
                                        isOnline = uiState.isOnline,
                                        offlineTotalAvailable = uiState.totalOfflineAvailableCount,
                                        batchCount = uiState.effectiveBatchCount,
                                        onDrawOffline = onDrawOfflineCards,
                                        onOpenGeneratorSheet = onToggleGeneratorPanel,
                                        onOpenDailySummary = onOpenDailySummary,
                                        onGoToSettings = onGoToSettings,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                TodayBodyMode.CARDS -> {
                                    if (todayCards.isNotEmpty()) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            val initialPage = remember {
                                                uiState.resolveTodayPagerIndex().coerceIn(0, todayCards.lastIndex)
                                            }
                                            val pagerState = rememberPagerState(
                                                initialPage = initialPage,
                                                pageCount = { todayCards.size },
                                            )
                                            val latestTodayCards by rememberUpdatedState(todayCards)
                                            val latestHasPendingJump by rememberUpdatedState(uiState.hasPendingTodayPagerJump)
                                            val latestOnPageChanged by rememberUpdatedState(onTodayPagerPositionChanged)
                                            val latestOnConsumeJump by rememberUpdatedState(onConsumeTodayPagerJump)

                                            LaunchedEffect(pagerState) {
                                                snapshotFlow { pagerState.currentPage }
                                                    .distinctUntilChanged()
                                                    .collect { page ->
                                                        if (!latestHasPendingJump) {
                                                            val card = latestTodayCards.getOrNull(page)
                                                            if (card != null) {
                                                                latestOnPageChanged(card.id, page)
                                                            }
                                                        }
                                                    }
                                            }

                                            DisposableEffect(pagerState) {
                                                onDispose {
                                                    if (!latestHasPendingJump && latestTodayCards.isNotEmpty()) {
                                                        val page = pagerState.targetPage.coerceIn(0, latestTodayCards.lastIndex)
                                                        val card = latestTodayCards.getOrNull(page)
                                                        if (card != null) {
                                                            latestOnPageChanged(card.id, page)
                                                        }
                                                    }
                                                }
                                            }

                                            val flingBehavior = PagerDefaults.flingBehavior(
                                                state = pagerState,
                                                pagerSnapDistance = PagerSnapDistance.atMost(1),
                                                snapPositionalThreshold = 0.32f,
                                            )

                                            LaunchedEffect(
                                                uiState.pagerJumpVersion,
                                                uiState.consumedPagerJumpVersion,
                                                uiState.pagerTargetCardId,
                                            ) {
                                                if (uiState.hasPendingTodayPagerJump && latestTodayCards.isNotEmpty()) {
                                                    val targetIndex = uiState.pagerTargetCardId
                                                        ?.let { id -> latestTodayCards.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
                                                        ?: 0
                                                    if (pagerState.currentPage != targetIndex) {
                                                        pagerState.animateScrollToPage(targetIndex)
                                                    }
                                                    val landedCard = latestTodayCards.getOrNull(targetIndex)
                                                    latestOnConsumeJump(uiState.pagerJumpVersion, landedCard?.id, targetIndex)
                                                }
                                            }

                                            CommuteAutoPlayCoordinatorEffect(
                                                isActive = isAutoPlayActive,
                                                cards = todayCards,
                                                pagerState = pagerState,
                                                config = uiState.commuteAutoPlayConfig,
                                                ttsManager = ttsManager,
                                                onPhaseChanged = { phase, rep ->
                                                    autoPlayPhase = phase
                                                    autoPlayRepeat = rep
                                                },
                                                onStopAutoPlay = { isAutoPlayActive = false },
                                                onFeedbackMessage = onAutoPlayMessage,
                                            )

                                            HorizontalPager(
                                                state = pagerState,
                                                flingBehavior = flingBehavior,
                                                beyondViewportPageCount = 1,
                                                userScrollEnabled = !uiState.isQuickSwipeMarkEnabled,
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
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
                                                        if (isAutoPlayActive) {
                                                            ttsManager?.stop()
                                                            isAutoPlayActive = false
                                                        }
                                                        onSetCardMastered(card.id, true)
                                                        if (pageIndex < todayCards.lastIndex) {
                                                            scope.launch {
                                                                pagerState.animateScrollToPage(pageIndex + 1)
                                                            }
                                                        }
                                                    },
                                                    onSwipePending = {
                                                        if (isAutoPlayActive) {
                                                            ttsManager?.stop()
                                                            isAutoPlayActive = false
                                                        }
                                                        onSetCardMastered(card.id, false)
                                                        if (pageIndex < todayCards.lastIndex) {
                                                            scope.launch {
                                                                pagerState.animateScrollToPage(pageIndex + 1)
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.graphicsLayer {
                                                        if (!reducedMotion) {
                                                            val scale = lerp(0.95f, 1f, 1f - pageOffset)
                                                            scaleX = scale
                                                            scaleY = scale
                                                            alpha = lerp(0.76f, 1f, 1f - pageOffset)
                                                            translationY = lerp(8f, 0f, 1f - pageOffset)
                                                        }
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
                                                        isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                                                        onSavePersonalNote = { note -> onSavePersonalNote(card.id, note) },
                                                        onEditCard = onEditCard?.let { edit -> { edit(card) } },
                                                    )
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = isAutoPlayActive,
                                                enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                                                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                                                exit = fadeOut(tween(120, easing = AppMotion.EmphasizedAccelerate)) +
                                                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                            ) {
                                                val cfg = uiState.commuteAutoPlayConfig
                                                CommuteAutoPlayControlBar(
                                                    phase = autoPlayPhase,
                                                    currentRepeat = autoPlayRepeat,
                                                    config = cfg,
                                                    onTogglePendingOnly = {
                                                        onUpdateCommuteAutoPlayConfig(!cfg.pendingOnly, cfg.safeRepeatPerCard, cfg.loopDeck)
                                                    },
                                                    onToggleRepeatCount = {
                                                        val nextRepeat = if (cfg.safeRepeatPerCard >= 2) 1 else 2
                                                        onUpdateCommuteAutoPlayConfig(cfg.pendingOnly, nextRepeat, cfg.loopDeck)
                                                    },
                                                    onToggleLoopDeck = {
                                                        onUpdateCommuteAutoPlayConfig(cfg.pendingOnly, cfg.safeRepeatPerCard, !cfg.loopDeck)
                                                    },
                                                    onStop = {
                                                        ttsManager?.stop()
                                                        isAutoPlayActive = false
                                                    },
                                                )
                                            }

                                            // ==================== 悬浮底坞：翻页导航 + 单手阅读辅助开关 ====================
                                            TodayFloatingStudyDock(
                                                currentPage = pagerState.currentPage,
                                                totalPages = todayCards.size,
                                                showKana = uiState.showKana,
                                                isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                                                isQuickSwipeMarkEnabled = uiState.isQuickSwipeMarkEnabled,
                                                isDarkSurface = isDarkSurface,
                                                onPrevCard = {
                                                    if (isAutoPlayActive) {
                                                        ttsManager?.stop()
                                                        isAutoPlayActive = false
                                                    }
                                                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                                    scope.launch { pagerState.animateScrollToPage(prev) }
                                                },
                                                onNextCard = {
                                                    if (isAutoPlayActive) {
                                                        ttsManager?.stop()
                                                        isAutoPlayActive = false
                                                    }
                                                    val next = (pagerState.currentPage + 1).coerceAtMost(todayCards.lastIndex)
                                                    scope.launch { pagerState.animateScrollToPage(next) }
                                                },
                                                onToggleKana = onToggleGlobalKana,
                                                onToggleRecallMask = onToggleRecallMask,
                                                onToggleQuickSwipeMark = onToggleQuickSwipeMark,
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

        // ==================== 底部弹窗层：抽卡/粘贴原文 · 七日趋势 · 今日小结 ====================
        if (uiState.isGeneratorExpanded && !uiState.isLoadingInitial && !uiState.isGenerating && reviewingCard == null) {
            GeneratorBottomSheet(
                selectedScenario = uiState.selectedScenario,
                batchCount = uiState.effectiveBatchCount,
                batchOptions = uiState.effectiveBatchOptions,
                modelTierLabel = stringResource(
                    AppLocaleManager.batchTierLabelRes(uiState.activeModelProfile.tier),
                ),
                maxPasteExtractCards = uiState.activeModelProfile.maxPasteExtractCards,
                isGenerating = uiState.isGenerating,
                isOnline = uiState.isOnline,
                hasApiKey = uiState.apiKey.isNotBlank(),
                modelName = uiState.modelName,
                currentModelQuota = uiState.currentModelQuota,
                prefetchQueueCount = uiState.prefetchQueueCount,
                availableCustomDeckCount = uiState.availableCustomDeckCount,
                availableBuiltInCount = uiState.availableBuiltInCount,
                pasteSourceText = uiState.pasteSourceText,
                autoFavoritePastedCards = uiState.autoFavoritePastedCards,
                pasteModeRequestVersion = uiState.pasteModeRequestVersion,
                offlineDrawModeRequestVersion = uiState.offlineDrawModeRequestVersion,
                onSelectScenario = onSelectScenario,
                onSelectBatchCount = onSelectBatchCount,
                onUpdatePasteSourceText = onUpdatePasteSourceText,
                onSetAutoFavoritePastedCards = onSetAutoFavoritePastedCards,
                onGenerate = onGenerateCards,
                onExtractFromPastedText = onExtractCardsFromPastedText,
                onPickImageForExtraction = {
                    runCatching {
                        pickImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }.onFailure {
                        onSystemPickerUnavailable()
                    }
                },
                onDrawOffline = onDrawOfflineCards,
                onOpenDeckBrowser = onOpenDeckBrowser,
                onGoToSettings = onGoToSettings,
                onDismiss = onToggleGeneratorPanel,
            )
        }

        if (uiState.hasPendingParsedReview && reviewingCard == null) {
            ParsedCardsReviewSheet(
                cards = uiState.pendingParsedCards,
                selectedCardIds = uiState.selectedParsedCardIds,
                duplicateTermKeys = uiState.parsedDuplicateTermKeys,
                showKana = uiState.showKana,
                autoFavoritePastedCards = uiState.autoFavoritePastedCards,
                speakingText = speakingText,
                onToggleSelectCard = onToggleParsedCardSelection,
                onSelectAll = onSelectAllParsedCards,
                onClearAll = onClearAllParsedCardSelections,
                onSetAutoFavorite = onSetAutoFavoritePastedCards,
                onSpeakJapanese = onSpeakJapanese,
                onConfirmImport = onConfirmImportParsedCards,
                onDismiss = onDismissParsedCardReview,
            )
        }

        if (uiState.isTrendExpanded && reviewingCard == null) {
            WeeklyTrendBottomSheet(
                stats = uiState.lastSevenDaysStats,
                weeklyMasteredCount = uiState.weeklyMasteredCount,
                weeklyStreakDays = uiState.weeklyStreakDays,
                insights = uiState.learningInsights,
                onOpenMistakeCard = { cardId ->
                    onToggleTrendExpanded()
                    onOpenMistakeCard(cardId)
                },
                onDismiss = onToggleTrendExpanded,
            )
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
                speakingText = speakingText,
            )
        }
    }
}

@Composable
private fun TodayTopActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onClick()
                },
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isPrimary) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
            },
            contentColor = if (isPrimary) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            // 次级按钮统一 0.6.dp 极细描边，与趋势/盲听胶囊材质一致
            border = if (isPrimary) {
                BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
            } else {
                BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
            },
            modifier = Modifier.height(32.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun TodayFloatingStudyDock(
    currentPage: Int,
    totalPages: Int,
    showKana: Boolean,
    isRecallMaskEnabled: Boolean,
    isQuickSwipeMarkEnabled: Boolean,
    isDarkSurface: Boolean,
    onPrevCard: () -> Unit,
    onNextCard: () -> Unit,
    onToggleKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val prevInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 0.5.dp,
        border = BorderStroke(
            width = 0.85.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isDarkSurface) 0.38f else 0.58f,
            ),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp)
            .testTag("today_floating_dock"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 8.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // 左侧：翻页导航（< 1/5 >），适度收敛箭头宽度以平衡右侧开关组呼吸感
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                IconButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onPrevCard()
                    },
                    enabled = currentPage > 0,
                    interactionSource = prevInteractionSource,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                    ),
                    modifier = Modifier
                        .width(34.dp)
                        .heightIn(min = 48.dp)
                        .pressScale(prevInteractionSource, pressedScale = 0.90f, enabled = currentPage > 0)
                        .testTag("prev_card_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_card),
                        modifier = Modifier.size(20.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("pager_counter_text"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = currentPage + 1,
                        transitionSpec = {
                            AppMotion.rollingNumberTransform(
                                isIncrementing = targetState >= initialState,
                                reducedMotion = reducedMotion,
                            )
                        },
                        label = "pager_number_roll",
                    ) { pageNumber ->
                        Text(
                            text = "$pageNumber",
                            style = MonoCounterStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "/$totalPages",
                        style = MonoCounterStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onNextCard()
                    },
                    enabled = currentPage < totalPages - 1,
                    interactionSource = nextInteractionSource,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                    ),
                    modifier = Modifier
                        .width(34.dp)
                        .heightIn(min = 48.dp)
                        .pressScale(
                            nextInteractionSource,
                            pressedScale = 0.90f,
                            enabled = currentPage < totalPages - 1,
                        )
                        .testTag("next_card_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_card),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // 极细竖向发丝分割线
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            )

            // 右侧：单手拇指阅读辅助开关组（假名 · 遮罩 · 划卡/滑页）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                KanaTogglePill(
                    showKana = showKana,
                    onToggle = onToggleKana,
                    compactDock = true,
                )
                RecallMaskTogglePill(
                    isRecallMaskEnabled = isRecallMaskEnabled,
                    onToggle = onToggleRecallMask,
                    compactDock = true,
                )
                QuickSwipeTogglePill(
                    isQuickSwipeMarkEnabled = isQuickSwipeMarkEnabled,
                    onToggle = onToggleQuickSwipeMark,
                )
            }
        }
    }
}

/**
 * 冷启动极端慢盘兜底（超过首帧拦截超时）时的静谧文具风占位卡片，避免误闪「今日还没有卡片」空状态。
 */
@Composable
private fun InitialTodayLoadingPlaceholder(
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 0.85.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (isDarkSurface) 0.40f else 0.55f,
                ),
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.46f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.68f)),
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 0.85.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (isDarkSurface) 0.35f else 0.48f,
                ),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(bottom = 2.dp),
        ) {}
    }
}


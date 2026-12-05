package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.CommuteAutoPlayConfig
import com.example.model.CommuteAutoPlayPhase
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.tts.JapaneseTtsManager
import com.example.ui.components.CommuteAutoPlayControlBar
import com.example.ui.components.CommuteAutoPlayCoordinatorEffect
import com.example.ui.components.CommuteAutoPlayToggleButton
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.MasteryProgressHairline
import com.example.ui.components.QuickSwipeTogglePill
import com.example.ui.components.RecallMaskTogglePill
import com.example.ui.components.RollingCounterText
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.SwipeableMarkCard
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MonoCounterStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
internal fun FavoritesDeckReviewView(
    reviewCards: List<StudyCard>,
    initialIndex: Int,
    showKana: Boolean,
    speakingText: String?,
    fontScale: ReadingFontScale,
    quizSelections: Map<String, Int>,
    isQuickSwipeMarkEnabled: Boolean,
    onToggleGlobalKana: () -> Unit,
    onToggleQuickSwipeMark: () -> Unit,
    onExitReview: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onSetCardMastered: (cardId: String, mastered: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    isRecallMaskEnabled: Boolean = false,
    onToggleRecallMask: () -> Unit = {},
    onSavePersonalNote: ((cardId: String, note: String) -> Unit)? = null,
    onCurrentPageChanged: (Int) -> Unit = {},
    ttsManager: JapaneseTtsManager? = null,
    commuteAutoPlayConfig: CommuteAutoPlayConfig = CommuteAutoPlayConfig(),
    onUpdateCommuteAutoPlayConfig: (pendingOnly: Boolean, repeatPerCard: Int, loopDeck: Boolean) -> Unit = { _, _, _ -> },
    onAutoPlayMessage: (String) -> Unit = {},
    onEditCard: ((StudyCard) -> Unit)? = null,
    bannerTitle: String = stringResource(R.string.favorites_review_banner_title),
    bannerTestTag: String = "favorites_review_banner",
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isAutoPlayActive by rememberSaveable(bannerTestTag) { mutableStateOf(false) }
    var autoPlayPhase by remember { mutableStateOf(CommuteAutoPlayPhase.IDLE) }
    var autoPlayRepeat by remember { mutableIntStateOf(1) }
    val safeInitialPage = if (reviewCards.isEmpty()) 0 else initialIndex.coerceIn(0, reviewCards.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeInitialPage,
        pageCount = { reviewCards.size },
    )
    val latestOnPageChanged by rememberUpdatedState(onCurrentPageChanged)
    val latestReviewSize by rememberUpdatedState(reviewCards.size)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (latestReviewSize > 0) {
                    latestOnPageChanged(page.coerceIn(0, latestReviewSize - 1))
                }
            }
    }
    DisposableEffect(pagerState) {
        onDispose {
            if (latestReviewSize > 0) {
                latestOnPageChanged(pagerState.targetPage.coerceIn(0, latestReviewSize - 1))
            }
        }
    }
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.32f,
    )
    val masteredInDeck = reviewCards.count { it.isMastered }
    val targetProgress = if (reviewCards.isEmpty()) 0f else masteredInDeck.toFloat() / reviewCards.size.toFloat()

    var prevMasteredInDeck by remember(bannerTestTag) { mutableIntStateOf(masteredInDeck) }
    var celebrationCount by remember(bannerTestTag) { mutableIntStateOf(0) }
    val badgePopScale = remember(bannerTestTag) { Animatable(1f) }
    LaunchedEffect(masteredInDeck, reviewCards.size, reducedMotion) {
        if (reviewCards.isNotEmpty() && masteredInDeck == reviewCards.size && prevMasteredInDeck < reviewCards.size) {
            celebrationCount += 1
            StationeryHaptics.celebrate(view)
            if (!reducedMotion) {
                badgePopScale.snapTo(0.92f)
                badgePopScale.animateTo(
                    targetValue = 1.12f,
                    animationSpec = tween(115, easing = AppMotion.EmphasizedDecelerate),
                )
                badgePopScale.animateTo(1f, AppMotion.celebrationSpring())
            }
        }
        prevMasteredInDeck = masteredInDeck
    }

    val backInteractionSource = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxSize()) {
        // ==================== 极简无框返回顶行 + 3dp 进度发丝线（同步今日页质感，绝不截断） ====================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .pressScale(backInteractionSource, pressedScale = 0.97f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = backInteractionSource,
                            indication = null,
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                if (isAutoPlayActive) {
                                    ttsManager?.stop()
                                    isAutoPlayActive = false
                                }
                                onExitReview()
                            },
                        )
                        .testTag(bannerTestTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = if (isDarkSurface) 0.78f else 0.88f,
                        ),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_exit_favorites_review),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Text(
                        text = bannerTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (reviewCards.isNotEmpty()) {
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
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(
                            alpha = if (isDarkSurface) 0.72f else 0.82f,
                        ),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.graphicsLayer {
                            scaleX = badgePopScale.value
                            scaleY = badgePopScale.value
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .clearAndSetSemantics {
                                    text = AnnotatedString("$masteredInDeck/${reviewCards.size}")
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RollingCounterText(
                                    value = masteredInDeck,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "/${reviewCards.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            MasteryProgressHairline(
                progress = targetProgress,
                celebrationKey = celebrationCount,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                fillColor = MaterialTheme.colorScheme.secondary,
            )
        }

        CommuteAutoPlayCoordinatorEffect(
            isActive = isAutoPlayActive,
            cards = reviewCards,
            pagerState = pagerState,
            config = commuteAutoPlayConfig,
            ttsManager = ttsManager,
            onPhaseChanged = { phase, rep ->
                autoPlayPhase = phase
                autoPlayRepeat = rep
            },
            onStopAutoPlay = { isAutoPlayActive = false },
            onFeedbackMessage = onAutoPlayMessage,
        )

        // ==================== 主闪卡视口 ====================
        HorizontalPager(
            state = pagerState,
            flingBehavior = flingBehavior,
            beyondViewportPageCount = 1,
            userScrollEnabled = !isQuickSwipeMarkEnabled,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            pageSpacing = 10.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("favorites_review_pager"),
        ) { pageIndex ->
            val card = reviewCards.getOrNull(pageIndex) ?: return@HorizontalPager
            val pageOffset = (
                (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
            ).absoluteValue.coerceIn(0f, 1f)

            SwipeableMarkCard(
                cardId = card.id,
                enabled = isQuickSwipeMarkEnabled,
                onSwipeMastered = {
                    if (isAutoPlayActive) {
                        ttsManager?.stop()
                        isAutoPlayActive = false
                    }
                    onSetCardMastered(card.id, true)
                    if (pageIndex < reviewCards.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                    }
                },
                onSwipePending = {
                    if (isAutoPlayActive) {
                        ttsManager?.stop()
                        isAutoPlayActive = false
                    }
                    onSetCardMastered(card.id, false)
                    if (pageIndex < reviewCards.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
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
                    showKana = showKana,
                    speakingText = speakingText,
                    fontScale = fontScale,
                    selectedQuizOption = quizSelections[card.id],
                    onSpeakJapanese = onSpeakJapanese,
                    onSelectQuizOption = { opt -> onSelectQuizOption(card.id, opt) },
                    onResetQuiz = { onResetQuiz(card.id) },
                    onToggleMastered = { onToggleMastered(card.id) },
                    onToggleFavorite = { onToggleFavorite(card.id) },
                    showSwipeHint = isQuickSwipeMarkEnabled,
                    isRecallMaskEnabled = isRecallMaskEnabled,
                    onSavePersonalNote = onSavePersonalNote?.let { save -> { note -> save(card.id, note) } },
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
            CommuteAutoPlayControlBar(
                phase = autoPlayPhase,
                currentRepeat = autoPlayRepeat,
                config = commuteAutoPlayConfig,
                onTogglePendingOnly = {
                    onUpdateCommuteAutoPlayConfig(
                        !commuteAutoPlayConfig.pendingOnly,
                        commuteAutoPlayConfig.safeRepeatPerCard,
                        commuteAutoPlayConfig.loopDeck,
                    )
                },
                onToggleRepeatCount = {
                    val nextRepeat = if (commuteAutoPlayConfig.safeRepeatPerCard >= 2) 1 else 2
                    onUpdateCommuteAutoPlayConfig(
                        commuteAutoPlayConfig.pendingOnly,
                        nextRepeat,
                        commuteAutoPlayConfig.loopDeck,
                    )
                },
                onToggleLoopDeck = {
                    onUpdateCommuteAutoPlayConfig(
                        commuteAutoPlayConfig.pendingOnly,
                        commuteAutoPlayConfig.safeRepeatPerCard,
                        !commuteAutoPlayConfig.loopDeck,
                    )
                },
                onStop = {
                    ttsManager?.stop()
                    isAutoPlayActive = false
                },
            )
        }

        // ==================== 悬浮学习底坞（与今日卡片页 100% 同步单手体验） ====================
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
                .testTag("favorites_floating_dock"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // 左侧：翻页导航（< 1/N >）
                val prevInteraction = remember { MutableInteractionSource() }
                val nextInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            if (isAutoPlayActive) {
                                ttsManager?.stop()
                                isAutoPlayActive = false
                            }
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            scope.launch { pagerState.animateScrollToPage(prev) }
                        },
                        enabled = pagerState.currentPage > 0,
                        interactionSource = prevInteraction,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .heightIn(min = 48.dp)
                            .pressScale(prevInteraction, pressedScale = 0.90f, enabled = pagerState.currentPage > 0)
                            .testTag("prev_favorite_card_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_prev_card),
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag("favorites_pager_counter_text"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedContent(
                            targetState = pagerState.currentPage + 1,
                            transitionSpec = {
                                AppMotion.rollingNumberTransform(
                                    isIncrementing = targetState >= initialState,
                                    reducedMotion = reducedMotion,
                                )
                            },
                            label = "favorites_pager_number_roll",
                        ) { pageNumber ->
                            Text(
                                text = "$pageNumber",
                                style = MonoCounterStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "/${reviewCards.size}",
                            style = MonoCounterStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            if (isAutoPlayActive) {
                                ttsManager?.stop()
                                isAutoPlayActive = false
                            }
                            val next = (pagerState.currentPage + 1).coerceAtMost(reviewCards.lastIndex)
                            scope.launch { pagerState.animateScrollToPage(next) }
                        },
                        enabled = pagerState.currentPage < reviewCards.lastIndex,
                        interactionSource = nextInteraction,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .heightIn(min = 48.dp)
                            .pressScale(
                                nextInteraction,
                                pressedScale = 0.90f,
                                enabled = pagerState.currentPage < reviewCards.lastIndex,
                            )
                            .testTag("next_favorite_card_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_card),
                            modifier = Modifier.size(22.dp),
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
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    KanaTogglePill(
                        showKana = showKana,
                        onToggle = onToggleGlobalKana,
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
                        tag = "favorites_quick_swipe_toggle",
                    )
                }
            }
        }
    }
}

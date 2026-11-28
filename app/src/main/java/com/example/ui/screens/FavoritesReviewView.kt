package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.SwipeableMarkCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoCounterStyle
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
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { reviewCards.size },
    )
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.32f,
    )
    val masteredInDeck = reviewCards.count { it.isMastered }

    Column(modifier = Modifier.fillMaxSize()) {
        // Dark Editorial Review Top Banner (Back + Inline Kana Toggle + Swipe Mode Pill)
        Surface(
            onClick = onExitReview,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                .testTag("favorites_review_banner"),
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
                        contentDescription = stringResource(R.string.cd_exit_favorites_review),
                        tint = MaterialTheme.colorScheme.inversePrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "收藏复习 · 返回列表",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                KanaTogglePill(
                    showKana = showKana,
                    onToggle = onToggleGlobalKana,
                    onInverseSurface = true,
                )

                val swipeBg by animateColorAsState(
                    targetValue = if (isQuickSwipeMarkEnabled) {
                        MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.24f)
                    } else {
                        MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.12f)
                    },
                    animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                    label = "fav_swipe_pill_bg",
                )
                Surface(
                    onClick = onToggleQuickSwipeMark,
                    shape = RoundedCornerShape(10.dp),
                    color = swipeBg,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("favorites_quick_swipe_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = if (isQuickSwipeMarkEnabled) "切换为自由滑页" else "开启左右划卡标记",
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (isQuickSwipeMarkEnabled) "划卡" else "滑页",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            flingBehavior = flingBehavior,
            beyondViewportPageCount = 1,
            userScrollEnabled = !isQuickSwipeMarkEnabled,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
                    onSetCardMastered(card.id, true)
                    if (pageIndex < reviewCards.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                    }
                },
                onSwipePending = {
                    onSetCardMastered(card.id, false)
                    if (pageIndex < reviewCards.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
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
                )
            }
        }

        // Sleek Single-Row Bottom Dock matching TodayCardsScreen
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
                            .testTag("prev_favorite_card_button"),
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
                                .testTag("favorites_pager_counter_text"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedContent(
                                targetState = pagerState.currentPage + 1,
                                transitionSpec = {
                                    AppMotion.rollingNumberTransform(
                                        isIncrementing = targetState >= initialState,
                                    )
                                },
                                label = "favorites_pager_number_roll",
                            ) { pageNumber ->
                                Text(
                                    text = "$pageNumber",
                                    style = MonoCounterStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = " / ${reviewCards.size}",
                                style = MonoCounterStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = {
                            val next = (pagerState.currentPage + 1).coerceAtMost(reviewCards.lastIndex)
                            scope.launch { pagerState.animateScrollToPage(next) }
                        },
                        enabled = pagerState.currentPage < reviewCards.lastIndex,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("next_favorite_card_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "下一张",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "已掌握 $masteredInDeck/${reviewCards.size}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                        )
                    }
                }
            }
        }
    }
}

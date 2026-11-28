package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.scenarioColorTokensFor
import kotlinx.coroutines.launch

@Composable
fun FlashcardView(
    card: StudyCard,
    showKana: Boolean,
    speakingText: String?,
    fontScale: ReadingFontScale,
    selectedQuizOption: Int?,
    onSpeakJapanese: (String) -> Unit,
    onSelectQuizOption: (Int) -> Unit,
    onResetQuiz: () -> Unit,
    onToggleMastered: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    showSwipeHint: Boolean = false,
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val scenarioColors = scenarioColorTokensFor(card.category)
    val scaleFactor = fontScale.multiplier

    LaunchedEffect(card.id) {
        scrollState.scrollTo(0)
    }

    val showScrollCue by remember {
        derivedStateOf {
            scrollState.maxValue > 24 && scrollState.value < scrollState.maxValue - 16
        }
    }

    val isScrolledDown by remember {
        derivedStateOf {
            scrollState.value > 8
        }
    }

    val isTermSpeaking = speakingText != null && speakingText == card.targetTerm.trim()
    val isExampleSpeaking = speakingText != null && speakingText == card.exampleSentence.trim()

    val highlightedExample = remember(
        card.exampleSentence,
        card.targetTerm,
        scenarioColors.container,
        scenarioColors.content,
    ) {
        buildHighlightedExample(
            sentence = card.exampleSentence,
            targetTerm = card.targetTerm,
            highlightBg = scenarioColors.container.copy(alpha = 0.85f),
            highlightText = scenarioColors.content,
        )
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("flashcard_container"),
        shape = cardShape,
        color = surfaceColor,
        tonalElevation = 1.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.52f),
        ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactHeight = maxHeight < 420.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // ==================== 顶部词条区 (Editorial Frosted Atmosphere Header) ====================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val glowCenter = Offset(size.width * 0.90f, -size.height * 0.12f)
                            val glowRadius = (size.width * 0.72f).coerceAtLeast(180f)
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        scenarioColors.accent.copy(alpha = if (isDarkSurface) 0.16f else 0.085f),
                                        scenarioColors.container.copy(alpha = if (isDarkSurface) 0.08f else 0.22f),
                                        Color.Transparent,
                                    ),
                                    center = glowCenter,
                                    radius = glowRadius,
                                ),
                            )
                            val arcCenter = Offset(size.width * 0.96f, -size.height * 0.08f)
                            val strokeColor = scenarioColors.accent.copy(alpha = if (isDarkSurface) 0.14f else 0.09f)
                            drawCircle(
                                color = strokeColor,
                                radius = size.height * 0.85f,
                                center = arcCenter,
                                style = Stroke(width = 0.8.dp.toPx()),
                            )
                            drawCircle(
                                color = strokeColor.copy(alpha = strokeColor.alpha * 0.6f),
                                radius = size.height * 1.25f,
                                center = arcCenter,
                                style = Stroke(width = 0.7.dp.toPx()),
                            )
                        }
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = if (isCompactHeight) 11.dp else 14.dp,
                            bottom = if (isCompactHeight) 10.dp else 13.dp,
                        )
                        .testTag("flashcard_term_header"),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp),
                ) {
                    // 1. Minimalist Editorial Metadata Bar (Dot Indicator Capsule + Mastered / Mono Date)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = surfaceColor.copy(alpha = if (isDarkSurface) 0.65f else 0.84f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = scenarioColors.accent.copy(alpha = if (isDarkSurface) 0.30f else 0.20f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(scenarioColors.accent),
                                )
                                Text(
                                    text = card.category,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.2.sp,
                                    ),
                                    color = scenarioColors.content,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(contentAlignment = Alignment.CenterEnd) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = card.isMastered,
                                    enter = fadeIn() + scaleIn(
                                        initialScale = 0.72f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    ),
                                    exit = fadeOut() + scaleOut(targetScale = 0.85f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                        ),
                                        modifier = Modifier.testTag("card_mastered_badge"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "已掌握",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            )
                                        }
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !card.isMastered,
                                    enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)),
                                    exit = fadeOut(tween(120, easing = AppMotion.EmphasizedAccelerate)),
                                ) {
                                    Text(
                                        text = card.createdDate.replace("-", "·"),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 0.6.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    )
                                }
                            }

                            FavoriteStarButton(
                                isFavorite = card.isFavorite,
                                compact = isCompactHeight,
                                onClick = {
                                    haptic.performHapticFeedback(
                                        if (card.isFavorite) {
                                            HapticFeedbackType.TextHandleMove
                                        } else {
                                            HapticFeedbackType.LongPress
                                        },
                                    )
                                    onToggleFavorite()
                                },
                                modifier = Modifier.testTag("favorite_star_button"),
                            )
                        }
                    }

                    // 2. Core Term + Glass-Bordered Circular TTS Button + Hairline-Accented Kana + Meaning
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val termStyle = if (isCompactHeight) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineMedium
                        }
                        Text(
                            text = card.targetTerm,
                            style = termStyle.scaledBy(scaleFactor),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("card_target_term"),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        TtsSpeakerButton(
                            isSpeaking = isTermSpeaking,
                            contentDescription = stringResource(R.string.cd_speak_term),
                            containerColor = surfaceColor.copy(alpha = if (isDarkSurface) 0.72f else 0.90f),
                            contentColor = scenarioColors.accent,
                            borderColor = scenarioColors.accent.copy(alpha = 0.28f),
                            activeAccentColor = scenarioColors.accent,
                            compact = isCompactHeight,
                            onClick = { onSpeakJapanese(card.targetTerm) },
                            modifier = Modifier.testTag("speak_term_button"),
                        )
                    }

                    AnimatedVisibility(
                        visible = showKana && card.kanaReading.isNotBlank(),
                        enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                            expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                        exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                            shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(scenarioColors.accent.copy(alpha = 0.55f)),
                            )
                            Text(
                                text = card.kanaReading,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ).scaledBy(scaleFactor),
                                color = scenarioColors.accent,
                                modifier = Modifier.testTag("card_kana_reading"),
                            )
                        }
                    }

                    val meaningStyle = if (isCompactHeight) {
                        MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    } else {
                        MaterialTheme.typography.titleMedium
                    }
                    Text(
                        text = card.meaningCn,
                        style = meaningStyle.scaledBy(scaleFactor),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    )
                }

                // Feathered Editorial Divider (crispens gently when scrolled)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            if (isScrolledDown) {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        outlineVariant.copy(alpha = 0.45f),
                                        outlineVariant.copy(alpha = 0.85f),
                                        outlineVariant.copy(alpha = 0.45f),
                                    ),
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        outlineVariant.copy(alpha = 0.65f),
                                        Color.Transparent,
                                    ),
                                )
                            },
                        ),
                )

                // ==================== 底部滚动区 (Weighted Scrollable Study Body) ====================
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("flashcard_scrollable_body"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = if (isCompactHeight) 10.dp else 13.dp,
                                bottom = 22.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 12.dp),
                    ) {
                        if (card.exampleSentence.isNotBlank()) {
                            FlashcardExampleSection(
                                card = card,
                                highlightedExample = highlightedExample,
                                showKana = showKana,
                                isExampleSpeaking = isExampleSpeaking,
                                scaleFactor = scaleFactor,
                                scenarioColors = scenarioColors,
                                surfaceColor = surfaceColor,
                                outlineVariant = outlineVariant,
                                onSpeakExample = { onSpeakJapanese(card.exampleSentence) },
                            )
                        }

                        FlashcardLogicBreakdownSection(
                            logicBreakdown = card.logicBreakdown,
                            scaleFactor = scaleFactor,
                            isDarkSurface = isDarkSurface,
                        )

                        FlashcardQuizSection(
                            card = card,
                            selectedQuizOption = selectedQuizOption,
                            scaleFactor = scaleFactor,
                            onSelectQuizOption = onSelectQuizOption,
                            onResetQuiz = onResetQuiz,
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            outlineVariant.copy(alpha = 0.55f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )

                        FlashcardMasteredToggleButton(
                            isMastered = card.isMastered,
                            onToggleMastered = onToggleMastered,
                        )

                        if (showSwipeHint) {
                            Text(
                                text = "← 左滑标记待复习 · 右滑标记已掌握 →",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("swipe_gesture_hint_text"),
                            )
                        }
                    }

                    // Subtle top scroll shadow under pinned header once user scrolls down
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isScrolledDown,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.scrim.copy(alpha = 0.08f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                    }

                    // Soft bottom scroll fade + quick-jump pill when more content (quiz) lies below
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollCue,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            surfaceColor.copy(alpha = 0.94f),
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Surface(
                                onClick = {
                                    coroutineScope.launch {
                                        scrollState.animateScrollTo(scrollState.maxValue)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .testTag("scroll_to_quiz_hint"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "下滑查看自测",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "下滑查看例句与自测",
                                        modifier = Modifier.size(15.dp),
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

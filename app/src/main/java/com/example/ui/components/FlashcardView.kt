package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.favoriteColorTokens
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
                            // Soft top-right atmospheric radial wash (replaces harsh solid bar)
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
                            // Delicate architectural concentric hairline arcs in upper-right corner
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
                // 3. Workplace Example Sentence with Automatic Target Term Highlight + Reactive TTS
                if (card.exampleSentence.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 1.dp,
                            color = outlineVariant.copy(alpha = 0.42f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = scenarioColors.container.copy(alpha = 0.72f),
                                    ) {
                                        Text(
                                            text = "例文",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = scenarioColors.content,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(
                                        text = "现场例句",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TtsSpeakerButton(
                                    isSpeaking = isExampleSpeaking,
                                    contentDescription = stringResource(R.string.cd_speak_example),
                                    containerColor = surfaceColor,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                    borderColor = outlineVariant.copy(alpha = 0.6f),
                                    activeAccentColor = MaterialTheme.colorScheme.primary,
                                    compact = true,
                                    onClick = { onSpeakJapanese(card.exampleSentence) },
                                    modifier = Modifier.testTag("speak_example_button"),
                                )
                            }

                            Text(
                                text = highlightedExample,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ).scaledBy(scaleFactor),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("card_example_sentence"),
                            )

                            AnimatedVisibility(
                                visible = showKana && card.exampleKana.isNotBlank(),
                                enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                                exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                            ) {
                                Text(
                                    text = card.exampleKana,
                                    style = MaterialTheme.typography.bodySmall.scaledBy(scaleFactor),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                )
                            }

                            if (card.exampleTranslation.isNotBlank()) {
                                Text(
                                    text = card.exampleTranslation,
                                    style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 1.dp),
                                )
                            }
                        }
                    }
                }

                // 4. Refined Editorial Logic & Nuance Breakdown Note (No Cliché Left Stripe)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = if (isDarkSurface) 0.26f else 0.18f),
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Text(
                                text = "逻辑边界与易错剖析",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Text(
                            text = card.logicBreakdown,
                            style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // 5. Interactive In-Card Quiz with Haptic Feedback
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                imageVector = Icons.Rounded.Quiz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "随堂自测",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        if (selectedQuizOption != null) {
                            TextButton(
                                onClick = onResetQuiz,
                                modifier = Modifier.testTag("reset_quiz_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "重测",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    Text(
                        text = card.quiz.question,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ).scaledBy(scaleFactor),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    val optionPrefixes = listOf("A", "B", "C")
                    card.quiz.options.forEachIndexed { index, optionText ->
                        val isAnswered = selectedQuizOption != null
                        val isSelected = selectedQuizOption == index
                        val isCorrectOption = index == card.quiz.correctIndex

                        val colorSpec = tween<Color>(
                            durationMillis = AppMotion.DURATION_FAST,
                            easing = AppMotion.StandardEasing,
                        )
                        val containerColor by animateColorAsState(
                            targetValue = when {
                                !isAnswered -> MaterialTheme.colorScheme.surfaceContainerLowest
                                isCorrectOption -> MaterialTheme.colorScheme.secondaryContainer
                                isSelected && !isCorrectOption -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            animationSpec = colorSpec,
                            label = "quiz_option_container_$index",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = when {
                                !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                                isCorrectOption -> MaterialTheme.colorScheme.secondary
                                isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            },
                            animationSpec = colorSpec,
                            label = "quiz_option_border_$index",
                        )
                        val contentColor by animateColorAsState(
                            targetValue = when {
                                !isAnswered -> MaterialTheme.colorScheme.onSurface
                                isCorrectOption -> MaterialTheme.colorScheme.onSecondaryContainer
                                isSelected && !isCorrectOption -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = colorSpec,
                            label = "quiz_option_content_$index",
                        )
                        val badgeContainerColor by animateColorAsState(
                            targetValue = when {
                                isAnswered && isCorrectOption -> MaterialTheme.colorScheme.secondary
                                isAnswered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            animationSpec = colorSpec,
                            label = "quiz_badge_bg_$index",
                        )
                        val badgeContentColor by animateColorAsState(
                            targetValue = when {
                                isAnswered && isCorrectOption -> MaterialTheme.colorScheme.onSecondary
                                isAnswered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.onError
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = colorSpec,
                            label = "quiz_badge_text_$index",
                        )

                        Surface(
                            onClick = {
                                if (!isAnswered) {
                                    haptic.performHapticFeedback(
                                        if (index == card.quiz.correctIndex) {
                                            HapticFeedbackType.LongPress
                                        } else {
                                            HapticFeedbackType.TextHandleMove
                                        },
                                    )
                                    onSelectQuizOption(index)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = containerColor,
                            contentColor = contentColor,
                            border = BorderStroke(
                                width = if (isSelected || (isAnswered && isCorrectOption)) 1.5.dp else 1.dp,
                                color = borderColor,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("quiz_option_$index"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(badgeContainerColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = optionPrefixes.getOrElse(index) { "${index + 1}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeContentColor,
                                    )
                                }

                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                                    modifier = Modifier.weight(1f),
                                )

                                AnimatedVisibility(
                                    visible = isAnswered && (isCorrectOption || isSelected),
                                    enter = fadeIn(tween(150)) + scaleIn(
                                        initialScale = 0.65f,
                                        animationSpec = AppMotion.snappySpring(),
                                    ),
                                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.75f),
                                ) {
                                    if (isCorrectOption) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "正确选项",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = "错误选项",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedQuizOption != null,
                        enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                            expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                        exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                            shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
                    ) {
                        val isRight = selectedQuizOption == card.quiz.correctIndex
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isRight) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_explanation_box"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isRight) "回答正确 · 已自动标记掌握" else "回答有误 · 参考解析",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isRight) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                )
                                Text(
                                    text = card.quiz.explanation,
                                    style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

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

                // 6. Manual Master / Unmaster Morphing Toggle Button with Haptic Feedback
                val masterBtnContainer by animateColorAsState(
                    targetValue = if (card.isMastered) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
                    label = "master_btn_container",
                )
                val masterBtnContent by animateColorAsState(
                    targetValue = if (card.isMastered) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
                    label = "master_btn_content",
                )
                val masterBtnBorder by animateColorAsState(
                    targetValue = if (card.isMastered) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
                    label = "master_btn_border",
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(
                            if (card.isMastered) {
                                HapticFeedbackType.TextHandleMove
                            } else {
                                HapticFeedbackType.LongPress
                            },
                        )
                        onToggleMastered()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = masterBtnContainer,
                    contentColor = masterBtnContent,
                    border = BorderStroke(1.dp, masterBtnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_mastered_button"),
                ) {
                    AnimatedContent(
                        targetState = card.isMastered,
                        transitionSpec = {
                            (fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                                scaleIn(
                                    initialScale = 0.92f,
                                    animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate),
                                )) togetherWith
                                fadeOut(tween(120, easing = AppMotion.EmphasizedAccelerate))
                        },
                        contentAlignment = Alignment.Center,
                        label = "master_btn_content_morph",
                    ) { isMastered ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Icon(
                                imageVector = if (isMastered) {
                                    Icons.Outlined.CheckCircle
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isMastered) "取消掌握" else "标记已掌握",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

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

@Composable
private fun TtsSpeakerButton(
    isSpeaking: Boolean,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    activeAccentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val pulseScale = if (isSpeaking) {
        val transition = rememberInfiniteTransition(label = "tts_pulse")
        val value by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "tts_pulse_scale",
        )
        value
    } else {
        1f
    }

    val activeContainer = if (isSpeaking) activeAccentColor else containerColor
    val activeContent = if (isSpeaking) MaterialTheme.colorScheme.onPrimary else contentColor
    val ringColor = if (isSpeaking) activeAccentColor else borderColor
    val visualSize = if (compact) 36.dp else 42.dp

    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = activeContainer,
            contentColor = activeContent,
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(visualSize)
            .scale(pulseScale)
            .border(width = 1.dp, color = ringColor, shape = CircleShape),
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (isSpeaking) "停止朗读" else contentDescription,
            modifier = Modifier.size(if (compact) 18.dp else 20.dp),
        )
    }
}

@Composable
private fun FavoriteStarButton(
    isFavorite: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favoriteColors = favoriteColorTokens()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val colorSpec = tween<Color>(
        durationMillis = AppMotion.DURATION_FAST,
        easing = AppMotion.StandardEasing,
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFavorite) {
            favoriteColors.container.copy(alpha = if (isDarkSurface) 0.85f else 0.92f)
        } else {
            surfaceColor.copy(alpha = if (isDarkSurface) 0.62f else 0.84f)
        },
        animationSpec = colorSpec,
        label = "favorite_star_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFavorite) {
            favoriteColors.accent
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        },
        animationSpec = colorSpec,
        label = "favorite_star_tint",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFavorite) {
            favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.38f else 0.32f)
        } else {
            outlineVariant.copy(alpha = if (isDarkSurface) 0.45f else 0.60f)
        },
        animationSpec = colorSpec,
        label = "favorite_star_border",
    )

    val visualSize = if (compact) 32.dp else 36.dp

    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(visualSize)
            .border(width = 1.dp, color = borderColor, shape = CircleShape),
    ) {
        AnimatedContent(
            targetState = isFavorite,
            transitionSpec = {
                (fadeIn(tween(140)) + scaleIn(
                    initialScale = 0.62f,
                    animationSpec = AppMotion.snappySpring(),
                )) togetherWith (fadeOut(tween(110)) + scaleOut(targetScale = 0.78f))
            },
            label = "favorite_star_icon_morph",
        ) { starred ->
            Icon(
                imageVector = if (starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = stringResource(
                    if (starred) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                ),
                modifier = Modifier.size(if (compact) 17.dp else 19.dp),
            )
        }
    }
}

private fun TextStyle.scaledBy(multiplier: Float): TextStyle {
    if (multiplier == 1.0f) return this
    return copy(
        fontSize = if (fontSize.isSpecified) fontSize * multiplier else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * multiplier else lineHeight,
    )
}

/**
 * Highlights occurrences of [targetTerm] inside [sentence], gracefully stripping grammar markers
 * like leading `〜` / `～` or parenthetical notes so workplace expressions match accurately.
 */
internal fun buildHighlightedExample(
    sentence: String,
    targetTerm: String,
    highlightBg: Color,
    highlightText: Color,
): AnnotatedString {
    if (sentence.isBlank() || targetTerm.isBlank()) return AnnotatedString(sentence)

    val cleanedCandidates = buildList {
        val raw = targetTerm.trim()
        add(raw)
        val withoutParens = raw.replace(Regex("[（(][^）)]*[）)]"), "").trim()
        if (withoutParens.isNotEmpty() && withoutParens != raw) add(withoutParens)
        val strippedWaves = withoutParens
            .trimStart('〜', '～', '~', '・', ' ')
            .trimEnd('〜', '～', '~', '・', ' ')
        if (strippedWaves.length >= 2 && strippedWaves !in this) add(strippedWaves)
        // Also split multi-variant terms like "A / B" or "A・B"
        strippedWaves.split("/", "／", "・", "、")
            .map { it.trim().trimStart('〜', '～', '~') }
            .filter { it.length >= 2 }
            .forEach { if (it !in this) add(it) }
    }

    val matchedRanges = mutableListOf<IntRange>()
    for (candidate in cleanedCandidates) {
        var searchFrom = 0
        while (searchFrom < sentence.length) {
            val found = sentence.indexOf(candidate, startIndex = searchFrom, ignoreCase = true)
            if (found < 0) break
            val range = found until (found + candidate.length)
            if (matchedRanges.none { existing -> existing.first <= range.last && range.first <= existing.last }) {
                matchedRanges.add(range)
            }
            searchFrom = found + candidate.length
        }
        if (matchedRanges.isNotEmpty()) break
    }

    if (matchedRanges.isEmpty()) return AnnotatedString(sentence)

    return buildAnnotatedString {
        append(sentence)
        for (range in matchedRanges) {
            addStyle(
                style = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = highlightText,
                    background = highlightBg,
                ),
                start = range.first,
                end = range.last + 1,
            )
        }
    }
}

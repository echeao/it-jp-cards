package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.example.R
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.ScenarioColorTokens
import com.example.ui.theme.favoriteColorTokens

@Composable
internal fun FlashcardExampleSection(
    card: StudyCard,
    highlightedExample: AnnotatedString,
    showKana: Boolean,
    isExampleSpeaking: Boolean,
    scaleFactor: Float,
    scenarioColors: ScenarioColorTokens,
    surfaceColor: Color,
    outlineVariant: Color,
    onSpeakExample: () -> Unit,
) {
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
                    onClick = onSpeakExample,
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

@Composable
internal fun FlashcardLogicBreakdownSection(
    logicBreakdown: String,
    scaleFactor: Float,
    isDarkSurface: Boolean,
) {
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
                text = logicBreakdown,
                style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun FlashcardQuizSection(
    card: StudyCard,
    selectedQuizOption: Int?,
    scaleFactor: Float,
    onSelectQuizOption: (Int) -> Unit,
    onResetQuiz: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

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
}

@Composable
internal fun FlashcardMasteredToggleButton(
    isMastered: Boolean,
    onToggleMastered: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val masterBtnContainer by animateColorAsState(
        targetValue = if (isMastered) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
        label = "master_btn_container",
    )
    val masterBtnContent by animateColorAsState(
        targetValue = if (isMastered) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
        label = "master_btn_content",
    )
    val masterBtnBorder by animateColorAsState(
        targetValue = if (isMastered) {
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
                if (isMastered) {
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
            targetState = isMastered,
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
        ) { mastered ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    imageVector = if (mastered) {
                        Icons.Outlined.CheckCircle
                    } else {
                        Icons.Rounded.CheckCircle
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (mastered) "取消掌握" else "标记已掌握",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun TtsSpeakerButton(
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
internal fun FavoriteStarButton(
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

internal fun TextStyle.scaledBy(multiplier: Float): TextStyle {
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

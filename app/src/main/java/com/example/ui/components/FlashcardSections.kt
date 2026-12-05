package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.StudyCard
import com.example.tts.AudioSourceKind
import com.example.tts.LocalAudioFeedback
import kotlinx.coroutines.delay
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ScenarioColorTokens
import com.example.ui.theme.favoriteColorTokens

@Composable
internal fun FlashcardExampleSection(
    card: StudyCard,
    highlightRanges: List<IntRange>,
    showKana: Boolean,
    isExampleSpeaking: Boolean,
    scaleFactor: Float,
    scenarioColors: ScenarioColorTokens,
    surfaceColor: Color,
    outlineVariant: Color,
    onSpeakExample: () -> Unit,
    isContentMasked: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // 与「逻辑剖析」「随堂自测」统一标题语言：语义色圆点 + 轻文字，去除突兀独立色块框
                Row(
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
                        text = stringResource(R.string.flashcard_example_badge),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scenarioColors.accent,
                    )
                }
                val audioFeedback = LocalAudioFeedback.current
                val exampleOfflineReady = remember(card.exampleSentence, audioFeedback) {
                    audioFeedback.isOfflineReady(card.exampleSentence)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AudioSourceMicroPill(
                        targetText = card.exampleSentence,
                        isSpeaking = isExampleSpeaking,
                        modifier = Modifier.testTag("example_audio_source_badge"),
                    )
                    TtsSpeakerButton(
                        isSpeaking = isExampleSpeaking,
                        contentDescription = stringResource(R.string.cd_speak_example),
                        containerColor = surfaceColor,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = outlineVariant.copy(alpha = 0.6f),
                        activeAccentColor = MaterialTheme.colorScheme.primary,
                        compact = true,
                        needsOnlineSynthesis = !exampleOfflineReady,
                        onClick = onSpeakExample,
                        modifier = Modifier.testTag("speak_example_button"),
                    )
                }
            }

            FuriganaText(
                text = card.exampleSentence,
                kanaReading = card.exampleKana,
                showKana = showKana,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                ).scaledBy(scaleFactor),
                color = MaterialTheme.colorScheme.onSurface,
                rubyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.84f),
                highlightRanges = highlightRanges,
                highlightBackgroundColor = scenarioColors.container.copy(alpha = 0.85f),
                highlightTextColor = scenarioColors.content,
                highlightRubyColor = scenarioColors.accent,
                rubyGap = 1.dp,
                lineGap = 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_example_sentence"),
            )

            AnimatedVisibility(
                visible = !isContentMasked && card.exampleTranslation.isNotBlank(),
                enter = fadeIn(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
            ) {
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
    isContentMasked: Boolean = false,
    onReveal: () -> Unit = {},
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(
            alpha = if (isDarkSurface) 0.22f else 0.34f,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.gentleSpring(),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(R.string.flashcard_logic_title),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            AnimatedContent(
                targetState = isContentMasked,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(110)) togetherWith fadeOut(tween(80))
                    } else if (!targetState) {
                        (fadeIn(tween(200, easing = AppMotion.EmphasizedDecelerate)) +
                            slideInVertically(
                                animationSpec = tween(210, easing = AppMotion.EmphasizedDecelerate),
                                initialOffsetY = { it / 5 },
                            )) togetherWith fadeOut(tween(110, easing = AppMotion.EmphasizedAccelerate))
                    } else {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                    }
                },
                label = "logic_mask_transition",
            ) { masked ->
                if (masked) {
                    val revealInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onReveal()
                        },
                        interactionSource = revealInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkSurface) 0.45f else 0.78f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .pressScale(revealInteraction, pressedScale = 0.975f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(R.string.flashcard_reveal_logic),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                } else {
                    Text(
                        text = logicBreakdown,
                        style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FlashcardPersonalNoteSection(
    cardId: String,
    personalNote: String,
    scaleFactor: Float,
    onSaveNote: (String) -> Unit,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var isEditing by remember(cardId) { mutableStateOf(false) }
    var draft by remember(cardId, personalNote) { mutableStateOf(personalNote) }

    val modeKey = when {
        isEditing -> 0
        personalNote.isNotBlank() -> 1
        else -> 2
    }

    AnimatedContent(
        targetState = modeKey,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(110)) togetherWith fadeOut(tween(80))
            } else {
                (fadeIn(tween(190, easing = AppMotion.EmphasizedDecelerate)) +
                    scaleIn(
                        initialScale = 0.98f,
                        animationSpec = tween(200, easing = AppMotion.EmphasizedDecelerate),
                    )) togetherWith fadeOut(tween(100, easing = AppMotion.EmphasizedAccelerate))
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.gentleSpring(),
            ),
        label = "personal_note_mode_transition",
    ) { mode ->
        when (mode) {
            0 -> {
                val saveInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.flashcard_personal_note_title),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.flashcard_personal_note_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                            shape = RoundedCornerShape(12.dp),
                            colors = stationeryOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("personal_note_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    draft = personalNote
                                    isEditing = false
                                },
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            FilledTonalButton(
                                onClick = {
                                    StationeryHaptics.confirm(view)
                                    onSaveNote(draft)
                                    isEditing = false
                                },
                                interactionSource = saveInteraction,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .pressScale(saveInteraction, pressedScale = 0.96f)
                                    .testTag("save_personal_note_button"),
                            ) {
                                Text(stringResource(R.string.flashcard_save_note))
                            }
                        }
                    }
                }
            }

            1 -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_note_display"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                                Icon(
                                    imageVector = Icons.Rounded.EditNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.flashcard_personal_note_short),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            TextButton(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    draft = personalNote
                                    isEditing = true
                                },
                                modifier = Modifier.testTag("edit_personal_note_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_edit),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        Text(
                            text = personalNote,
                            style = MaterialTheme.typography.bodyMedium.scaledBy(scaleFactor),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            else -> {
                val addInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        draft = ""
                        isEditing = true
                    },
                    interactionSource = addInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .pressScale(addInteraction, pressedScale = 0.975f)
                        .testTag("add_personal_note_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.cd_edit_personal_note),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.80f),
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = stringResource(R.string.flashcard_add_note),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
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
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current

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
                    text = stringResource(R.string.flashcard_quiz_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            AnimatedVisibility(
                visible = selectedQuizOption != null,
                enter = fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) +
                    scaleIn(initialScale = 0.88f, animationSpec = tween(160)),
                exit = fadeOut(tween(100)),
            ) {
                TextButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onResetQuiz()
                    },
                    modifier = Modifier.testTag("reset_quiz_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.flashcard_quiz_reset),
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
            val optionInteraction = remember(card.id, index) { MutableInteractionSource() }

            // Restrained horizontal micro-shake on wrong selection, subtle pop on correct selection
            val shakeOffsetDp = remember(card.id, index) { Animatable(0f) }
            val resultPopScale = remember(card.id, index) { Animatable(1f) }
            var previousSelected by remember(card.id, index) { mutableStateOf(isSelected) }
            LaunchedEffect(card.id, index, isSelected, reducedMotion) {
                if (isSelected && !previousSelected && !reducedMotion) {
                    if (isCorrectOption) {
                        resultPopScale.snapTo(0.985f)
                        resultPopScale.animateTo(1.015f, tween(110, easing = AppMotion.EmphasizedDecelerate))
                        resultPopScale.animateTo(1f, AppMotion.gentleSpring())
                    } else {
                        val targets = listOf(4.5f, -4.5f, 3.0f, -2.0f, 0f)
                        for (t in targets) {
                            shakeOffsetDp.animateTo(t, tween(durationMillis = 48, easing = AppMotion.StandardEasing))
                        }
                    }
                }
                previousSelected = isSelected
            }

            val colorSpec = tween<Color>(
                durationMillis = AppMotion.DURATION_FAST,
                easing = AppMotion.StandardEasing,
            )
            val containerColor by animateColorAsState(
                targetValue = when {
                    !isAnswered -> MaterialTheme.colorScheme.surfaceContainerLow
                    isCorrectOption -> MaterialTheme.colorScheme.secondaryContainer
                    isSelected && !isCorrectOption -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                },
                animationSpec = colorSpec,
                label = "quiz_option_container_$index",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    !isAnswered -> Color.Transparent
                    isCorrectOption -> MaterialTheme.colorScheme.secondary
                    isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
                    else -> Color.Transparent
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
                        if (index == card.quiz.correctIndex) {
                            StationeryHaptics.confirm(view)
                        } else {
                            StationeryHaptics.reject(view)
                        }
                        onSelectQuizOption(index)
                    }
                },
                interactionSource = optionInteraction,
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                contentColor = contentColor,
                border = if (borderColor == Color.Transparent) {
                    null
                } else {
                    BorderStroke(width = 1.25.dp, color = borderColor)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .pressScale(optionInteraction, pressedScale = 0.98f, enabled = !isAnswered)
                    .graphicsLayer {
                        translationX = shakeOffsetDp.value.dp.toPx()
                        scaleX = resultPopScale.value
                        scaleY = resultPopScale.value
                    }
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
                            animationSpec = if (reducedMotion) tween(100) else AppMotion.snappySpring(),
                        ),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.75f),
                    ) {
                        if (isCorrectOption) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.cd_correct_option),
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = stringResource(R.string.cd_wrong_option),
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
                        text = stringResource(
                            if (isRight) R.string.flashcard_quiz_correct_banner else R.string.flashcard_quiz_wrong_banner,
                        ),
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
    compactForSwipeMode: Boolean = false,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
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
            MaterialTheme.colorScheme.outlineVariant
        } else {
            Color.Transparent
        },
        animationSpec = tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.StandardEasing),
        label = "master_btn_border",
    )

    if (compactForSwipeMode) {
        Surface(
            onClick = {
                if (isMastered) {
                    StationeryHaptics.lightTap(view)
                } else {
                    StationeryHaptics.confirm(view)
                }
                onToggleMastered()
            },
            interactionSource = interactionSource,
            shape = RoundedCornerShape(12.dp),
            color = masterBtnContainer,
            contentColor = masterBtnContent,
            border = if (masterBtnBorder == Color.Transparent) null else BorderStroke(0.85.dp, masterBtnBorder),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .pressScale(interactionSource, pressedScale = 0.96f)
                .testTag("toggle_mastered_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = if (isMastered) Icons.Outlined.CheckCircle else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(
                        if (isMastered) R.string.flashcard_unmark_mastered else R.string.flashcard_mark_mastered,
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        return
    }

    Surface(
        onClick = {
            if (isMastered) {
                StationeryHaptics.lightTap(view)
            } else {
                StationeryHaptics.confirm(view)
            }
            onToggleMastered()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = masterBtnContainer,
        contentColor = masterBtnContent,
        border = if (masterBtnBorder == Color.Transparent) null else BorderStroke(1.dp, masterBtnBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.975f)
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
                    text = stringResource(
                        if (mastered) R.string.flashcard_unmark_mastered else R.string.flashcard_mark_mastered,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun AudioSourceMicroPill(
    targetText: String,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier,
) {
    val audioFeedback = LocalAudioFeedback.current
    val trimmed = targetText.trim()
    val matchesLastPlayed = trimmed.isNotEmpty() && audioFeedback.lastPlayedText == trimmed
    var visible by remember(trimmed) { mutableStateOf(false) }

    LaunchedEffect(isSpeaking, matchesLastPlayed, audioFeedback.lastPlayedSourceKind) {
        if (isSpeaking && audioFeedback.lastPlayedSourceKind != null) {
            visible = true
        } else if (!isSpeaking && matchesLastPlayed && audioFeedback.lastPlayedSourceKind != null) {
            visible = true
            delay(2_200L)
            visible = false
        } else {
            visible = false
        }
    }

    val badgeLabel = when (audioFeedback.lastPlayedSourceKind) {
        AudioSourceKind.IMPORTED_PACK -> stringResource(R.string.tts_badge_short_imported)
        AudioSourceKind.BUNDLED_PACK -> stringResource(R.string.tts_badge_short_bundled)
        AudioSourceKind.GEMINI_CACHE -> stringResource(R.string.tts_badge_short_gemini_cache)
        AudioSourceKind.GEMINI_LIVE -> stringResource(R.string.tts_badge_short_gemini_live)
        AudioSourceKind.GOOGLE_FREE -> stringResource(R.string.tts_badge_short_google_free)
        AudioSourceKind.SYSTEM_TTS -> stringResource(R.string.tts_badge_short_system)
        null -> null
    }

    val isOfflineKind = audioFeedback.lastPlayedSourceKind == AudioSourceKind.IMPORTED_PACK ||
        audioFeedback.lastPlayedSourceKind == AudioSourceKind.BUNDLED_PACK ||
        audioFeedback.lastPlayedSourceKind == AudioSourceKind.GEMINI_CACHE ||
        audioFeedback.lastPlayedSourceKind == AudioSourceKind.SYSTEM_TTS

    AnimatedVisibility(
        visible = visible && badgeLabel != null,
        enter = fadeIn(tween(AppMotion.DURATION_FAST)),
        exit = fadeOut(tween(180)),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isOfflineKind) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            },
            border = BorderStroke(
                width = 0.6.dp,
                color = if (isOfflineKind) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                },
            ),
            modifier = modifier,
        ) {
            Text(
                text = badgeLabel.orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (isOfflineKind) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            )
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
    needsOnlineSynthesis: Boolean = false,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val stopSpeakingCd = stringResource(R.string.cd_stop_speaking)

    val rippleProgress = if (isSpeaking && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "tts_ripple_ring")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "tts_ripple_progress",
        )
        value
    } else {
        0f
    }

    val colorSpec = tween<Color>(durationMillis = AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing)
    val activeContainer by animateColorAsState(
        targetValue = if (isSpeaking) activeAccentColor else containerColor,
        animationSpec = colorSpec,
        label = "tts_btn_container",
    )
    val activeContent by animateColorAsState(
        targetValue = if (isSpeaking) MaterialTheme.colorScheme.onPrimary else contentColor,
        animationSpec = colorSpec,
        label = "tts_btn_content",
    )
    val ringColor by animateColorAsState(
        targetValue = if (isSpeaking) activeAccentColor else borderColor,
        animationSpec = colorSpec,
        label = "tts_btn_ring",
    )
    val visualSize = if (compact) 36.dp else 40.dp
    val iconSize = if (compact) 18.dp else 19.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.91f)
            .drawBehind {
                if (isSpeaking && !reducedMotion && rippleProgress > 0.01f) {
                    val baseR = visualSize.toPx() * 0.5f
                    val radius = baseR + 6.dp.toPx() * rippleProgress
                    val alpha = (1f - rippleProgress) * 0.34f
                    drawCircle(
                        color = activeAccentColor.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
            },
    ) {
        Surface(
            onClick = {
                StationeryHaptics.lightTap(view)
                onClick()
            },
            interactionSource = interactionSource,
            shape = CircleShape,
            color = activeContainer,
            contentColor = activeContent,
            border = BorderStroke(width = 0.75.dp, color = ringColor),
            modifier = Modifier.size(visualSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = isSpeaking,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(90)) togetherWith fadeOut(tween(70))
                        } else {
                            (fadeIn(tween(140)) + scaleIn(initialScale = 0.75f, animationSpec = AppMotion.snappySpring())) togetherWith
                                (fadeOut(tween(90)) + scaleOut(targetScale = 0.8f))
                        }
                    },
                    label = "tts_speaker_icon_morph",
                ) { speaking ->
                    if (speaking) {
                        StationeryAudioWave(
                            isPlaying = true,
                            color = activeContent,
                            size = iconSize,
                            modifier = Modifier.semantics { this.contentDescription = stopSpeakingCd },
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = contentDescription,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }
        if (needsOnlineSynthesis && !isSpeaking) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

@Composable
internal fun FavoriteStarButton(
    isFavorite: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    itemKey: Any = Unit,
) {
    val favoriteColors = favoriteColorTokens()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val interactionSource = remember { MutableInteractionSource() }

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
    val borderColor by animateColorAsState(
        targetValue = if (isFavorite) {
            favoriteColors.accent.copy(alpha = if (isDarkSurface) 0.38f else 0.32f)
        } else {
            outlineVariant.copy(alpha = if (isDarkSurface) 0.45f else 0.60f)
        },
        animationSpec = colorSpec,
        label = "favorite_star_border",
    )

    val visualSize = if (compact) 30.dp else 32.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.90f),
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = containerColor,
            contentColor = favoriteColors.accent,
            border = BorderStroke(width = 0.75.dp, color = borderColor),
            modifier = Modifier.size(visualSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedFavoriteStarIcon(
                    itemKey = itemKey,
                    isFavorite = isFavorite,
                    activeTint = favoriteColors.accent,
                    inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    contentDescription = stringResource(
                        if (isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                    ),
                    iconSize = if (compact) 16.dp else 17.dp,
                )
            }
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
 * Finds character index ranges where [targetTerm] appears inside [sentence],
 * gracefully stripping grammar markers like leading `〜` / `～`, parenthetical notes,
 * and slash-separated variants.
 */
internal fun findExampleHighlightRanges(
    sentence: String,
    targetTerm: String,
): List<IntRange> {
    if (sentence.isBlank() || targetTerm.isBlank()) return emptyList()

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
    return matchedRanges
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
    val matchedRanges = findExampleHighlightRanges(sentence, targetTerm)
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

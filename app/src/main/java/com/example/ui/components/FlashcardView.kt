package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ReadingFontScale
import com.example.model.StudyCard
import com.example.tts.LocalAudioFeedback
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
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
    isRecallMaskEnabled: Boolean = false,
    onSavePersonalNote: ((String) -> Unit)? = null,
    onEditCard: (() -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val scenarioColors = scenarioColorTokensFor(card.category)
    val scaleFactor = fontScale.multiplier

    var isRevealed by remember(card.id, isRecallMaskEnabled) {
        mutableStateOf(!isRecallMaskEnabled)
    }
    LaunchedEffect(selectedQuizOption) {
        if (selectedQuizOption != null) {
            isRevealed = true
        }
    }
    val isContentMasked = isRecallMaskEnabled && !isRevealed

    // Restrained mint sheen sweep across header when transitioning !mastered -> mastered on the same card
    var previousMastered by remember(card.id) { mutableStateOf(card.isMastered) }
    val masteredSheen = remember(card.id) { Animatable(-0.35f) }
    LaunchedEffect(card.id, card.isMastered, reducedMotion) {
        if (card.isMastered && !previousMastered && !reducedMotion) {
            masteredSheen.snapTo(-0.35f)
            masteredSheen.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 620, easing = AppMotion.EmphasizedDecelerate),
            )
            masteredSheen.snapTo(-0.35f)
        }
        previousMastered = card.isMastered
    }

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
    val dividerScrollFactor by animateFloatAsState(
        targetValue = if (isScrolledDown) 1f else 0f,
        animationSpec = tween(durationMillis = AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "flashcard_divider_blend",
    )

    val isTermSpeaking = speakingText != null && speakingText == card.targetTerm.trim()
    val isExampleSpeaking = speakingText != null && speakingText == card.exampleSentence.trim()

    val exampleHighlightRanges = remember(card.exampleSentence, card.targetTerm) {
        findExampleHighlightRanges(
            sentence = card.exampleSentence,
            targetTerm = card.targetTerm,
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

            val secondaryColor = MaterialTheme.colorScheme.secondary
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
                            val sheen = masteredSheen.value
                            if (sheen > -0.3f && sheen < 1.3f) {
                                val cx = size.width * sheen
                                val band = size.width * 0.42f
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            secondaryColor.copy(alpha = if (isDarkSurface) 0.22f else 0.16f),
                                            Color.Transparent,
                                        ),
                                        start = Offset(cx - band / 2f, 0f),
                                        end = Offset(cx + band / 2f, size.height),
                                    ),
                                )
                            }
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
                            modifier = Modifier.weight(1f, fill = false),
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
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (card.wrongCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.badge_wrong_spaced, card.wrongCount),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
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
                                                text = stringResource(R.string.badge_mastered),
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

                            if (onEditCard != null) {
                                val editInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    shape = CircleShape,
                                    color = surfaceColor.copy(alpha = if (isDarkSurface) 0.52f else 0.72f),
                                    border = BorderStroke(
                                        width = 0.75.dp,
                                        color = outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.55f),
                                    ),
                                    modifier = Modifier
                                        .size(if (isCompactHeight) 30.dp else 32.dp)
                                        .pressScale(editInteraction, pressedScale = 0.90f),
                                ) {
                                    IconButton(
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            onEditCard()
                                        },
                                        interactionSource = editInteraction,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("edit_card_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.cd_edit_card),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            FavoriteStarButton(
                                itemKey = card.id,
                                isFavorite = card.isFavorite,
                                compact = isCompactHeight,
                                onClick = {
                                    if (card.isFavorite) {
                                        StationeryHaptics.lightTap(view)
                                    } else {
                                        StationeryHaptics.confirm(view)
                                    }
                                    onToggleFavorite()
                                },
                                modifier = Modifier.testTag("favorite_star_button"),
                            )
                        }
                    }

                    // 2. Core Term with Above-Kanji Ruby Furigana + Glass-Bordered Circular TTS Button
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
                        val hasKanjiInTerm = remember(card.targetTerm) {
                            JapaneseFuriganaAligner.containsKanji(card.targetTerm)
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            FuriganaText(
                                text = card.targetTerm,
                                kanaReading = card.kanaReading,
                                showKana = showKana,
                                style = termStyle.scaledBy(scaleFactor),
                                color = MaterialTheme.colorScheme.onSurface,
                                rubyColor = scenarioColors.accent.copy(alpha = 0.90f),
                                rubyGap = 1.5.dp,
                                lineGap = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_target_term"),
                            )
                            if (showKana && hasKanjiInTerm && card.kanaReading.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .testTag("card_kana_reading"),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val audioFeedback = LocalAudioFeedback.current
                        val termOfflineReady = remember(card.targetTerm, audioFeedback) {
                            audioFeedback.isOfflineReady(card.targetTerm)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AudioSourceMicroPill(
                                targetText = card.targetTerm,
                                isSpeaking = isTermSpeaking,
                                modifier = Modifier.testTag("term_audio_source_badge"),
                            )
                            TtsSpeakerButton(
                                isSpeaking = isTermSpeaking,
                                contentDescription = stringResource(R.string.cd_speak_term),
                                containerColor = surfaceColor.copy(alpha = if (isDarkSurface) 0.72f else 0.90f),
                                contentColor = scenarioColors.accent,
                                borderColor = scenarioColors.accent.copy(alpha = 0.28f),
                                activeAccentColor = scenarioColors.accent,
                                compact = isCompactHeight,
                                needsOnlineSynthesis = !termOfflineReady,
                                onClick = { onSpeakJapanese(card.targetTerm) },
                                modifier = Modifier.testTag("speak_term_button"),
                            )
                        }
                    }

                    val meaningStyle = if (isCompactHeight) {
                        MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    } else {
                        MaterialTheme.typography.titleMedium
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
                                        initialOffsetY = { it / 4 },
                                    ) +
                                    scaleIn(
                                        initialScale = 0.97f,
                                        animationSpec = tween(200, easing = AppMotion.EmphasizedDecelerate),
                                    )) togetherWith fadeOut(tween(110, easing = AppMotion.EmphasizedAccelerate))
                            } else {
                                fadeIn(tween(160, easing = AppMotion.StandardEasing)) togetherWith
                                    fadeOut(tween(110, easing = AppMotion.EmphasizedAccelerate))
                            }
                        },
                        modifier = Modifier.animateContentSize(
                            animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.gentleSpring(),
                        ),
                        label = "meaning_mask_transition",
                    ) { masked ->
                        if (masked) {
                            val revealInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    isRevealed = true
                                },
                                interactionSource = revealInteraction,
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDarkSurface) 0.55f else 0.72f),
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .pressScale(revealInteraction, pressedScale = 0.975f)
                                    .testTag("recall_reveal_button"),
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
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.flashcard_reveal_meaning),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = card.meaningCn,
                                style = meaningStyle.scaledBy(scaleFactor),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                modifier = Modifier.testTag("card_meaning_cn"),
                            )
                        }
                    }
                }

                // Feathered Editorial Divider (smoothly blends edge alpha as body scrolls)
                val edgeAlpha = 0.45f * dividerScrollFactor
                val centerAlpha = 0.65f + 0.20f * dividerScrollFactor
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    outlineVariant.copy(alpha = edgeAlpha),
                                    outlineVariant.copy(alpha = centerAlpha),
                                    outlineVariant.copy(alpha = edgeAlpha),
                                ),
                            ),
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
                                highlightRanges = exampleHighlightRanges,
                                showKana = showKana,
                                isExampleSpeaking = isExampleSpeaking,
                                scaleFactor = scaleFactor,
                                scenarioColors = scenarioColors,
                                surfaceColor = surfaceColor,
                                outlineVariant = outlineVariant,
                                onSpeakExample = { onSpeakJapanese(card.exampleSentence) },
                                isContentMasked = isContentMasked,
                            )
                        }

                        FlashcardLogicBreakdownSection(
                            logicBreakdown = card.logicBreakdown,
                            scaleFactor = scaleFactor,
                            isDarkSurface = isDarkSurface,
                            isContentMasked = isContentMasked,
                            onReveal = { isRevealed = true },
                        )

                        FlashcardQuizSection(
                            card = card,
                            selectedQuizOption = selectedQuizOption,
                            scaleFactor = scaleFactor,
                            onSelectQuizOption = onSelectQuizOption,
                            onResetQuiz = onResetQuiz,
                        )

                        if (onSavePersonalNote != null) {
                            FlashcardPersonalNoteSection(
                                cardId = card.id,
                                personalNote = card.personalNote,
                                scaleFactor = scaleFactor,
                                onSaveNote = onSavePersonalNote,
                            )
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

                        if (showSwipeHint) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.flashcard_swipe_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    modifier = Modifier.testTag("swipe_gesture_hint_text"),
                                )
                                FlashcardMasteredToggleButton(
                                    isMastered = card.isMastered,
                                    onToggleMastered = onToggleMastered,
                                    compactForSwipeMode = true,
                                )
                            }
                        } else {
                            FlashcardMasteredToggleButton(
                                isMastered = card.isMastered,
                                onToggleMastered = onToggleMastered,
                                compactForSwipeMode = false,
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
                        enter = if (reducedMotion) {
                            fadeIn(tween(120))
                        } else {
                            fadeIn(tween(190, easing = AppMotion.EmphasizedDecelerate)) +
                                slideInVertically(
                                    animationSpec = tween(210, easing = AppMotion.EmphasizedDecelerate),
                                    initialOffsetY = { it / 2 },
                                )
                        },
                        exit = if (reducedMotion) {
                            fadeOut(tween(100))
                        } else {
                            fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                                slideOutVertically(
                                    animationSpec = tween(160, easing = AppMotion.EmphasizedAccelerate),
                                    targetOffsetY = { it / 2 },
                                )
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        val cueInteraction = remember { MutableInteractionSource() }
                        val chevronBob = if (!reducedMotion) {
                            val infinite = rememberInfiniteTransition(label = "scroll_cue_bob")
                            val bob by infinite.animateFloat(
                                initialValue = -1f,
                                targetValue = 2f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 980, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "scroll_cue_chevron_y",
                            )
                            bob
                        } else {
                            0f
                        }

                        // 顶部平滑透明羽化 + 底部纯白实底，确保引导文案绝不与底层正文重叠
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.42f to surfaceColor.copy(alpha = 0.94f),
                                            0.56f to surfaceColor,
                                            1.0f to surfaceColor,
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Surface(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    coroutineScope.launch {
                                        scrollState.animateScrollTo(scrollState.maxValue)
                                    }
                                },
                                interactionSource = cueInteraction,
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                                modifier = Modifier
                                    .padding(bottom = 3.dp)
                                    .pressScale(cueInteraction, pressedScale = 0.95f)
                                    .testTag("scroll_to_quiz_hint"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.flashcard_scroll_to_quiz),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.cd_scroll_to_quiz),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .graphicsLayer { translationY = chevronBob.dp.toPx() },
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

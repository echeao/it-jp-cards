package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.labelRes
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.ui.components.AnimatedFavoriteStarIcon
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.RecallMaskTogglePill
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.components.stationeryItemEntrance
import com.example.ui.theme.AppMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyUiState

@Composable
internal fun DeckCatalogCardItem(
    entry: DeckCatalogEntry,
    showKana: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onQuickAddToToday: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestRemoveUnlearned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = entry.card
    val scenarioColors = scenarioColorTokensFor(card.category)
    val favoriteColors = favoriteColorTokens()
    val view = LocalView.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardInteraction = remember { MutableInteractionSource() }
    val canDeleteUnlearned = !entry.isLearned &&
        (entry.origin == DeckOrigin.CUSTOM || entry.origin == DeckOrigin.PREFETCH)

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = cardInteraction,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 0.85.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isDarkSurface) 0.42f else 0.62f,
            ),
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .stationeryItemEntrance(entry.normalizedKey)
            .pressScale(cardInteraction, pressedScale = 0.985f)
            .testTag("deck_item_${entry.normalizedKey.hashCode()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 11.dp, end = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scenarioColors.container,
                        contentColor = scenarioColors.content,
                    ) {
                        Text(
                            text = card.category,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = stringResource(entry.origin.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                        )
                    }

                    when {
                        entry.isMastered -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.badge_mastered),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        entry.isLearned -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.deck_status_learning),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }

                        else -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 0.7.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.deck_status_unlearned),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                val stopSpeakingCd = stringResource(R.string.cd_stop_speaking)
                val speakTermCd = stringResource(R.string.cd_speak_term)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSpeak()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_deck_item_${entry.normalizedKey.hashCode()}"),
                    ) {
                        AnimatedContent(
                            targetState = isSpeaking,
                            transitionSpec = {
                                fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                            },
                            label = "deck_speak_icon_${entry.normalizedKey.hashCode()}",
                        ) { speaking ->
                            if (speaking) {
                                StationeryAudioWave(
                                    isPlaying = true,
                                    color = MaterialTheme.colorScheme.primary,
                                    size = 18.dp,
                                    modifier = Modifier.semantics {
                                        contentDescription = stopSpeakingCd
                                    },
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = speakTermCd,
                                    tint = scenarioColors.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    if (entry.isLearned) {
                        IconButton(
                            onClick = {
                                if (!entry.isFavorite) {
                                    StationeryHaptics.confirm(view)
                                } else {
                                    StationeryHaptics.lightTap(view)
                                }
                                onToggleFavorite()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("favorite_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            AnimatedFavoriteStarIcon(
                                itemKey = entry.normalizedKey,
                                isFavorite = entry.isFavorite,
                                activeTint = favoriteColors.accent,
                                inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                contentDescription = stringResource(
                                    if (entry.isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                                ),
                                iconSize = 20.dp,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                StationeryHaptics.confirm(view)
                                onQuickAddToToday()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_to_today),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    if (canDeleteUnlearned) {
                        IconButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onRequestRemoveUnlearned()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_remove_from_deck),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = card.targetTerm,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                AnimatedVisibility(
                    visible = showKana && card.kanaReading.isNotBlank(),
                    enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                        expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                        shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
                ) {
                    Text(
                        text = card.kanaReading,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Text(
                    text = card.meaningCn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun DeckEntryPreviewView(
    entry: DeckCatalogEntry,
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onRequestRemoveUnlearned: (DeckCatalogEntry) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onSavePersonalNote: (cardId: String, note: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val learnedId = entry.learnedCardId
    var localPreviewQuizSelection by remember(entry.normalizedKey) { mutableStateOf<Int?>(null) }
    val selectedQuizOption = if (learnedId != null) {
        uiState.quizSelections[learnedId]
    } else {
        localPreviewQuizSelection
    }
    val canDeleteUnlearned = !entry.isLearned &&
        (entry.origin == DeckOrigin.CUSTOM || entry.origin == DeckOrigin.PREFETCH)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("deck_preview_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onBack()
                    },
                    interactionSource = backInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(backInteraction, pressedScale = 0.90f)
                        .testTag("deck_preview_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_deck_list),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.deck_preview_title,
                            stringResource(entry.origin.labelRes()),
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            entry.isMastered -> stringResource(R.string.deck_preview_status_mastered)
                            entry.isLearned -> stringResource(R.string.deck_preview_status_learning)
                            else -> stringResource(R.string.deck_preview_status_unlearned)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                    onInverseSurface = true,
                )

                RecallMaskTogglePill(
                    isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                    onToggle = onToggleRecallMask,
                    onInverseSurface = true,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            FlashcardView(
                card = entry.card,
                showKana = uiState.showKana,
                speakingText = speakingText,
                fontScale = uiState.fontScale,
                selectedQuizOption = selectedQuizOption,
                onSpeakJapanese = onSpeakJapanese,
                onSelectQuizOption = { optionIdx ->
                    if (learnedId != null) {
                        onSelectQuizOption(learnedId, optionIdx)
                    } else {
                        localPreviewQuizSelection = optionIdx
                    }
                },
                onResetQuiz = {
                    if (learnedId != null) {
                        onResetQuiz(learnedId)
                    } else {
                        localPreviewQuizSelection = null
                    }
                },
                onToggleMastered = {
                    if (learnedId != null) {
                        onToggleMastered(learnedId)
                    } else {
                        onAddEntryToToday(entry.normalizedKey, false)
                    }
                },
                onToggleFavorite = {
                    if (learnedId != null) {
                        onToggleFavorite(learnedId)
                    } else {
                        onAddEntryToToday(entry.normalizedKey, true)
                    }
                },
                isRecallMaskEnabled = uiState.isRecallMaskEnabled,
                onSavePersonalNote = learnedId?.let { id -> { note -> onSavePersonalNote(id, note) } },
                modifier = Modifier.fillMaxSize(),
            )
        }

        AnimatedVisibility(
            visible = !entry.isLearned,
            enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(140, easing = AppMotion.EmphasizedAccelerate)) +
                shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val addFavInteraction = remember { MutableInteractionSource() }
                val addTodayInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (canDeleteUnlearned) {
                        IconButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onRequestRemoveUnlearned(entry)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("deck_preview_remove_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_remove_from_deck),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            StationeryHaptics.confirm(view)
                            onAddEntryToToday(entry.normalizedKey, true)
                        },
                        interactionSource = addFavInteraction,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressScale(addFavInteraction, pressedScale = 0.96f)
                            .testTag("deck_preview_add_favorite_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.deck_preview_add_favorite),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Button(
                        onClick = {
                            StationeryHaptics.confirm(view)
                            onAddEntryToToday(entry.normalizedKey, false)
                        },
                        interactionSource = addTodayInteraction,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressScale(addTodayInteraction, pressedScale = 0.96f)
                            .testTag("deck_preview_add_today_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.deck_preview_add_today),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

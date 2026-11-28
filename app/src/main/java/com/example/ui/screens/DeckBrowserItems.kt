package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeckCatalogEntry
import com.example.model.DeckOrigin
import com.example.ui.components.FlashcardView
import com.example.ui.components.KanaTogglePill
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
    val haptic = LocalHapticFeedback.current
    val canDeleteUnlearned = !entry.isLearned &&
        (entry.origin == DeckOrigin.CUSTOM || entry.origin == DeckOrigin.PREFETCH)

    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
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
                            text = entry.origin.label,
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
                                        text = "已掌握",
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
                                    text = "学习中",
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
                                    text = "未抽学",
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSpeak()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_deck_item_${entry.normalizedKey.hashCode()}"),
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isSpeaking) R.string.cd_stop_speaking else R.string.cd_speak_term,
                            ),
                            tint = if (isSpeaking) MaterialTheme.colorScheme.primary else scenarioColors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (entry.isLearned) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(
                                    if (entry.isFavorite) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
                                )
                                onToggleFavorite()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("favorite_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = if (entry.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(
                                    if (entry.isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                                ),
                                tint = if (entry.isFavorite) {
                                    favoriteColors.accent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuickAddToToday()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "加入今日学习",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    if (canDeleteUnlearned) {
                        IconButton(
                            onClick = onRequestRemoveUnlearned,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_deck_item_${entry.normalizedKey.hashCode()}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移出待学词库",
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
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onRequestRemoveUnlearned: (DeckCatalogEntry) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("deck_preview_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回词库列表",
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "${entry.origin.label} · 词卡预览",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            entry.isMastered -> "已在学习库 · 已掌握"
                            entry.isLearned -> "已在学习库 · 待复习"
                            else -> "尚未抽学 · 可直接试听、自测或加入今日学习"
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
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (!entry.isLearned) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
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
                            onClick = { onRequestRemoveUnlearned(entry) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("deck_preview_remove_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "移出待学词库",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { onAddEntryToToday(entry.normalizedKey, true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("deck_preview_add_favorite_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "加入并收藏",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Button(
                        onClick = { onAddEntryToToday(entry.normalizedKey, false) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("deck_preview_add_today_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "加入今日学习",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

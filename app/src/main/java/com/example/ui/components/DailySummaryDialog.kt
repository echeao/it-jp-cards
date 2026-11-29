package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailySummaryResult
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion

@Composable
fun DailySummaryDialog(
    todayDate: String,
    todayCards: List<StudyCard>,
    showKana: Boolean,
    hasApiKey: Boolean,
    isGenerating: Boolean,
    summary: DailySummaryResult?,
    errorMessage: String?,
    onSpeakJapanese: (String) -> Unit,
    onRefreshSummary: () -> Unit,
    onGoToSettings: () -> Unit,
    onDismiss: () -> Unit,
    speakingText: String? = null,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val stopSpeakingCd = stringResource(R.string.cd_stop_speaking)
    val masteredCount = todayCards.count { it.isMastered }
    val pendingCount = todayCards.size - masteredCount

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("daily_summary_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Summarize,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.summary_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(
                        R.string.summary_dialog_subtitle,
                        todayDate,
                        todayCards.size,
                        masteredCount,
                        pendingCount,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. AI Review Advice Card
                val adviceStateKey = when {
                    isGenerating -> 0
                    !hasApiKey -> 1
                    errorMessage != null -> 2
                    summary != null -> 3
                    else -> 4
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.gentleSpring(),
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = summary?.headline ?: stringResource(R.string.summary_ai_advice_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        AnimatedContent(
                            targetState = adviceStateKey,
                            transitionSpec = {
                                fadeIn(tween(180, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                                    fadeOut(tween(100, easing = AppMotion.EmphasizedAccelerate))
                            },
                            label = "daily_summary_advice_state",
                        ) { stateKey ->
                            when (stateKey) {
                                0 -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            text = stringResource(R.string.summary_ai_generating),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                1 -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = stringResource(R.string.summary_no_api_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(
                                            onClick = {
                                                StationeryHaptics.lightTap(view)
                                                onDismiss()
                                                onGoToSettings()
                                            },
                                            modifier = Modifier.testTag("summary_goto_settings_button"),
                                        ) {
                                            Text(stringResource(R.string.summary_goto_settings))
                                        }
                                    }
                                }

                                2 -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = errorMessage.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                StationeryHaptics.lightTap(view)
                                                onRefreshSummary()
                                            },
                                            modifier = Modifier.testTag("summary_retry_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.action_retry))
                                        }
                                    }
                                }

                                3 -> {
                                    val resolvedSummary = summary
                                    if (resolvedSummary != null) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = resolvedSummary.reviewAdvice,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.testTag("summary_advice_text"),
                                            )

                                            if (resolvedSummary.keyFocusPoints.isNotEmpty()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    resolvedSummary.keyFocusPoints.forEach { point ->
                                                        Text(
                                                            text = "• $point",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }

                                            if (resolvedSummary.jpClosingSentence.isNotBlank()) {
                                                val isClosingSpeaking = speakingText != null &&
                                                    speakingText == resolvedSummary.jpClosingSentence.trim()
                                                val speakInteraction = remember { MutableInteractionSource() }
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 10.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                                        ) {
                                                            Text(
                                                                text = resolvedSummary.jpClosingSentence,
                                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                                    fontWeight = FontWeight.Medium,
                                                                ),
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            )
                                                            if (resolvedSummary.jpClosingTranslation.isNotBlank()) {
                                                                Text(
                                                                    text = resolvedSummary.jpClosingTranslation,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                StationeryHaptics.lightTap(view)
                                                                onSpeakJapanese(resolvedSummary.jpClosingSentence)
                                                            },
                                                            interactionSource = speakInteraction,
                                                            modifier = Modifier
                                                                .pressScale(speakInteraction, pressedScale = 0.90f)
                                                                .testTag("speak_summary_closing_button"),
                                                        ) {
                                                            if (isClosingSpeaking) {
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
                                                                    contentDescription = stringResource(R.string.cd_speak_example),
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(18.dp),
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
                    }
                }

                // 2. Today's Key Vocabulary Recap
                Text(
                    text = stringResource(R.string.summary_vocab_recap_title, todayCards.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Show unmastered cards first so the user sees what to review right away
                    val sortedForRecap = todayCards.sortedBy { it.isMastered }
                    sortedForRecap.forEachIndexed { index, card ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (card.isMastered) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = stringResource(
                                    if (card.isMastered) R.string.badge_mastered else R.string.badge_unmastered,
                                ),
                                tint = if (card.isMastered) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                modifier = Modifier.size(16.dp),
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = card.targetTerm,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (showKana && card.kanaReading.isNotBlank()) {
                                    Text(
                                        text = card.kanaReading,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = card.meaningCn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            val isTermSpeaking = speakingText != null && speakingText == card.targetTerm.trim()
                            val termSpeakInteraction = remember(card.id) { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onSpeakJapanese(card.targetTerm)
                                },
                                interactionSource = termSpeakInteraction,
                                modifier = Modifier
                                    .size(36.dp)
                                    .pressScale(termSpeakInteraction, pressedScale = 0.90f),
                            ) {
                                if (isTermSpeaking) {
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
                                        contentDescription = stringResource(R.string.cd_speak_term),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (index < sortedForRecap.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (hasApiKey && !isGenerating) {
                TextButton(
                    onClick = onRefreshSummary,
                    modifier = Modifier.testTag("refresh_summary_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.summary_regenerate))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_summary_dialog_button"),
            ) {
                Text(stringResource(R.string.action_done))
            }
        },
    )
}

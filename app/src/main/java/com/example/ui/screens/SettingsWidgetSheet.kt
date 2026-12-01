package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.labelRes
import com.example.data.shortLabelRes
import com.example.model.StudyCard
import com.example.model.WidgetFeedMode
import com.example.model.WidgetVisualStyle
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.favoriteColorTokens
import com.example.viewmodel.StudyUiState
import com.example.widget.WidgetStateStore

@Composable
internal fun SettingsWidgetSheetContent(
    uiState: StudyUiState,
    onSelectFeedMode: (WidgetFeedMode) -> Unit,
    onSelectVisualStyle: (WidgetVisualStyle) -> Unit,
    onSetRecallMaskEnabled: (Boolean) -> Unit,
    onSetShowKana: (Boolean) -> Unit,
    onSetAutoRotateEnabled: (Boolean) -> Unit,
    onRequestPinWidget: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val previewCard = remember(
        uiState.allCards,
        uiState.todayCards,
        uiState.dueReviewCards,
        uiState.widgetFeedMode,
    ) {
        WidgetStateStore.buildCandidatePool(
            allCards = uiState.allCards,
            todayCards = uiState.todayCards,
            dueCards = uiState.dueReviewCards,
            feedMode = uiState.widgetFeedMode,
        ).firstOrNull()
    }

    SettingsSheetContainer(
        title = stringResource(R.string.widget_sheet_title),
        modifier = Modifier.testTag("widget_config_sheet"),
    ) {
        // 1. Live Interactive Mini Widget Preview over Ambient Wallpaper Backdrop
        LiveWidgetPreviewStage(
            previewCard = previewCard,
            todayMasteredCount = uiState.todayMasteredCount,
            todayTotalCount = uiState.todayCards.size,
            dueReviewCount = uiState.dueReviewCount,
            feedMode = uiState.widgetFeedMode,
            visualStyle = uiState.widgetVisualStyle,
            recallMaskEnabled = uiState.widgetRecallMaskEnabled,
            showKana = uiState.widgetShowKana,
        )

        // 2. Active Pin Status Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (uiState.activeWidgetCount > 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
            )
            Text(
                text = if (uiState.activeWidgetCount > 0) {
                    stringResource(R.string.widget_sheet_status_added, uiState.activeWidgetCount)
                } else {
                    stringResource(R.string.widget_sheet_status_unadded)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("widget_sheet_status_text"),
            )
        }

        // 3. Feed Mode Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.widget_sheet_feed_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StationerySegmentedControl(
                options = WidgetFeedMode.entries,
                selectedOption = uiState.widgetFeedMode,
                labelFor = { context.getString(it.shortLabelRes()) },
                tagFor = { "widget_feed_${it.name.lowercase()}" },
                onSelect = onSelectFeedMode,
                modifier = Modifier.testTag("widget_feed_segmented"),
            )
        }

        // 4. Visual Style Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.widget_sheet_style_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StationerySegmentedControl(
                options = WidgetVisualStyle.entries,
                selectedOption = uiState.widgetVisualStyle,
                labelFor = { context.getString(it.labelRes()) },
                tagFor = { "widget_style_${it.name.lowercase()}" },
                onSelect = onSelectVisualStyle,
                modifier = Modifier.testTag("widget_style_segmented"),
            )
        }

        // 5. Study Assist Toggles
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.widget_sheet_toggles_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    WidgetSwitchRow(
                        title = stringResource(R.string.widget_toggle_recall_title),
                        subtitle = stringResource(R.string.widget_toggle_recall_sub),
                        checked = uiState.widgetRecallMaskEnabled,
                        onCheckedChange = onSetRecallMaskEnabled,
                        switchTag = "widget_toggle_recall",
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    WidgetSwitchRow(
                        title = stringResource(R.string.widget_toggle_kana_title),
                        subtitle = null,
                        checked = uiState.widgetShowKana,
                        onCheckedChange = onSetShowKana,
                        switchTag = "widget_toggle_kana",
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    WidgetSwitchRow(
                        title = stringResource(R.string.widget_toggle_auto_rotate_title),
                        subtitle = stringResource(R.string.widget_toggle_auto_rotate_sub),
                        checked = uiState.widgetAutoRotateEnabled,
                        onCheckedChange = onSetAutoRotateEnabled,
                        switchTag = "widget_toggle_auto_rotate",
                    )
                }
            }
        }

        // 6. Primary One-Tap Pin to Home Screen Button
        val pinInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                StationeryHaptics.lightTap(view)
                onRequestPinWidget()
            },
            interactionSource = pinInteraction,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pressScale(pinInteraction, pressedScale = 0.97f)
                .testTag("widget_pin_to_home_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AddToHomeScreen,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (uiState.activeWidgetCount > 0) {
                    stringResource(R.string.widget_pin_cta_add_another)
                } else {
                    stringResource(R.string.widget_pin_cta)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }

        // 7. Subtle Manual-Add Fallback Guide (for custom launchers such as HyperOS / MIUI)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
            border = BorderStroke(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_manual_guide_box"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = stringResource(R.string.widget_manual_guide_title),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.widget_manual_guide_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetPreviewStage(
    previewCard: StudyCard?,
    todayMasteredCount: Int,
    todayTotalCount: Int,
    dueReviewCount: Int,
    feedMode: WidgetFeedMode,
    visualStyle: WidgetVisualStyle,
    recallMaskEnabled: Boolean,
    showKana: Boolean,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val view = LocalView.current
    var previewRevealed by remember { mutableStateOf(false) }

    LaunchedEffect(recallMaskEnabled, previewCard?.id, feedMode) {
        previewRevealed = false
    }

    val stageBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        },
    )

    val cardBgTarget = when (visualStyle) {
        WidgetVisualStyle.STATIONERY -> MaterialTheme.colorScheme.surface
        WidgetVisualStyle.HYPER_GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.76f)
        WidgetVisualStyle.HIGH_CONTRAST -> if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            Color.White
        }
    }
    val cardBorderTarget = when (visualStyle) {
        WidgetVisualStyle.STATIONERY -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        WidgetVisualStyle.HYPER_GLASS -> MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.22f else 0.16f)
        WidgetVisualStyle.HIGH_CONTRAST -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    }
    val cardBg by animateColorAsState(
        targetValue = cardBgTarget,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "widget_preview_bg",
    )
    val cardBorder by animateColorAsState(
        targetValue = cardBorderTarget,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "widget_preview_border",
    )

    val termText = previewCard?.targetTerm ?: stringResource(R.string.widget_preview_term)
    val kanaText = previewCard?.kanaReading ?: stringResource(R.string.widget_preview_kana)
    val meaningText = previewCard?.meaningCn ?: stringResource(R.string.widget_preview_meaning)
    val categoryText = previewCard?.category ?: stringResource(R.string.widget_preview_category)
    val isFav = previewCard?.isFavorite == true
    val isMastered = previewCard?.isMastered == true
    val feedShortLabel = stringResource(feedMode.shortLabelRes())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(stageBrush)
            .padding(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(
                width = if (visualStyle == WidgetVisualStyle.HIGH_CONTRAST) 1.1.dp else 0.85.dp,
                color = cardBorder,
            ),
            shadowElevation = if (isDark || visualStyle == WidgetVisualStyle.HYPER_GLASS) 0.dp else 1.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_live_preview_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header row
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
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "$feedShortLabel · $categoryText",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (todayTotalCount > 0) {
                                stringResource(R.string.widget_progress_format, todayMasteredCount, todayTotalCount)
                            } else {
                                stringResource(R.string.widget_preview_progress)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        if (dueReviewCount > 0) {
                            Text(
                                text = stringResource(R.string.widget_due_format, dueReviewCount),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Term + Kana
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = termText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showKana && kanaText.isNotBlank() && kanaText != termText) {
                        Text(
                            text = kanaText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Meaning or Active Recall Mask (interactive preview)
                val maskActive = recallMaskEnabled && !previewRevealed
                AnimatedContent(
                    targetState = maskActive,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                    label = "widget_preview_recall_mask",
                ) { masked ->
                    if (masked) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    StationeryHaptics.lightTap(view)
                                    previewRevealed = true
                                },
                        ) {
                            Text(
                                text = stringResource(R.string.widget_tap_reveal_meaning),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    } else {
                        Text(
                            text = meaningText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = recallMaskEnabled) {
                                    StationeryHaptics.lightTap(view)
                                    previewRevealed = false
                                },
                        )
                    }
                }

                // Bottom micro-bar preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isMastered) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f),
                        ),
                    ) {
                        Text(
                            text = stringResource(
                                if (isMastered) R.string.widget_action_mastered_done else R.string.widget_action_mark_mastered,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isFav) favoriteColorTokens().accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.widget_next_card),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String,
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable {
                StationeryHaptics.lightTap(view)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                StationeryHaptics.lightTap(view)
                onCheckedChange(next)
            },
            modifier = Modifier.testTag(switchTag),
        )
    }
}

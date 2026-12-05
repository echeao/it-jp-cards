package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyCardOperations

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParsedCardsReviewSheet(
    cards: List<StudyCard>,
    selectedCardIds: Set<String>,
    duplicateTermKeys: Set<String>,
    showKana: Boolean,
    autoFavoritePastedCards: Boolean,
    speakingText: String?,
    onToggleSelectCard: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onSetAutoFavorite: (Boolean) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        ParsedCardsReviewContent(
            cards = cards,
            selectedCardIds = selectedCardIds,
            duplicateTermKeys = duplicateTermKeys,
            showKana = showKana,
            autoFavoritePastedCards = autoFavoritePastedCards,
            speakingText = speakingText,
            onToggleSelectCard = onToggleSelectCard,
            onSelectAll = onSelectAll,
            onClearAll = onClearAll,
            onSetAutoFavorite = onSetAutoFavorite,
            onSpeakJapanese = onSpeakJapanese,
            onConfirmImport = onConfirmImport,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun ParsedCardsReviewContent(
    cards: List<StudyCard>,
    selectedCardIds: Set<String>,
    duplicateTermKeys: Set<String>,
    showKana: Boolean,
    autoFavoritePastedCards: Boolean,
    speakingText: String?,
    onToggleSelectCard: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onSetAutoFavorite: (Boolean) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val favoriteColors = favoriteColorTokens()
    val totalCount = cards.size
    val selectedCount = cards.count { it.id in selectedCardIds }
    val isAllSelected = totalCount > 0 && selectedCount == totalCount
    var expandedCardIds by remember(cards) { mutableStateOf<Set<String>>(emptySet()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("parsed_review_sheet"),
    ) {
        // 顶部摘要与全选控制栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                val selectedSemantics = stringResource(
                    R.string.parsed_review_selected_semantics,
                    selectedCount,
                    totalCount,
                )
                Text(
                    text = stringResource(R.string.parsed_review_title, totalCount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .testTag("parsed_review_selected_count")
                        .clearAndSetSemantics {
                            text = AnnotatedString(selectedSemantics)
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.parsed_review_selected_prefix),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                            maxLines = 1,
                        )
                        RollingCounterText(
                            value = selectedCount,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "/$totalCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            TextButton(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    if (isAllSelected) onClearAll() else onSelectAll()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parsed_review_toggle_all_button"),
            ) {
                Text(
                    text = if (isAllSelected) {
                        stringResource(R.string.parsed_review_clear_all)
                    } else {
                        stringResource(R.string.parsed_review_select_all)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )

        // 候选词卡列表（支持单卡点击原地展开详情）
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = cards,
                key = { _, card -> card.id },
            ) { index, card ->
                val isSelected = card.id in selectedCardIds
                val isExpanded = card.id in expandedCardIds
                val isDuplicate = StudyCardOperations.normalizeTermKey(card.targetTerm) in duplicateTermKeys
                ParsedCandidateCard(
                    index = index,
                    card = card,
                    isSelected = isSelected,
                    isExpanded = isExpanded,
                    isDuplicate = isDuplicate,
                    showKana = showKana,
                    speakingText = speakingText,
                    onToggleSelect = {
                        StationeryHaptics.lightTap(view)
                        onToggleSelectCard(card.id)
                    },
                    onToggleExpand = {
                        StationeryHaptics.lightTap(view)
                        expandedCardIds = if (isExpanded) {
                            expandedCardIds - card.id
                        } else {
                            expandedCardIds + card.id
                        }
                    },
                    onSpeakJapanese = onSpeakJapanese,
                )
            }
        }

        // 底部吸底操作栏（自动收藏开关 + 放弃 / 加入今日）
        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = favoriteColors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.parsed_review_auto_favorite),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Switch(
                    checked = autoFavoritePastedCards,
                    onCheckedChange = { enabled ->
                        StationeryHaptics.lightTap(view)
                        onSetAutoFavorite(enabled)
                    },
                    modifier = Modifier.testTag("parsed_review_auto_favorite_switch"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val discardInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onDismiss()
                    },
                    interactionSource = discardInteraction,
                    shape = RoundedCornerShape(14.dp),
                    border = stationeryOutlinedButtonBorder(),
                    modifier = Modifier
                        .weight(0.35f)
                        .height(48.dp)
                        .pressScale(discardInteraction, pressedScale = 0.97f)
                        .testTag("parsed_review_discard_button"),
                ) {
                    Text(
                        text = stringResource(R.string.parsed_review_discard),
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                val confirmInteraction = remember { MutableInteractionSource() }
                val confirmEnabled = selectedCount > 0
                Button(
                    onClick = {
                        StationeryHaptics.confirm(view)
                        onConfirmImport()
                    },
                    enabled = confirmEnabled,
                    interactionSource = confirmInteraction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.65f)
                        .height(48.dp)
                        .pressScale(
                            confirmInteraction,
                            pressedScale = 0.97f,
                            enabled = confirmEnabled,
                        )
                        .testTag("parsed_review_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.parsed_review_confirm, selectedCount),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParsedCandidateCard(
    index: Int,
    card: StudyCard,
    isSelected: Boolean,
    isExpanded: Boolean,
    isDuplicate: Boolean,
    showKana: Boolean,
    speakingText: String?,
    onToggleSelect: () -> Unit,
    onToggleExpand: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val scenarioColors = scenarioColorTokensFor(card.category)
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val cardAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.60f,
        animationSpec = tween(if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_FAST),
        label = "parsed_card_alpha_$index",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.44f else 0.34f)
        } else {
            outlineVariant.copy(alpha = if (isDarkSurface) 0.35f else 0.48f)
        },
        animationSpec = tween(if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_FAST),
        label = "parsed_card_border_$index",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_FAST,
            easing = AppMotion.EmphasizedDecelerate,
        ),
        label = "parsed_card_chevron_$index",
    )

    val selectCd = stringResource(R.string.cd_toggle_select_card)
    val expandCd = stringResource(R.string.cd_expand_parsed_card)
    val isTermSpeaking = speakingText == card.targetTerm
    val isExampleSpeaking = speakingText == card.exampleSentence

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        border = BorderStroke(width = 0.85.dp, color = borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = cardAlpha },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 卡片摘要主行：左侧勾选 + 中间词条/释义 + 右侧试听/展开箭头
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = expandCd,
                        onClick = onToggleExpand,
                    )
                    .padding(start = 4.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)
                    .testTag("parsed_card_item_$index"),
                verticalAlignment = Alignment.Top,
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = selectCd }
                        .testTag("parsed_card_checkbox_$index"),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // 场景语义色点胶囊（允许在窄屏优先省略，确保「库中已有」徽标始终完整可见）
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = scenarioColors.container.copy(alpha = if (isDarkSurface) 0.55f else 0.72f),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(scenarioColors.accent),
                                )
                                Text(
                                    text = card.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scenarioColors.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isDuplicate) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("parsed_card_duplicate_badge_$index"),
                            ) {
                                Text(
                                    text = stringResource(R.string.parsed_review_duplicate_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    FuriganaText(
                        text = card.targetTerm,
                        kanaReading = card.kanaReading,
                        showKana = showKana,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        rubyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        rubyGap = 1.dp,
                        lineGap = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = card.meaningCn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TtsSpeakerButton(
                        isSpeaking = isTermSpeaking,
                        contentDescription = stringResource(R.string.cd_speak_term),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = outlineVariant.copy(alpha = 0.55f),
                        activeAccentColor = MaterialTheme.colorScheme.primary,
                        compact = true,
                        onClick = { onSpeakJapanese(card.targetTerm) },
                        modifier = Modifier.testTag("parsed_card_speak_$index"),
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = expandCd,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }
            }

            // 原地展开完整卡片详情（例句 / 逻辑解析 / 自测题预览）
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(
                    tween(
                        durationMillis = if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_MEDIUM,
                        easing = AppMotion.EmphasizedDecelerate,
                    ),
                ) + expandVertically(
                    tween(
                        durationMillis = if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_MEDIUM,
                        easing = AppMotion.EmphasizedDecelerate,
                    ),
                ),
                exit = fadeOut(
                    tween(
                        durationMillis = if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_FAST,
                        easing = AppMotion.EmphasizedAccelerate,
                    ),
                ) + shrinkVertically(
                    tween(
                        durationMillis = if (reducedMotion) AppMotion.DURATION_INSTANT else AppMotion.DURATION_FAST,
                        easing = AppMotion.EmphasizedAccelerate,
                    ),
                ),
            ) {
                val exampleHighlightRanges = remember(card.exampleSentence, card.targetTerm) {
                    findExampleHighlightRanges(
                        sentence = card.exampleSentence,
                        targetTerm = card.targetTerm,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                        .testTag("parsed_card_expanded_$index"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = outlineVariant.copy(alpha = 0.42f),
                    )

                    // 例句区块
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.parsed_review_example_label),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = scenarioColors.content,
                                )
                                TtsSpeakerButton(
                                    isSpeaking = isExampleSpeaking,
                                    contentDescription = stringResource(R.string.cd_speak_example),
                                    containerColor = surfaceColor,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                    borderColor = outlineVariant.copy(alpha = 0.5f),
                                    activeAccentColor = MaterialTheme.colorScheme.primary,
                                    compact = true,
                                    onClick = { onSpeakJapanese(card.exampleSentence) },
                                )
                            }
                            FuriganaText(
                                text = card.exampleSentence,
                                kanaReading = card.exampleKana,
                                showKana = showKana,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                rubyColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.84f),
                                highlightRanges = exampleHighlightRanges,
                                highlightBackgroundColor = scenarioColors.container.copy(alpha = 0.85f),
                                highlightTextColor = scenarioColors.content,
                                highlightRubyColor = scenarioColors.accent,
                                rubyGap = 1.dp,
                                lineGap = 4.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (card.exampleTranslation.isNotBlank()) {
                                Text(
                                    text = card.exampleTranslation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 逻辑解析区块（柔和暖珊瑚背景，无重边框）
                    if (card.logicBreakdown.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(
                                alpha = if (isDarkSurface) 0.24f else 0.44f,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.parsed_review_logic_label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                                Text(
                                    text = card.logicBreakdown,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    // 精简自测题预览
                    if (card.quiz.question.isNotBlank() && card.quiz.options.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Quiz,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = card.quiz.question,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                card.quiz.options.forEachIndexed { optIdx, option ->
                                    val isCorrect = optIdx == card.quiz.correctIndex
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isCorrect) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                            color = if (isCorrect) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                                if (card.quiz.explanation.isNotBlank()) {
                                    Text(
                                        text = stringResource(
                                            R.string.parsed_review_explanation_prefix,
                                            card.quiz.explanation,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

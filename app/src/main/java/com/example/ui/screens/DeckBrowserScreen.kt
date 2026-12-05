package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.example.model.DeckCatalogEntry
import com.example.model.DeckSourceFilter
import com.example.model.DeckStudyStatusFilter
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.ui.components.DangerLevel
import com.example.ui.components.DangerousActionConfirmDialog
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.MasteryProgressHairline
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.StudyUiState

@Composable
fun DeckBrowserScreen(
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onToggleRecallMask: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSourceFilter: (DeckSourceFilter) -> Unit,
    onSelectStatusFilter: (DeckStudyStatusFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onOpenEntryPreview: (String) -> Unit,
    onCloseEntryPreview: () -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onRemoveUnlearnedEntry: (normalizedKey: String) -> Unit,
    onSelectQuizOption: (cardId: String, optionIndex: Int) -> Unit,
    onResetQuiz: (cardId: String) -> Unit,
    onToggleMastered: (cardId: String) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onSavePersonalNote: (cardId: String, note: String) -> Unit,
    onJumpToAiPasteWithTerm: (String) -> Unit,
    onEditCard: ((StudyCard) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewEntry = uiState.previewingDeckEntry
    val reducedMotion = LocalReducedMotion.current
    var pendingRemoveEntry by remember { mutableStateOf<DeckCatalogEntry?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = previewEntry != null,
            transitionSpec = {
                AppMotion.hierarchicalTransform(
                    isForward = targetState,
                    reducedMotion = reducedMotion,
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            label = "deck_browser_mode_transition",
        ) { isPreviewing ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
            if (isPreviewing && previewEntry != null) {
                DeckEntryPreviewView(
                    entry = previewEntry,
                    uiState = uiState,
                    speakingText = speakingText,
                    onBack = onCloseEntryPreview,
                    onToggleGlobalKana = onToggleGlobalKana,
                    onToggleRecallMask = onToggleRecallMask,
                    onSpeakJapanese = onSpeakJapanese,
                    onAddEntryToToday = onAddEntryToToday,
                    onRequestRemoveUnlearned = { pendingRemoveEntry = it },
                    onSelectQuizOption = onSelectQuizOption,
                    onResetQuiz = onResetQuiz,
                    onToggleMastered = onToggleMastered,
                    onToggleFavorite = onToggleFavorite,
                    onSavePersonalNote = onSavePersonalNote,
                    onEditCard = onEditCard,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                DeckBrowserListView(
                    uiState = uiState,
                    speakingText = speakingText,
                    onBack = onBack,
                    onToggleGlobalKana = onToggleGlobalKana,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectSourceFilter = onSelectSourceFilter,
                    onSelectStatusFilter = onSelectStatusFilter,
                    onSelectScenarioFilter = onSelectScenarioFilter,
                    onResetFilters = onResetFilters,
                    onOpenEntryPreview = onOpenEntryPreview,
                    onSpeakJapanese = onSpeakJapanese,
                    onAddEntryToToday = onAddEntryToToday,
                    onToggleFavorite = onToggleFavorite,
                    onRequestRemoveUnlearned = { pendingRemoveEntry = it },
                    onJumpToAiPasteWithTerm = onJumpToAiPasteWithTerm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }

    pendingRemoveEntry?.let { entryToRemove ->
        val originLabel = stringResource(entryToRemove.origin.labelRes())
        DangerousActionConfirmDialog(
            dangerLevel = DangerLevel.CAUTION,
            title = stringResource(R.string.deck_remove_title, entryToRemove.card.targetTerm),
            description = stringResource(R.string.deck_remove_desc, originLabel),
            impactPoints = listOf(
                stringResource(R.string.deck_remove_impact_1, originLabel, entryToRemove.card.category),
                stringResource(R.string.deck_remove_impact_2),
            ),
            confirmLabel = stringResource(R.string.action_confirm_remove),
            dialogTestTag = "remove_deck_entry_dialog",
            confirmButtonTestTag = "confirm_remove_deck_entry_button",
            onConfirm = {
                pendingRemoveEntry = null
                onRemoveUnlearnedEntry(entryToRemove.normalizedKey)
            },
            onDismiss = { pendingRemoveEntry = null },
        )
    }
}

@Composable
private fun DeckBrowserListView(
    uiState: StudyUiState,
    speakingText: String?,
    onBack: () -> Unit,
    onToggleGlobalKana: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSourceFilter: (DeckSourceFilter) -> Unit,
    onSelectStatusFilter: (DeckStudyStatusFilter) -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    onResetFilters: () -> Unit,
    onOpenEntryPreview: (String) -> Unit,
    onSpeakJapanese: (String) -> Unit,
    onAddEntryToToday: (normalizedKey: String, markFavorite: Boolean) -> Unit,
    onToggleFavorite: (cardId: String) -> Unit,
    onRequestRemoveUnlearned: (DeckCatalogEntry) -> Unit,
    onJumpToAiPasteWithTerm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredEntries = uiState.filteredDeckEntries
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val learnedRatio = if (uiState.deckTotalCount == 0) {
        0f
    } else {
        (uiState.deckLearnedCount.toFloat() / uiState.deckTotalCount.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        .testTag("deck_browser_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.deck_browser_header_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.deck_browser_header_summary,
                            uiState.deckTotalCount,
                            uiState.deckLearnedCount,
                            uiState.deckUnlearnedCount,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("deck_browser_summary_text"),
                    )
                }

                KanaTogglePill(
                    showKana = uiState.showKana,
                    onToggle = onToggleGlobalKana,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 精简顶栏 + 3dp 极细覆盖率发丝线融合，省去冗余独立进度卡片释放首屏列表高度
            MasteryProgressHairline(
                progress = learnedRatio,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                fillColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("deck_browser_overview_card"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 对齐历史/收藏页的 42dp 紧凑圆角搜索胶囊
            var isSearchFocused by remember { mutableStateOf(false) }
            val searchBorderColor by animateColorAsState(
                targetValue = if (isSearchFocused) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.40f else 0.62f,
                    )
                },
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "deck_search_border",
            )
            val searchIconTint by animateColorAsState(
                targetValue = if (isSearchFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "deck_search_icon_tint",
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (isSearchFocused) 1.15.dp else 0.85.dp, searchBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = searchIconTint,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (uiState.deckSearchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.deck_browser_search_placeholder),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = uiState.deckSearchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isSearchFocused = it.isFocused }
                                .testTag("deck_browser_search_input"),
                        )
                    }
                    AnimatedVisibility(
                        visible = uiState.deckSearchQuery.isNotEmpty(),
                        enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                    ) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .size(34.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("deck_browser_clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 第一排：来源轻胶囊（紧凑单行）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sourceCountMap = mapOf(
                    DeckSourceFilter.ALL to uiState.deckTotalCount,
                    DeckSourceFilter.BUILTIN to uiState.deckBuiltInCount,
                    DeckSourceFilter.CUSTOM to uiState.deckCustomCount,
                    DeckSourceFilter.PREFETCH to uiState.deckPrefetchCount,
                    DeckSourceFilter.PERSONAL to uiState.deckPersonalCount,
                )
                DeckSourceFilter.entries.forEach { source ->
                    val count = sourceCountMap[source] ?: 0
                    val isSelected = uiState.deckSourceFilter == source
                    DeckCompactFilterPill(
                        label = "${stringResource(source.labelRes())} $count",
                        selected = isSelected,
                        isDarkSurface = isDarkSurface,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSelectSourceFilter(source)
                        },
                        modifier = Modifier.testTag("deck_source_filter_${source.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 第二排：学习状态胶囊 + 右侧独立可折叠「场景」抽屉触发胶囊（彻底消灭同排双蓝底高亮）
            var isScenarioDrawerExpanded by rememberSaveable { mutableStateOf(false) }
            val hasScenarioFilter = uiState.deckScenarioFilter != StudyScenario.MIXED
            val activeScenarioColors = scenarioColorTokensFor(uiState.deckScenarioFilter.displayName)
            val scenarioChevronRotation by animateFloatAsState(
                targetValue = if (isScenarioDrawerExpanded) 180f else 0f,
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "deck_scenario_chevron",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DeckStudyStatusFilter.entries.forEach { status ->
                        val isSelected = uiState.deckStatusFilter == status
                        DeckCompactFilterPill(
                            label = stringResource(status.labelRes()),
                            selected = isSelected,
                            isDarkSurface = isDarkSurface,
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onSelectStatusFilter(status)
                            },
                            modifier = Modifier.testTag("deck_status_filter_${status.name.lowercase()}"),
                        )
                    }
                }

                // 右侧固定可折叠「场景」触发胶囊（与历史复习页完全同源）
                val drawerInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .pressScale(drawerInteraction, pressedScale = 0.94f)
                        .clickable(
                            interactionSource = drawerInteraction,
                            indication = null,
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                isScenarioDrawerExpanded = !isScenarioDrawerExpanded
                            },
                        )
                        .testTag("deck_scenario_drawer_toggle"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasScenarioFilter || isScenarioDrawerExpanded) {
                            activeScenarioColors.container.copy(alpha = if (isDarkSurface) 0.55f else 0.78f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = 0.7.dp,
                            color = if (hasScenarioFilter || isScenarioDrawerExpanded) {
                                activeScenarioColors.accent.copy(alpha = 0.34f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDarkSurface) 0.32f else 0.48f,
                                )
                            },
                        ),
                        modifier = Modifier.height(30.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (hasScenarioFilter) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(activeScenarioColors.accent),
                                )
                            }
                            Text(
                                text = if (hasScenarioFilter) {
                                    stringResource(uiState.deckScenarioFilter.shortLabelRes())
                                } else {
                                    stringResource(R.string.history_scenario_pill)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (hasScenarioFilter) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (hasScenarioFilter) {
                                    activeScenarioColors.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = if (hasScenarioFilter) {
                                    activeScenarioColors.accent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .size(15.dp)
                                    .graphicsLayer { rotationZ = scenarioChevronRotation },
                            )
                        }
                    }
                }
            }

            // 展开的场景语义色胶囊抽屉
            AnimatedVisibility(
                visible = isScenarioDrawerExpanded,
                enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                    expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(110)) +
                    shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudyScenario.entries.forEach { scenario ->
                        val isSelected = uiState.deckScenarioFilter == scenario
                        val chipLabel = if (scenario == StudyScenario.MIXED) {
                            stringResource(R.string.deck_browser_all_scenarios)
                        } else {
                            stringResource(scenario.shortLabelRes())
                        }
                        val dotColor = if (scenario == StudyScenario.MIXED) {
                            null
                        } else {
                            scenarioColorTokensFor(scenario.displayName).accent
                        }
                        DeckCompactFilterPill(
                            label = chipLabel,
                            selected = isSelected,
                            isDarkSurface = isDarkSurface,
                            leadingDotColor = dotColor,
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onSelectScenarioFilter(scenario)
                            },
                            modifier = Modifier.testTag("deck_scenario_filter_${scenario.name.lowercase()}"),
                        )
                    }
                }
            }

            val queryTrimmed = uiState.deckSearchQuery.trim()
            val hasActiveFilter = queryTrimmed.isNotEmpty() ||
                uiState.deckSourceFilter != DeckSourceFilter.ALL ||
                uiState.deckStatusFilter != DeckStudyStatusFilter.ALL ||
                uiState.deckScenarioFilter != StudyScenario.MIXED

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (queryTrimmed.isNotEmpty()) {
                        if (filteredEntries.isNotEmpty()) {
                            stringResource(R.string.deck_browser_match_hit, filteredEntries.size)
                        } else {
                            stringResource(R.string.deck_browser_match_miss)
                        }
                    } else {
                        stringResource(
                            R.string.deck_browser_showing_count,
                            filteredEntries.size,
                            uiState.deckTotalCount,
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (queryTrimmed.isNotEmpty() && filteredEntries.isNotEmpty()) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("deck_browser_match_text"),
                )

                AnimatedVisibility(
                    visible = hasActiveFilter,
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.88f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.88f),
                ) {
                    val resetInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onResetFilters()
                        },
                        interactionSource = resetInteraction,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .pressScale(resetInteraction, pressedScale = 0.94f)
                            .testTag("deck_reset_filters_inline_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_reset),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            val bodyState = when {
                uiState.isDeckCatalogLoading -> 0
                filteredEntries.isEmpty() -> 1
                else -> 2
            }

            AnimatedContent(
                targetState = bodyState,
                transitionSpec = { AppMotion.stateRevealTransform(reducedMotion = reducedMotion) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "deck_browser_body_transition",
            ) { stateIdx ->
                when (stateIdx) {
                    0 -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("deck_browser_empty_state"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryBooks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(44.dp),
                                )
                                Text(
                                    text = if (queryTrimmed.isNotEmpty()) {
                                        stringResource(R.string.deck_browser_empty_query_title, queryTrimmed)
                                    } else {
                                        stringResource(R.string.deck_browser_empty_filter_title)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (queryTrimmed.isNotEmpty()) {
                                        stringResource(R.string.deck_browser_empty_query_desc)
                                    } else {
                                        stringResource(R.string.deck_browser_empty_filter_desc)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                if (queryTrimmed.isNotEmpty()) {
                                    val aiInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            onJumpToAiPasteWithTerm(queryTrimmed)
                                        },
                                        interactionSource = aiInteraction,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .pressScale(aiInteraction, pressedScale = 0.96f)
                                            .testTag("deck_jump_to_ai_paste_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.deck_browser_ai_extract_query,
                                                queryTrimmed.take(16),
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (hasActiveFilter) {
                                    val clearInteraction = remember { MutableInteractionSource() }
                                    OutlinedButton(
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            onResetFilters()
                                        },
                                        interactionSource = clearInteraction,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = 0.85.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(
                                                alpha = if (isDarkSurface) 0.45f else 0.72f,
                                            ),
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .pressScale(clearInteraction, pressedScale = 0.96f)
                                            .testTag("deck_reset_filters_button"),
                                    ) {
                                        Text(stringResource(R.string.deck_browser_clear_all_filters))
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("deck_browser_list"),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = filteredEntries,
                                key = { it.normalizedKey },
                            ) { entry ->
                                DeckCatalogCardItem(
                                    entry = entry,
                                    showKana = uiState.showKana,
                                    isSpeaking = speakingText != null && speakingText == entry.card.targetTerm.trim(),
                                    onClick = { onOpenEntryPreview(entry.normalizedKey) },
                                    onSpeak = { onSpeakJapanese(entry.card.targetTerm) },
                                    onQuickAddToToday = {
                                        onAddEntryToToday(entry.normalizedKey, false)
                                    },
                                    onToggleFavorite = {
                                        entry.learnedCardId?.let(onToggleFavorite)
                                    },
                                    onRequestRemoveUnlearned = {
                                        onRequestRemoveUnlearned(entry)
                                    },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(200, easing = AppMotion.EmphasizedDecelerate),
                                        placementSpec = AppMotion.listPlacementSpring,
                                        fadeOutSpec = tween(150, easing = AppMotion.EmphasizedAccelerate),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 词库页紧凑和纸筛选轻胶囊（对齐历史复习页筛选语言，外层保证舒适点击热区、内层 30dp 视觉轻盈）。
 */
@Composable
private fun DeckCompactFilterPill(
    label: String,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkSurface) 0.78f else 0.88f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "deck_pill_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.30f else 0.45f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "deck_pill_border",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "deck_pill_text",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = bgColor,
            border = BorderStroke(0.65.dp, borderColor),
            modifier = Modifier.height(30.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (leadingDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .clip(CircleShape)
                            .background(leadingDotColor),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

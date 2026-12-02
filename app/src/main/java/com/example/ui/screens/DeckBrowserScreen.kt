package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.TopicAudioPrecacheBottomSheet
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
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
    onRefreshTopicAudioCoverage: () -> Unit = {},
    onStartTopicPackAudioPrecache: (String) -> Unit = {},
    onCancelTopicPackAudioPrecache: () -> Unit = {},
    onEditCard: ((StudyCard) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val previewEntry = uiState.previewingDeckEntry
    val reducedMotion = LocalReducedMotion.current
    var pendingRemoveEntry by remember { mutableStateOf<DeckCatalogEntry?>(null) }
    var isAudioPrecacheSheetOpen by rememberSaveable { mutableStateOf(false) }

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
                    onOpenTopicAudioPrecache = {
                        onRefreshTopicAudioCoverage()
                        isAudioPrecacheSheetOpen = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }

    if (isAudioPrecacheSheetOpen) {
        TopicAudioPrecacheBottomSheet(
            packs = uiState.topicAudioPacks,
            isLoadingPacks = uiState.isLoadingTopicAudioPacks,
            activeProgress = uiState.audioPackPrecache,
            geminiVoice = uiState.geminiTtsVoice,
            isOnline = uiState.isOnline,
            isApiConfigured = uiState.apiKey.isNotBlank(),
            onRefreshCoverage = onRefreshTopicAudioCoverage,
            onStartPrecachePack = onStartTopicPackAudioPrecache,
            onCancelPrecache = onCancelTopicPackAudioPrecache,
            onDismiss = { isAudioPrecacheSheetOpen = false },
        )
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
    onOpenTopicAudioPrecache: () -> Unit,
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

            val glowColor = MaterialTheme.colorScheme.primary
            val arcColor = MaterialTheme.colorScheme.outlineVariant
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.36f else 0.52f,
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deck_browser_overview_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        glowColor.copy(alpha = if (isDarkSurface) 0.14f else 0.08f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.92f, size.height * 0.15f),
                                    radius = size.width * 0.65f,
                                ),
                            )
                            drawCircle(
                                color = arcColor.copy(alpha = if (isDarkSurface) 0.12f else 0.22f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.94f, size.height * 0.08f),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            Text(
                                text = stringResource(R.string.deck_browser_coverage_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val pct = (learnedRatio * 100f).toInt()
                            Text(
                                text = "$pct% (${uiState.deckLearnedCount}/${uiState.deckTotalCount})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        val precacheInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onOpenTopicAudioPrecache()
                            },
                            interactionSource = precacheInteraction,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isDarkSurface) 0.55f else 0.72f,
                            ),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .pressScale(precacheInteraction, pressedScale = 0.95f)
                                .testTag("deck_audio_precache_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.deck_audio_precache_cta),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    MasteryProgressHairline(
                        progress = learnedRatio,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        fillColor = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = uiState.deckSearchQuery,
                onValueChange = onSearchQueryChange,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = stringResource(R.string.deck_browser_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = uiState.deckSearchQuery.isNotEmpty(),
                        enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                    ) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("deck_browser_clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                        alpha = if (isDarkSurface) 0.58f else 0.72f,
                    ),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.52f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.30f else 0.38f,
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deck_browser_search_input"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            val stationeryChipColors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(
                    alpha = if (isDarkSurface) 0.78f else 0.88f,
                ),
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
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
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSelectSourceFilter(source)
                        },
                        label = {
                            Text(
                                text = "${stringResource(source.labelRes())} ($count)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = stationeryChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
                                alpha = if (isDarkSurface) 0.30f else 0.42f,
                            ),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            borderWidth = 0.65.dp,
                            selectedBorderWidth = 0.65.dp,
                        ),
                        modifier = Modifier.testTag("deck_source_filter_${source.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckStudyStatusFilter.entries.forEach { status ->
                    val isSelected = uiState.deckStatusFilter == status
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSelectStatusFilter(status)
                        },
                        label = {
                            Text(
                                text = stringResource(status.labelRes()),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = stationeryChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
                                alpha = if (isDarkSurface) 0.30f else 0.42f,
                            ),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            borderWidth = 0.65.dp,
                            selectedBorderWidth = 0.65.dp,
                        ),
                        modifier = Modifier.testTag("deck_status_filter_${status.name.lowercase()}"),
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                StudyScenario.entries.forEach { scenario ->
                    val isSelected = uiState.deckScenarioFilter == scenario
                    val chipLabel = if (scenario == StudyScenario.MIXED) {
                        stringResource(R.string.deck_browser_all_scenarios)
                    } else {
                        stringResource(scenario.shortLabelRes())
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSelectScenarioFilter(scenario)
                        },
                        label = {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = stationeryChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
                                alpha = if (isDarkSurface) 0.30f else 0.42f,
                            ),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            borderWidth = 0.65.dp,
                            selectedBorderWidth = 0.65.dp,
                        ),
                        modifier = Modifier.testTag("deck_scenario_filter_${scenario.name.lowercase()}"),
                    )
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
                    .padding(vertical = 6.dp),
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

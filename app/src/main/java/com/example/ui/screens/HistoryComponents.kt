package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.labelRes
import com.example.data.shortLabelRes
import com.example.model.HistoryFilter
import com.example.model.StudyCard
import com.example.model.StudyScenario
import com.example.ui.components.AnimatedFavoriteStarIcon
import com.example.ui.components.KanaTogglePill
import com.example.ui.components.StationeryAudioWave
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.pressScale
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor
import com.example.viewmodel.HistorySrsBadgeInfo
import com.example.viewmodel.HistorySrsStatusType

/**
 * 历史复习页顶部紧凑工具栏：
 * 将原先 56dp 方框搜索、独立假名行与统计行的「搜全库」收拢为一条 42dp 轻盈胶囊工具栏。
 */
@Composable
internal fun HistoryCompactToolbar(
    searchQuery: String,
    showKana: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleGlobalKana: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isSearchFocused by remember { mutableStateOf(false) }
    val outlineColor by animateColorAsState(
        targetValue = if (isSearchFocused) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.72f else 0.65f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.48f else 0.65f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_search_border",
    )
    val searchIconTint by animateColorAsState(
        targetValue = if (isSearchFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_search_icon_tint",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 紧凑搜索胶囊（保留 history_search_input & clear_search_button testTag）
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (isSearchFocused) 1.15.dp else 0.9.dp, outlineColor),
            modifier = Modifier
                .weight(1f)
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
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.history_search_hint),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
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
                            .testTag("history_search_input"),
                    )
                }

                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(tween(AppMotion.DURATION_FAST)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f),
                ) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .size(34.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("clear_search_button"),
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

        KanaTogglePill(
            showKana = showKana,
            onToggle = onToggleGlobalKana,
        )

        // 全量词库直达轻胶囊
        val deckButtonInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = {
                StationeryHaptics.lightTap(view)
                onOpenDeckBrowser()
            },
            interactionSource = deckButtonInteraction,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(
                alpha = if (isDarkSurface) 0.72f else 0.78f,
            ),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(
                width = 0.7.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            ),
            modifier = Modifier
                .height(34.dp)
                .minimumInteractiveComponentSize()
                .pressScale(deckButtonInteraction, pressedScale = 0.94f)
                .testTag("history_open_deck_browser_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.history_all_decks_pill),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 单排轻量状态/SRS 胶囊 + 右侧固定可折叠「场景」触发胶囊；
 * 展开时呈现带语义色圆点的四大 IT 职场场景胶囊，彻底告别两排雷同灰色方框 Chip。
 */
@Composable
internal fun HistoryFilterBar(
    selectedFilter: HistoryFilter,
    selectedScenario: StudyScenario,
    dueCount: Int,
    mistakeCount: Int,
    isScenarioDrawerExpanded: Boolean,
    onSelectFilter: (HistoryFilter) -> Unit,
    onToggleScenarioDrawer: () -> Unit,
    onSelectScenarioFilter: (StudyScenario) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val hasScenarioFilter = selectedScenario != StudyScenario.MIXED
    val activeScenarioColors = scenarioColorTokensFor(selectedScenario.displayName)
    val chevronRotation by animateFloatAsState(
        targetValue = if (isScenarioDrawerExpanded) 180f else 0f,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_scenario_chevron_rotation",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryFilter.entries.forEach { filter ->
                    val countBadge = when (filter) {
                        HistoryFilter.DUE -> dueCount.takeIf { it > 0 }
                        HistoryFilter.MISTAKES -> mistakeCount.takeIf { it > 0 }
                        else -> null
                    }
                    HistoryStatusPill(
                        filter = filter,
                        countBadge = countBadge,
                        selected = selectedFilter == filter,
                        isDarkSurface = isDarkSurface,
                        onClick = { onSelectFilter(filter) },
                    )
                }
            }

            // 右侧固定场景折叠胶囊（选中场景时直接显示场景色圆点与短名）
            val drawerBg by animateColorAsState(
                targetValue = when {
                    hasScenarioFilter -> activeScenarioColors.container
                    isScenarioDrawerExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (isDarkSurface) 0.72f else 0.80f,
                    )
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "history_scenario_drawer_bg",
            )
            val drawerContent by animateColorAsState(
                targetValue = when {
                    hasScenarioFilter -> activeScenarioColors.content
                    isScenarioDrawerExpanded -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "history_scenario_drawer_fg",
            )
            val drawerBorderColor by animateColorAsState(
                targetValue = when {
                    hasScenarioFilter -> activeScenarioColors.accent.copy(alpha = 0.38f)
                    isScenarioDrawerExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.40f else 0.55f)
                },
                animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                label = "history_scenario_drawer_border",
            )
            val drawerView = LocalView.current
            val drawerInteraction = remember { MutableInteractionSource() }

            Surface(
                onClick = {
                    StationeryHaptics.lightTap(drawerView)
                    onToggleScenarioDrawer()
                },
                interactionSource = drawerInteraction,
                shape = RoundedCornerShape(10.dp),
                color = drawerBg,
                contentColor = drawerContent,
                border = BorderStroke(0.8.dp, drawerBorderColor),
                modifier = Modifier
                    .height(32.dp)
                    .minimumInteractiveComponentSize()
                    .pressScale(drawerInteraction, pressedScale = 0.94f)
                    .testTag("history_scenario_drawer_toggle"),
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
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = if (hasScenarioFilter) {
                            stringResource(selectedScenario.shortLabelRes())
                        } else {
                            stringResource(R.string.history_scenario_pill)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (hasScenarioFilter || isScenarioDrawerExpanded) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Medium
                            },
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(
                            if (isScenarioDrawerExpanded) {
                                R.string.cd_collapse_scenario_filter
                            } else {
                                R.string.cd_expand_scenario_filter
                            },
                        ),
                        modifier = Modifier
                            .size(15.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
        }

        // 可折叠的四大职场场景语义色圆点筛选行
        AnimatedVisibility(
            visible = isScenarioDrawerExpanded,
            enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(130, easing = AppMotion.EmphasizedAccelerate)) +
                shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudyScenario.entries.forEach { scenario ->
                    HistoryScenarioDotPill(
                        scenario = scenario,
                        selected = selectedScenario == scenario,
                        isDarkSurface = isDarkSurface,
                        onClick = { onSelectScenarioFilter(scenario) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryStatusPill(
    filter: HistoryFilter,
    countBadge: Int?,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
) {
    val activeBg = when (filter) {
        HistoryFilter.DUE -> MaterialTheme.colorScheme.tertiaryContainer
        HistoryFilter.MISTAKES -> MaterialTheme.colorScheme.errorContainer
        HistoryFilter.MASTERED -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val activeFg = when (filter) {
        HistoryFilter.DUE -> MaterialTheme.colorScheme.onTertiaryContainer
        HistoryFilter.MISTAKES -> MaterialTheme.colorScheme.onErrorContainer
        HistoryFilter.MASTERED -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val activeBorder = when (filter) {
        HistoryFilter.DUE -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.36f)
        HistoryFilter.MISTAKES -> MaterialTheme.colorScheme.error.copy(alpha = 0.32f)
        HistoryFilter.MASTERED -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
    }

    val containerColor by animateColorAsState(
        targetValue = if (selected) activeBg else MaterialTheme.colorScheme.surface,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_status_pill_bg_${filter.name}",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_status_pill_fg_${filter.name}",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            activeBorder
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.40f else 0.56f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_status_pill_border_${filter.name}",
    )
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = Modifier
            .height(32.dp)
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.94f)
            .testTag("history_filter_${filter.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val shortLabel = when (filter) {
                HistoryFilter.DUE -> stringResource(R.string.history_filter_due_short)
                HistoryFilter.MISTAKES -> stringResource(R.string.history_filter_mistakes_short)
                else -> stringResource(filter.labelRes())
            }
            Text(
                text = shortLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                softWrap = false,
            )
            if (countBadge != null) {
                Text(
                    text = "$countBadge",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = when {
                        selected -> contentColor
                        filter == HistoryFilter.DUE -> MaterialTheme.colorScheme.tertiary
                        filter == HistoryFilter.MISTAKES -> MaterialTheme.colorScheme.error
                        else -> contentColor
                    },
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun HistoryScenarioDotPill(
    scenario: StudyScenario,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
) {
    val isAll = scenario == StudyScenario.MIXED
    val tokens = if (isAll) null else scenarioColorTokensFor(scenario.displayName)
    val containerColor by animateColorAsState(
        targetValue = when {
            selected && tokens != null -> tokens.container
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_scenario_bg_${scenario.name}",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && tokens != null -> tokens.content
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_scenario_fg_${scenario.name}",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && tokens != null -> tokens.accent.copy(alpha = 0.36f)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.35f else 0.48f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "history_scenario_border_${scenario.name}",
    )
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .height(30.dp)
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.94f)
            .testTag("history_scenario_filter_${scenario.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (tokens != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                )
            }
            Text(
                text = if (isAll) {
                    stringResource(R.string.history_filter_all_scenarios)
                } else {
                    stringResource(scenario.shortLabelRes())
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 可随列表滚走的微光档案概览卡（融合 SRS 到期复习入口与全库档案统计，对齐 Tokyo Tech Stationery × HyperOS 4 风格）。
 */
@Composable
internal fun HistoryArchiveOverviewCard(
    totalCount: Int,
    masteredCount: Int,
    pendingCount: Int,
    dueCount: Int,
    mistakeCount: Int,
    filteredCount: Int,
    hasActiveFilter: Boolean,
    onStartDueReview: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val hasDue = dueCount > 0
    val accentColor = if (hasDue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val accentContainer = if (hasDue) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = surfaceColor,
        tonalElevation = 1.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 1.dp,
        border = BorderStroke(
            width = 0.9.dp,
            color = if (hasDue) {
                accentColor.copy(alpha = if (isDarkSurface) 0.34f else 0.28f)
            } else {
                outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.58f)
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_due_review_banner"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val glowCenter = Offset(size.width * 0.90f, -size.height * 0.12f)
                    val glowRadius = (size.width * 0.62f).coerceAtLeast(150f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (isDarkSurface) 0.16f else 0.09f),
                                accentContainer.copy(alpha = if (isDarkSurface) 0.08f else 0.26f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = glowRadius,
                        ),
                    )
                    val arcCenter = Offset(size.width * 0.95f, -size.height * 0.06f)
                    val strokeColor = accentColor.copy(alpha = if (isDarkSurface) 0.14f else 0.09f)
                    drawCircle(
                        color = strokeColor,
                        radius = size.height * 0.80f,
                        center = arcCenter,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                    drawCircle(
                        color = strokeColor.copy(alpha = strokeColor.alpha * 0.55f),
                        radius = size.height * 1.18f,
                        center = arcCenter,
                        style = Stroke(width = 0.65.dp.toPx()),
                    )
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentContainer.copy(alpha = if (isDarkSurface) 0.80f else 0.90f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (hasDue) Icons.Rounded.Schedule else Icons.Rounded.History,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = if (hasDue) {
                            stringResource(R.string.history_archive_due_title, dueCount)
                        } else {
                            stringResource(R.string.history_archive_default_title)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            hasDue && mistakeCount > 0 ->
                                stringResource(R.string.history_archive_due_mistakes_sub, mistakeCount)
                            hasDue ->
                                stringResource(R.string.history_archive_due_sub)
                            else ->
                                stringResource(R.string.history_archive_idle_sub, mistakeCount, pendingCount)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (hasDue) {
                    val dueBtnView = LocalView.current
                    val dueBtnInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = {
                            StationeryHaptics.lightTap(dueBtnView)
                            onStartDueReview()
                        },
                        interactionSource = dueBtnInteraction,
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .minimumInteractiveComponentSize()
                            .pressScale(dueBtnInteraction, pressedScale = 0.94f)
                            .testTag("start_due_review_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = stringResource(R.string.action_start_review),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // 底部等宽统计行 + 条件重置筛选入口
            val baseSummary = stringResource(
                R.string.history_stats_fmt,
                totalCount,
                masteredCount,
                pendingCount,
            )
            val matchedSuffix = if (hasActiveFilter) {
                stringResource(R.string.stats_matched_suffix, filteredCount)
            } else {
                ""
            }
            val statsSummary = baseSummary + matchedSuffix
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = statsSummary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        letterSpacing = 0.1.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("history_stats_text"),
                )

                if (hasActiveFilter) {
                    val resetView = LocalView.current
                    val resetInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            StationeryHaptics.lightTap(resetView)
                            onResetFilters()
                        },
                        interactionSource = resetInteraction,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .pressScale(resetInteraction, pressedScale = 0.94f)
                            .testTag("history_inline_reset_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_reset),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 吸顶日期分组小标题：使用不透明背景底色承接上方滑动卡片，杜绝半透明重叠残影。
 */
@Composable
internal fun HistoryDateSectionHeader(
    dateKey: String,
    displayLabel: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 6.dp, bottom = 5.dp)
            .testTag("history_date_header_$dateKey"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(0.7.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        )

        Text(
            text = stringResource(R.string.history_group_count, count),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 重构后的极细描边文具词卡：
 * - 日期上移至分组头，顶栏彻底告别截断与拥挤；
 * - 右上角仅保留高频正向操作「朗读」「星标」，将破坏性「删除」收进紧凑「更多（⋮）」菜单；
 * - 内置个人项目备注单行浅底预览与 SRS 复习倒计时足标。
 */
@Composable
internal fun HistoryCardItem(
    card: StudyCard,
    showKana: Boolean,
    isDueForReview: Boolean,
    srsInfo: HistorySrsBadgeInfo,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scenarioColors = scenarioColorTokensFor(card.category)
    val favoriteColors = favoriteColorTokens()
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isMoreMenuExpanded by remember(card.id) { mutableStateOf(false) }
    val cardInteractionSource = remember { MutableInteractionSource() }

    // 卡片进入视口时的轻微上浮位移 + 柔和渐显动画（纯 graphicsLayer 合成，自动尊重系统减弱动效）
    val enterProgress = remember(card.id) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(card.id, reducedMotion) {
        if (reducedMotion) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 220,
                    easing = AppMotion.EmphasizedDecelerate,
                ),
            )
        }
    }

    val triggerFavoriteToggle: () -> Unit = {
        if (!card.isFavorite) {
            StationeryHaptics.confirm(view)
        } else {
            StationeryHaptics.lightTap(view)
        }
        onToggleFavorite()
    }

    val cardBorderColor = if (isDueForReview) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = if (isDarkSurface) 0.35f else 0.28f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.42f else 0.62f)
    }

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClick()
        },
        interactionSource = cardInteractionSource,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.85.dp, cardBorderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(cardInteractionSource, pressedScale = 0.985f)
            .graphicsLayer {
                if (!reducedMotion) {
                    val p = enterProgress.value
                    alpha = 0.25f + 0.75f * p
                    translationY = (1f - p) * 10.dp.toPx()
                    val scale = 0.988f + 0.012f * p
                    scaleX = scale
                    scaleY = scale
                }
            }
            .testTag("history_item_${card.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 11.dp, end = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 顶栏：场景语义圆点胶囊 + 状态微标 | 右侧仅留朗读 + 星标 + 更多菜单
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
                        shape = RoundedCornerShape(7.dp),
                        color = scenarioColors.container,
                        contentColor = scenarioColors.content,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.5.dp)
                                    .clip(CircleShape)
                                    .background(scenarioColors.accent),
                            )
                            Text(
                                text = card.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (isDueForReview) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_due),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else if (card.isMastered) {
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

                    if (card.wrongCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.badge_wrong_compact, card.wrongCount),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                // 瘦身后的右侧操作区（朗读 + 星标 + 更多菜单）
                val stopSpeakingCd = stringResource(R.string.cd_stop_speaking)
                val speakTermCd = stringResource(R.string.cd_speak_term)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    IconButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onSpeak()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("speak_history_item_${card.id}"),
                    ) {
                        AnimatedContent(
                            targetState = isSpeaking,
                            transitionSpec = {
                                fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                            },
                            label = "history_speak_icon_${card.id}",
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
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = triggerFavoriteToggle,
                        modifier = Modifier
                            .size(38.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("favorite_history_item_${card.id}"),
                    ) {
                        AnimatedFavoriteStarIcon(
                            itemKey = card.id,
                            isFavorite = card.isFavorite,
                            activeTint = favoriteColors.accent,
                            inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                            contentDescription = stringResource(
                                if (card.isFavorite) R.string.cd_remove_favorite else R.string.cd_add_favorite,
                            ),
                            iconSize = 19.dp,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { isMoreMenuExpanded = true },
                            modifier = Modifier
                                .size(36.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("more_history_item_${card.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = isMoreMenuExpanded,
                            onDismissRequest = { isMoreMenuExpanded = false },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.history_menu_open_review)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    isMoreMenuExpanded = false
                                    onClick()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (card.isFavorite) {
                                                R.string.history_menu_remove_favorite
                                            } else {
                                                R.string.history_menu_add_favorite
                                            },
                                        ),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (card.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = null,
                                        tint = if (card.isFavorite) favoriteColors.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    isMoreMenuExpanded = false
                                    triggerFavoriteToggle()
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 2.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.history_menu_delete_card),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_card),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    isMoreMenuExpanded = false
                                    onDelete()
                                },
                                modifier = Modifier.testTag("delete_history_item_${card.id}"),
                            )
                        }
                    }
                }
            }

            // 正文核心信息：词条 + 假名 + 释义
            Column(
                modifier = Modifier.padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = card.targetTerm,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            // 个人项目备注单行浅底预览（有备注时清晰可见）
            if (card.personalNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 0.6.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.20f else 0.14f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp)
                        .testTag("history_note_preview_${card.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.cd_personal_note),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = card.personalNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // SRS 排期足标（安静的等宽微字，呈现下次复习倒计时 / 到期天数）
            val srsTint = when (srsInfo.type) {
                HistorySrsStatusType.DUE -> MaterialTheme.colorScheme.tertiary
                HistorySrsStatusType.SCHEDULED -> MaterialTheme.colorScheme.secondary
                HistorySrsStatusType.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            }
            Row(
                modifier = Modifier
                    .padding(top = 1.dp, end = 6.dp)
                    .testTag("history_srs_footer_${card.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = srsTint,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = srsInfo.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                    ),
                    color = srsTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

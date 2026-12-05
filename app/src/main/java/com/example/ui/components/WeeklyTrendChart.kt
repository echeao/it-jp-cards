package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.annotation.StringRes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.model.DailyLearningStat
import com.example.model.LearningInsightsSnapshot
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MonoCounterStyle
import java.util.Locale

private enum class TrendSheetTab(@StringRes val labelRes: Int) {
    TREND(R.string.weekly_tab_trend),
    INSIGHTS(R.string.weekly_tab_insights),
}

@Composable
fun WeeklyTrendChip(
    weeklyMasteredCount: Int,
    weeklyStreakDays: Int,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.snappySpring(),
        label = "trend_chip_chevron",
    )
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val containerColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkSurface) 0.55f else 0.72f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "trend_chip_container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "trend_chip_content",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.28f else 0.34f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "trend_chip_border",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onToggleExpanded()
                },
            )
            .testTag("weekly_trend_toggle_header"),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(width = 0.6.dp, color = borderColor),
            // 统一顶部工具栏可视高度为 32.dp，与盲听/小结/抽卡胶囊严格齐平
            modifier = Modifier.height(32.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = if (weeklyStreakDays > 0) {
                        Icons.Rounded.LocalFireDepartment
                    } else {
                        Icons.Rounded.TrendingUp
                    },
                    contentDescription = null,
                    tint = if (weeklyStreakDays > 0) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (weeklyStreakDays > 0) {
                        stringResource(R.string.weekly_chip_streak, weeklyStreakDays, weeklyMasteredCount)
                    } else {
                        stringResource(R.string.weekly_chip_count, weeklyMasteredCount)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("weekly_mastered_badge"),
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(
                        if (isExpanded) R.string.cd_close_weekly_trend else R.string.cd_open_weekly_trend,
                    ),
                    modifier = Modifier
                        .size(14.dp)
                        .rotate(chevronRotation),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyTrendBottomSheet(
    stats: List<DailyLearningStat>,
    weeklyMasteredCount: Int,
    weeklyStreakDays: Int,
    insights: LearningInsightsSnapshot = LearningInsightsSnapshot(),
    onOpenMistakeCard: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    if (stats.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScrollState = rememberScrollState()
    var activeTab by rememberSaveable { mutableStateOf(TrendSheetTab.TREND) }
    var selectedDayIndex by remember { mutableIntStateOf(-1) }
    val inspectedDay = stats.getOrNull(selectedDayIndex)

    LaunchedEffect(activeTab) {
        sheetScrollState.scrollTo(0)
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val maxMastered = remember(stats) {
        stats.maxOfOrNull { it.masteredCount }?.coerceAtLeast(1) ?: 1
    }
    val dailyAverage = remember(weeklyMasteredCount, stats.size) {
        val avg = if (stats.isEmpty()) 0f else weeklyMasteredCount.toFloat() / stats.size.toFloat()
        String.format(Locale.US, "%.1f", avg)
    }

    val animatedTrendHeights = stats.mapIndexed { idx, day ->
        val target = if (day.masteredCount == 0) 0f else day.masteredCount.toFloat() / maxMastered.toFloat()
        animateFloatAsState(
            targetValue = target,
            animationSpec = if (reducedMotion) {
                tween(durationMillis = AppMotion.DURATION_INSTANT)
            } else {
                tween(durationMillis = 420, delayMillis = idx * 25, easing = FastOutSlowInEasing)
            },
            label = "sheet_trend_height_$idx",
        ).value
    }

    val animatedDotRadiiDp = stats.mapIndexed { idx, day ->
        val isHighlighted = idx == selectedDayIndex || day.isToday
        val targetDp = when {
            idx == selectedDayIndex -> 4.6f
            isHighlighted -> 4.0f
            else -> 2.8f
        }
        animateFloatAsState(
            targetValue = targetDp,
            animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.snappySpring(),
            label = "sheet_dot_radius_$idx",
        ).value
    }

    val badgeContainerColor by animateColorAsState(
        targetValue = if (inspectedDay != null) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "trend_inspected_badge_bg",
    )
    val badgeContentColor by animateColorAsState(
        targetValue = if (inspectedDay != null) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "trend_inspected_badge_content",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SettingsSheetContainer(
            title = stringResource(R.string.weekly_sheet_title),
            scrollState = sheetScrollState,
            trailingAction = {
                if (activeTab == TrendSheetTab.TREND) {
                    val badgeText = if (inspectedDay != null) {
                        "${inspectedDay.shortDate} · ${inspectedDay.masteredCount}/${inspectedDay.totalCount}"
                    } else {
                        stringResource(R.string.weekly_sheet_tap_hint)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeContainerColor,
                        contentColor = badgeContentColor,
                    ) {
                        AnimatedContent(
                            targetState = badgeText,
                            transitionSpec = {
                                fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                                    fadeOut(tween(90, easing = AppMotion.EmphasizedAccelerate))
                            },
                            label = "weekly_inspected_badge_text",
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .testTag("weekly_trend_inspected_label"),
                            )
                        }
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StationerySegmentedControl(
                    options = TrendSheetTab.entries,
                    selectedOption = activeTab,
                    labelFor = { context.getString(it.labelRes) },
                    tagFor = { "trend_sheet_tab_${it.name.lowercase()}" },
                    onSelect = { activeTab = it },
                    modifier = Modifier.testTag("trend_sheet_tab_segmented"),
                )

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        AppMotion.hierarchicalTransform(
                            isForward = targetState.ordinal >= initialState.ordinal,
                            reducedMotion = reducedMotion,
                        )
                    },
                    modifier = Modifier.clipToBounds(),
                    label = "trend_sheet_tab_content",
                ) { tab ->
                    when (tab) {
                        TrendSheetTab.TREND -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weekly_trend_chart"),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                // 3-column calm stationery summary metrics
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrendMetricCell(
                            value = stringResource(R.string.unit_days, weeklyStreakDays),
                            label = stringResource(R.string.weekly_metric_streak),
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                        TrendMetricCell(
                            value = stringResource(R.string.unit_cards, weeklyMasteredCount),
                            label = stringResource(R.string.weekly_metric_mastered),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TrendMetricCell(
                            value = dailyAverage,
                            label = stringResource(R.string.weekly_metric_daily_avg),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Smooth sparkline curve + 7-day mastery rings
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val trendChartCd = stringResource(R.string.cd_weekly_trend_chart, weeklyMasteredCount)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .semantics {
                                    contentDescription = trendChartCd
                                },
                        ) {
                            val count = stats.size
                            if (count < 2) return@Canvas

                            val topPad = 8.dp.toPx()
                            val bottomPad = 6.dp.toPx()
                            val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                            val slotWidth = size.width / count.toFloat()

                            drawLine(
                                color = gridLineColor,
                                start = Offset(0f, size.height - bottomPad),
                                end = Offset(size.width, size.height - bottomPad),
                                strokeWidth = 1.dp.toPx(),
                            )
                            drawLine(
                                color = gridLineColor.copy(alpha = 0.28f),
                                start = Offset(0f, topPad + usableHeight * 0.5f),
                                end = Offset(size.width, topPad + usableHeight * 0.5f),
                                strokeWidth = 1.dp.toPx(),
                            )

                            val points = animatedTrendHeights.mapIndexed { idx, ratio ->
                                val x = slotWidth * idx + slotWidth * 0.5f
                                val y = size.height - bottomPad - (ratio * usableHeight)
                                Offset(x, y)
                            }
                            if (points.size < 2) return@Canvas

                            val linePath = Path().apply {
                                moveTo(points.first().x, points.first().y)
                                for (i in 0 until points.lastIndex) {
                                    val p0 = points[i]
                                    val p1 = points[i + 1]
                                    val midX = (p0.x + p1.x) / 2f
                                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                }
                            }

                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(points.last().x, size.height - bottomPad)
                                lineTo(points.first().x, size.height - bottomPad)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        secondaryColor.copy(alpha = 0.24f),
                                        secondaryColor.copy(alpha = 0.02f),
                                    ),
                                    startY = topPad,
                                    endY = size.height - bottomPad,
                                ),
                            )

                            drawPath(
                                path = linePath,
                                color = secondaryColor,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                            )

                            points.forEachIndexed { idx, point ->
                                val dayStat = stats.getOrNull(idx) ?: return@forEachIndexed
                                val isHighlighted = idx == selectedDayIndex || dayStat.isToday
                                val hasMastered = dayStat.masteredCount > 0
                                val dotRadius = animatedDotRadiiDp.getOrElse(idx) { 2.8f }.dp.toPx()
                                drawCircle(
                                    color = when {
                                        isHighlighted -> primaryColor
                                        hasMastered -> secondaryColor
                                        else -> trackColor
                                    },
                                    radius = dotRadius,
                                    center = point,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            stats.forEachIndexed { index, day ->
                                DayMasteryRingItem(
                                    day = day,
                                    isSelected = index == selectedDayIndex,
                                    onClick = {
                                        selectedDayIndex = if (selectedDayIndex == index) -1 else index
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("weekly_day_ring_$index"),
                                )
                            }
                        }
                    }
                }
                            }
                        }

                        TrendSheetTab.INSIGHTS -> {
                            LearningInsightsSection(
                                insights = insights,
                                onOpenMistakeCard = onOpenMistakeCard,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendMetricCell(
    value: String,
    label: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoCounterStyle.fontFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            color = accentColor,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DayMasteryRingItem(
    day: DailyLearningStat,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }

    val animatedSweep by animateFloatAsState(
        targetValue = day.masteryRatio * 360f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = AppMotion.DURATION_INSTANT)
        } else {
            tween(durationMillis = 500, easing = FastOutSlowInEasing)
        },
        label = "ring_sweep_${day.dateKey}",
    )

    val ringScale by animateFloatAsState(
        targetValue = if (isSelected && !reducedMotion) 1.08f else 1f,
        animationSpec = AppMotion.snappySpring(),
        label = "ring_select_scale_${day.dateKey}",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progressColor = if (day.isToday) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val selectedBg by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "ring_selected_bg_${day.dateKey}",
    )

    val dayStatCd = stringResource(
        R.string.cd_weekly_day_stat,
        day.shortDate,
        day.masteredCount,
        day.totalCount,
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .heightIn(min = 52.dp)
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .background(selectedBg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onClick()
                },
            )
            .padding(vertical = 5.dp)
            .semantics {
                contentDescription = dayStatCd
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 3.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                if (animatedSweep > 0.5f) {
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }

            Text(
                text = if (day.masteredCount > 0) "${day.masteredCount}" else "·",
                style = MonoCounterStyle.copy(
                    fontSize = if (day.masteredCount > 9) {
                        MaterialTheme.typography.labelSmall.fontSize
                    } else {
                        MonoCounterStyle.fontSize
                    },
                ),
                color = when {
                    day.masteredCount > 0 && day.isToday -> MaterialTheme.colorScheme.primary
                    day.masteredCount > 0 -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.outline
                },
            )
        }

        Text(
            text = day.weekdayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (day.isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (day.isToday || isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

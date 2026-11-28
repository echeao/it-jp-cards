package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyLearningStat
import com.example.ui.theme.MonoCounterStyle

@Composable
fun WeeklyTrendChip(
    weeklyMasteredCount: Int,
    weeklyStreakDays: Int,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "trend_chip_chevron",
    )

    Surface(
        onClick = onToggleExpanded,
        shape = RoundedCornerShape(10.dp),
        color = if (isExpanded) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isExpanded) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier.testTag("weekly_trend_toggle_header"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                    "${weeklyStreakDays}天·周${weeklyMasteredCount}"
                } else {
                    "周${weeklyMasteredCount}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("weekly_mastered_badge"),
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) "收起七日趋势图" else "展开七日趋势图",
                modifier = Modifier
                    .size(14.dp)
                    .rotate(chevronRotation),
            )
        }
    }
}

@Composable
fun WeeklyTrendExpandedPanel(
    stats: List<DailyLearningStat>,
    weeklyMasteredCount: Int,
    weeklyStreakDays: Int,
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    if (stats.isEmpty()) return

    var selectedDayIndex by remember { mutableIntStateOf(-1) }
    val inspectedDay = if (isExpanded) stats.getOrNull(selectedDayIndex) else null

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val maxMastered = remember(stats) {
        stats.maxOfOrNull { it.masteredCount }?.coerceAtLeast(1) ?: 1
    }

    val animatedTrendHeights = stats.mapIndexed { idx, day ->
        val target = if (day.masteredCount == 0) 0f else day.masteredCount.toFloat() / maxMastered.toFloat()
        animateFloatAsState(
            targetValue = if (isExpanded) target else 0f,
            animationSpec = tween(durationMillis = 420, delayMillis = idx * 25, easing = FastOutSlowInEasing),
            label = "expanded_trend_height_$idx",
        ).value
    }

    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(tween(200)) + expandVertically(tween(240)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(220)),
        modifier = modifier,
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .testTag("weekly_trend_chart"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "近七日学习趋势",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    val rightBadgeText = if (inspectedDay != null) {
                        "${inspectedDay.shortDate} · 掌握 ${inspectedDay.masteredCount}/${inspectedDay.totalCount}"
                    } else if (weeklyStreakDays > 0) {
                        "连续 ${weeklyStreakDays} 天 · 周掌握 $weeklyMasteredCount 张"
                    } else {
                        "近 7 日共掌握 $weeklyMasteredCount 张"
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (inspectedDay != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (inspectedDay != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ) {
                        Text(
                            text = rightBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("weekly_trend_inspected_label"),
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .semantics {
                            contentDescription = "最近七日每日掌握卡片趋势曲线，近七日共掌握 $weeklyMasteredCount 张"
                        },
                ) {
                    val count = stats.size
                    if (count < 2) return@Canvas

                    val topPad = 6.dp.toPx()
                    val bottomPad = 5.dp.toPx()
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
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )

                    points.forEachIndexed { idx, point ->
                        val isHighlighted = idx == selectedDayIndex || stats[idx].isToday
                        val hasMastered = stats[idx].masteredCount > 0
                        val dotRadius = if (isHighlighted) 3.8.dp.toPx() else 2.6.dp.toPx()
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

@Composable
fun WeeklyTrendChart(
    stats: List<DailyLearningStat>,
    weeklyMasteredCount: Int,
    weeklyStreakDays: Int,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (stats.isEmpty()) return

    var selectedDayIndex by remember { mutableIntStateOf(-1) }
    val inspectedDay = if (isExpanded) stats.getOrNull(selectedDayIndex) else null
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "trend_chevron",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val maxMastered = remember(stats) {
        stats.maxOfOrNull { it.masteredCount }?.coerceAtLeast(1) ?: 1
    }

    val animatedTrendHeights = stats.mapIndexed { idx, day ->
        val target = if (day.masteredCount == 0) 0f else day.masteredCount.toFloat() / maxMastered.toFloat()
        animateFloatAsState(
            targetValue = if (isExpanded) target else 0f,
            animationSpec = tween(durationMillis = 420, delayMillis = idx * 25, easing = FastOutSlowInEasing),
            label = "trend_height_$idx",
        ).value
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_trend_chart"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Clickable Summary Capsule Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true),
                        onClick = onToggleExpanded,
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("weekly_trend_toggle_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "七日趋势",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    // Mini 7-day activity dots preview when collapsed
                    if (!isExpanded) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 4.dp),
                        ) {
                            stats.forEach { day ->
                                val dotColor = when {
                                    day.masteredCount > 0 && day.isToday -> primaryColor
                                    day.masteredCount > 0 -> secondaryColor
                                    else -> trackColor
                                }
                                Box(
                                    modifier = Modifier
                                        .size(if (day.isToday) 6.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (inspectedDay != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = "${inspectedDay.shortDate} · ${inspectedDay.masteredCount}/${inspectedDay.totalCount}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("weekly_trend_inspected_label"),
                            )
                        }
                    } else {
                        if (weeklyStreakDays > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "${weeklyStreakDays}天",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "周掌握 $weeklyMasteredCount",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("weekly_mastered_badge"),
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "收起七日趋势图" else "展开七日趋势图",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }
            }

            // Expandable Canvas Sparkline + 7 Daily Mastery Progress Rings
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(240)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(220)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .semantics {
                                contentDescription = "最近七日每日掌握卡片趋势曲线，近七日共掌握 $weeklyMasteredCount 张"
                            },
                    ) {
                        val count = stats.size
                        if (count < 2) return@Canvas

                        val topPad = 6.dp.toPx()
                        val bottomPad = 5.dp.toPx()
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
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        )

                        points.forEachIndexed { idx, point ->
                            val isHighlighted = idx == selectedDayIndex || stats[idx].isToday
                            val hasMastered = stats[idx].masteredCount > 0
                            val dotRadius = if (isHighlighted) 3.8.dp.toPx() else 2.6.dp.toPx()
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
}

@Composable
private fun DayMasteryRingItem(
    day: DailyLearningStat,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedSweep by animateFloatAsState(
        targetValue = day.masteryRatio * 360f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "ring_sweep_${day.dateKey}",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progressColor = if (day.isToday) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val selectedBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(selectedBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick,
            )
            .padding(vertical = 4.dp)
            .semantics {
                contentDescription = "${day.shortDate}，已掌握 ${day.masteredCount} 张，共 ${day.totalCount} 张"
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(30.dp),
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

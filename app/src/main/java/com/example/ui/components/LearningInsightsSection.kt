package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.shortLabelRes
import com.example.model.ForecastDueDayStat
import com.example.model.LearningInsightsSnapshot
import com.example.model.ScenarioMasteryStat
import com.example.model.StudyCard
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MonoCounterStyle
import com.example.ui.theme.scenarioColorTokensFor

/**
 * 学习洞察面板（Tokyo Tech Stationery 风格）：
 * 1. 累计词卡 / 总掌握率 / 活跃天数三列概览；
 * 2. 四大职场场景掌握进度分布；
 * 3. 未来 7 天 SRS 到期复习负荷预告；
 * 4. 高频易错词 Top 5（点击直达复习）。
 */
@Composable
fun LearningInsightsSection(
    insights: LearningInsightsSnapshot,
    onOpenMistakeCard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val masteryPercent = (insights.overallMasteryRatio * 100f).toInt().coerceIn(0, 100)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("learning_insights_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 累计概览三列指标条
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
                InsightsMetricCell(
                    value = stringResource(R.string.unit_cards, insights.totalLearnedCount),
                    label = stringResource(R.string.insights_metric_total_cards),
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                InsightsMetricCell(
                    value = "$masteryPercent%",
                    label = stringResource(R.string.insights_metric_mastery_rate),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                InsightsMetricCell(
                    value = stringResource(R.string.unit_days, insights.activeLearningDays),
                    label = stringResource(R.string.insights_metric_active_days),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. 四大职场场景掌握分布
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("insights_scenario_section"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InsightsBlockHeader(
                    icon = Icons.Rounded.AutoGraph,
                    title = stringResource(R.string.insights_scenario_title),
                )

                insights.scenarioStats.forEachIndexed { idx, stat ->
                    ScenarioMasteryRow(
                        stat = stat,
                        animationDelayMs = idx * 35,
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }

        // 3. 未来 7 天 SRS 到期负荷预告
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("insights_srs_forecast_section"),
        ) {
            val totalUpcomingDue = insights.upcomingSevenDaysTotalDue
            val maxDailyDue = remember(insights.upcomingSevenDaysDue) {
                insights.upcomingSevenDaysDue.maxOfOrNull { it.dueCount }?.coerceAtLeast(1) ?: 1
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InsightsBlockHeader(
                    icon = Icons.Rounded.CalendarMonth,
                    title = stringResource(R.string.insights_forecast_title),
                    trailingBadge = stringResource(R.string.insights_forecast_total_badge, totalUpcomingDue),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    insights.upcomingSevenDaysDue.forEachIndexed { idx, day ->
                        ForecastDayColumn(
                            day = day,
                            maxDailyDue = maxDailyDue,
                            animationDelayMs = idx * 25,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 4. 高频易错词 Top 5（点击直达复习）
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("insights_top_mistakes_section"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InsightsBlockHeader(
                    icon = Icons.Rounded.ErrorOutline,
                    title = stringResource(R.string.insights_mistakes_title),
                    iconTint = MaterialTheme.colorScheme.tertiary,
                )

                if (insights.topMistakeCards.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.insights_mistakes_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        insights.topMistakeCards.forEach { card ->
                            TopMistakeCardRow(
                                card = card,
                                onClick = { onOpenMistakeCard(card.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightsMetricCell(
    value: String,
    label: String,
    accentColor: Color,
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
private fun InsightsBlockHeader(
    icon: ImageVector,
    title: String,
    trailingBadge: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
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
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ScenarioMasteryRow(
    stat: ScenarioMasteryStat,
    animationDelayMs: Int,
    reducedMotion: Boolean,
) {
    val tokens = scenarioColorTokensFor(stat.scenario.displayName)
    val animatedRatio by animateFloatAsState(
        targetValue = stat.masteryRatio,
        animationSpec = if (reducedMotion) {
            tween(AppMotion.DURATION_INSTANT)
        } else {
            tween(durationMillis = 420, delayMillis = animationDelayMs, easing = FastOutSlowInEasing)
        },
        label = "scenario_mastery_${stat.scenario.name}",
    )

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                )
                Text(
                    text = stringResource(stat.scenario.shortLabelRes()),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stat.dueCount > 0) {
                    Text(
                        text = stringResource(R.string.insights_scenario_due_suffix, stat.dueCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "${stat.masteredCount}/${stat.totalCount}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            if (animatedRatio > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedRatio.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(tokens.accent),
                )
            }
        }
    }
}

@Composable
private fun ForecastDayColumn(
    day: ForecastDueDayStat,
    maxDailyDue: Int,
    animationDelayMs: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetFraction = if (day.dueCount <= 0) 0f else (day.dueCount.toFloat() / maxDailyDue.toFloat()).coerceIn(0.16f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (reducedMotion) {
            tween(AppMotion.DURATION_INSTANT)
        } else {
            tween(durationMillis = 380, delayMillis = animationDelayMs, easing = FastOutSlowInEasing)
        },
        label = "forecast_bar_${day.dateKey}",
    )

    val barColor = when {
        day.dueCount <= 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
        day.isToday -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (day.dueCount > 0) "${day.dueCount}" else "·",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (day.dueCount > 0) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                day.dueCount > 0 && day.isToday -> MaterialTheme.colorScheme.tertiary
                day.dueCount > 0 -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.outline
            },
            maxLines = 1,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .height(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (animatedFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(animatedFraction)
                        .clip(RoundedCornerShape(6.dp))
                        .background(barColor),
                )
            }
        }

        Text(
            text = day.weekdayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (day.isToday) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun TopMistakeCardRow(
    card: StudyCard,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.985f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onClick()
                },
            )
            .testTag("insights_mistake_item_${card.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.insights_mistake_count_badge, card.wrongCount),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = card.targetTerm,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = card.meaningCn,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.size(2.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

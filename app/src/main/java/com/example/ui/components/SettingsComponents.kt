package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.roundToInt

/**
 * Slim single-row stationery brand & live status header (~60dp) replacing the tall 3-column metrics banner.
 */
@Composable
fun SettingsOverviewHeader(
    totalCards: Int,
    masteredCards: Int,
    isOnline: Boolean,
    isApiConfigured: Boolean,
    modifier: Modifier = Modifier,
    onAiStatusClick: (() -> Unit)? = null,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_overview_header"),
        shape = RoundedCornerShape(20.dp),
        color = surfaceColor,
        tonalElevation = 0.5.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 0.5.dp,
        border = BorderStroke(
            width = 0.85.dp,
            color = outlineVariant.copy(alpha = if (isDarkSurface) 0.4f else 0.52f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val glowCenter = Offset(size.width * 0.92f, -size.height * 0.15f)
                    val glowRadius = (size.width * 0.52f).coerceAtLeast(140f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (isDarkSurface) 0.14f else 0.06f),
                                primaryContainer.copy(alpha = if (isDarkSurface) 0.06f else 0.18f),
                                Color.Transparent,
                            ),
                            center = glowCenter,
                            radius = glowRadius,
                        ),
                    )
                    val arcCenter = Offset(size.width * 0.96f, -size.height * 0.10f)
                    drawCircle(
                        color = primaryColor.copy(alpha = if (isDarkSurface) 0.11f else 0.07f),
                        radius = size.height * 1.15f,
                        center = arcCenter,
                        style = Stroke(width = 0.75.dp.toPx()),
                    )
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 0.65.dp,
                    color = if (isDarkSurface) {
                        primaryColor.copy(alpha = 0.28f)
                    } else {
                        outlineVariant.copy(alpha = 0.65f)
                    },
                ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_icon_hyperos4_pro),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.settings_header_stats, totalCards, masteredCards),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDotPill(
                    label = if (isApiConfigured) {
                        stringResource(R.string.settings_status_ai_ready)
                    } else {
                        stringResource(R.string.settings_status_no_key)
                    },
                    dotColor = if (isApiConfigured) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                    containerColor = if (isApiConfigured) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    },
                    contentColor = if (isApiConfigured) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    onClick = onAiStatusClick,
                )
                StatusDotPill(
                    label = if (isOnline) {
                        stringResource(R.string.settings_status_online)
                    } else {
                        stringResource(R.string.settings_status_offline)
                    },
                    dotColor = if (isOnline) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatusDotPill(
    label: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val animatedDotColor by animateColorAsState(
        targetValue = dotColor,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "status_pill_dot",
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "status_pill_container",
    )
    val animatedContentColor by animateColorAsState(
        targetValue = contentColor,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "status_pill_content",
    )
    val pillModifier = if (onClick != null) {
        Modifier
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onClick()
                },
            )
    } else {
        Modifier
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = animatedContainerColor,
        contentColor = animatedContentColor,
        border = BorderStroke(
            width = 0.6.dp,
            color = animatedDotColor.copy(alpha = 0.24f),
        ),
        modifier = pillModifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(animatedDotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.5.dp,
        shadowElevation = if (isDarkSurface) 0.dp else 0.5.dp,
        border = BorderStroke(
            width = 0.85.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isDarkSurface) 0.36f else 0.5f,
            ),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun SettingsInsetDivider(
    modifier: Modifier = Modifier,
    insetStart: Boolean = true,
) {
    HorizontalDivider(
        modifier = modifier.padding(
            start = if (insetStart) 56.dp else 16.dp,
            end = 16.dp,
        ),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f),
    )
}

@Composable
fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(30.dp),
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        border = BorderStroke(
            width = 0.5.dp,
            color = tint.copy(alpha = 0.14f),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Ultra-clean Value-Echo row: restrained monochrome icon + concise title + right-aligned current value + optional trailing action/chevron.
 */
@Composable
fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    isMonoValue: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueDotColor: Color? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val chevronOffset by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion && enabled) 3f else 0f,
        animationSpec = AppMotion.pressSpring(),
        label = "settings_value_chevron_nudge",
    )

    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 54.dp)
        .let { base ->
            if (onClick != null) {
                base
                    .pressScale(interactionSource, pressedScale = 0.988f, enabled = enabled)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        enabled = enabled,
                        role = Role.Button,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onClick()
                        },
                    )
            } else {
                base
            }
        }
        .padding(horizontal = 16.dp, vertical = 11.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        SettingsIconBadge(
            icon = icon,
            tint = if (enabled) iconTint else MaterialTheme.colorScheme.outline,
            containerColor = if (enabled) {
                iconContainerColor
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        )

        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = if (enabled) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (!valueText.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (valueDotColor != null) {
                    val animatedDot by animateColorAsState(
                        targetValue = valueDotColor,
                        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                        label = "settings_value_dot",
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(animatedDot),
                    )
                }
                AnimatedContent(
                    targetState = valueText,
                    transitionSpec = {
                        fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                            fadeOut(tween(90, easing = AppMotion.EmphasizedAccelerate))
                    },
                    label = "settings_value_text_fade",
                ) { currentVal ->
                    Text(
                        text = currentVal,
                        style = if (isMonoValue) {
                            MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                        } else {
                            MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                            )
                        },
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (trailing != null) {
            trailing()
        }

        if (showChevron && onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { translationX = chevronOffset.dp.toPx() },
            )
        }
    }
}

@Composable
fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconContainerColor: Color,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val chevronOffset by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion && enabled) 3f else 0f,
        animationSpec = AppMotion.pressSpring(),
        label = "settings_action_chevron_nudge",
    )

    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 54.dp)
        .let { base ->
            if (onClick != null) {
                base
                    .pressScale(interactionSource, pressedScale = 0.988f, enabled = enabled)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        enabled = enabled,
                        role = Role.Button,
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onClick()
                        },
                    )
            } else {
                base
            }
        }
        .padding(horizontal = 16.dp, vertical = 11.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        SettingsIconBadge(
            icon = icon,
            tint = if (enabled) iconTint else MaterialTheme.colorScheme.outline,
            containerColor = if (enabled) {
                iconContainerColor
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = if (enabled) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (trailing != null) {
            trailing()
        }

        if (showChevron && onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { translationX = chevronOffset.dp.toPx() },
            )
        }
    }
}

/**
 * Shared stationery container for ModalBottomSheet contents with consistent header, safe area & IME padding.
 *
 * Note: This container already applies [verticalScroll] internally. Callers MUST NOT nest another
 * vertically scrollable container (e.g. [verticalScroll] or an unbounded `LazyColumn`) inside [content],
 * otherwise Compose will throw `IllegalStateException` during measurement.
 */
@Composable
fun SettingsSheetContainer(
    title: String,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(scrollState)
            .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (trailingAction != null) {
                trailingAction()
            }
        }
        content()
    }
}

/**
 * Sleek HyperOS-style capsule segmented selector with a genuine spring-gliding indicator pill.
 */
@Composable
fun <T> StationerySegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    tagFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val segmentGap = 3.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
        ) {
            // Sliding elevated stationery thumb gliding behind segment labels (zero SubcomposeLayout)
            val count = options.size.coerceAtLeast(1)
            val animatedIndex by animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = if (reducedMotion) {
                    tween(durationMillis = AppMotion.DURATION_INSTANT, easing = AppMotion.StandardEasing)
                } else {
                    AppMotion.gentleSpring()
                },
                label = "segment_thumb_index",
            )

            Surface(
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isDarkSurface) 0.dp else 1.2.dp,
                border = BorderStroke(
                    width = 0.65.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.55f else 0.72f,
                    ),
                ),
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth.coerceAtLeast(0) else 0
                        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight.coerceAtLeast(0) else 0
                        val gapPx = segmentGap.roundToPx()
                        val totalGapPx = gapPx * (count - 1)
                        val segmentWidthPx = ((maxW - totalGapPx) / count).coerceAtLeast(0)
                        val placeable = measurable.measure(
                            Constraints.fixed(
                                width = segmentWidthPx,
                                height = maxH,
                            ),
                        )
                        layout(maxW, maxH) {
                            val maxOffset = (maxW - segmentWidthPx).coerceAtLeast(0)
                            val offsetX = ((segmentWidthPx + gapPx) * animatedIndex)
                                .roundToInt()
                                .coerceIn(0, maxOffset)
                            placeable.placeRelative(x = offsetX, y = 0)
                        }
                    },
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(segmentGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    val interactionSource = remember { MutableInteractionSource() }
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(
                            durationMillis = AppMotion.DURATION_FAST,
                            easing = AppMotion.StandardEasing,
                        ),
                        label = "segment_label_color",
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .pressScale(interactionSource, pressedScale = 0.96f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = {
                                    if (!isSelected) {
                                        StationeryHaptics.lightTap(view)
                                        onSelect(option)
                                    }
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag(tagFor(option)),
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

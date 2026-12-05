package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion

/**
 * Ultra-compact Tokyo Tech Stationery pill toggle for global Japanese kana furigana visibility.
 * Supports both standalone surface placement and compact floating dock placement (>= 48dp touch height).
 */
@Composable
fun KanaTogglePill(
    showKana: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onInverseSurface: Boolean = false,
    compactDock: Boolean = false,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val accessibilityLabel = stringResource(
        if (showKana) R.string.kana_toggle_on else R.string.kana_toggle_off,
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.24f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.12f)
            showKana -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
            compactDock -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "kana_pill_container",
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
            showKana -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "kana_pill_content",
    )

    val dotColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.45f)
            showKana -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "kana_pill_dot",
    )

    val dotScale by animateFloatAsState(
        targetValue = if (showKana) 1.15f else 0.88f,
        animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.snappySpring(),
        label = "kana_pill_dot_scale",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.45f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.18f)
            compactDock && !showKana -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
            showKana -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "kana_pill_border",
    )

    if (compactDock) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .pressScale(interactionSource, pressedScale = 0.94f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Switch,
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onToggle()
                    },
                )
                .semantics {
                    role = Role.Switch
                    contentDescription = accessibilityLabel
                }
                .testTag("global_kana_toggle"),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                contentColor = contentColor,
                border = if (borderColor == Color.Transparent) null else BorderStroke(0.7.dp, borderColor),
                modifier = Modifier.height(34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = stringResource(R.string.pill_kana),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (showKana) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    } else {
        Surface(
            onClick = {
                StationeryHaptics.lightTap(view)
                onToggle()
            },
            interactionSource = interactionSource,
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(0.75.dp, borderColor),
            modifier = modifier
                .height(34.dp)
                .pressScale(interactionSource, pressedScale = 0.95f)
                .semantics {
                    role = Role.Switch
                    contentDescription = accessibilityLabel
                }
                .testTag("global_kana_toggle"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                        }
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = stringResource(R.string.pill_kana),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (showKana) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 主动回忆释义遮罩开关胶囊：开启后默认隐藏中文释义、例句译文与剖析，点击揭晓后再核对记忆。
 */
@Composable
fun RecallMaskTogglePill(
    isRecallMaskEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onInverseSurface: Boolean = false,
    compactDock: Boolean = false,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val accessibilityLabel = stringResource(
        if (isRecallMaskEnabled) R.string.recall_mask_on else R.string.recall_mask_off,
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && isRecallMaskEnabled -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.24f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.12f)
            isRecallMaskEnabled && compactDock -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
            isRecallMaskEnabled -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f)
            compactDock -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "recall_pill_container",
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && isRecallMaskEnabled -> MaterialTheme.colorScheme.inversePrimary
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
            isRecallMaskEnabled && compactDock -> MaterialTheme.colorScheme.onPrimaryContainer
            isRecallMaskEnabled -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "recall_pill_content",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && isRecallMaskEnabled -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.45f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.18f)
            compactDock && !isRecallMaskEnabled -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
            isRecallMaskEnabled && compactDock -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            isRecallMaskEnabled -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "recall_pill_border",
    )

    if (compactDock) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .pressScale(interactionSource, pressedScale = 0.94f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Switch,
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onToggle()
                    },
                )
                .semantics {
                    role = Role.Switch
                    contentDescription = accessibilityLabel
                }
                .testTag("recall_mask_toggle"),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                contentColor = contentColor,
                border = if (borderColor == Color.Transparent) null else BorderStroke(0.7.dp, borderColor),
                modifier = Modifier.height(34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    AnimatedContent(
                        targetState = isRecallMaskEnabled,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(90)) togetherWith fadeOut(tween(70))
                            } else {
                                (fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) +
                                    scaleIn(initialScale = 0.78f, animationSpec = tween(160))) togetherWith
                                    fadeOut(tween(85, easing = AppMotion.EmphasizedAccelerate))
                            }
                        },
                        label = "recall_icon_morph",
                    ) { masked ->
                        Icon(
                            imageVector = if (masked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(13.5.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.pill_mask),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isRecallMaskEnabled) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    } else {
        Surface(
            onClick = {
                StationeryHaptics.lightTap(view)
                onToggle()
            },
            interactionSource = interactionSource,
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(0.75.dp, borderColor),
            modifier = modifier
                .height(34.dp)
                .pressScale(interactionSource, pressedScale = 0.95f)
                .semantics {
                    role = Role.Switch
                    contentDescription = accessibilityLabel
                }
                .testTag("recall_mask_toggle"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AnimatedContent(
                    targetState = isRecallMaskEnabled,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(90)) togetherWith fadeOut(tween(70))
                        } else {
                            (fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) +
                                scaleIn(initialScale = 0.78f, animationSpec = tween(160))) togetherWith
                                fadeOut(tween(85, easing = AppMotion.EmphasizedAccelerate))
                        }
                    },
                    label = "recall_icon_standalone_morph",
                ) { masked ->
                    Icon(
                        imageVector = if (masked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.pill_mask),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isRecallMaskEnabled) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 悬浮底坞专用：左右划卡标记 / 自由滑页模式切换胶囊，与「假名」「遮罩」共享统一几何与 48dp 触控热区。
 */
@Composable
fun QuickSwipeTogglePill(
    isQuickSwipeMarkEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "quick_swipe_mode_toggle",
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val accessibilityLabel = stringResource(
        if (isQuickSwipeMarkEnabled) R.string.quick_swipe_on else R.string.quick_swipe_off,
    )

    // 统一底坞三枚开关色调：选中态收敛至主品牌靛蓝系，未选中态保留极浅冷灰柔底消除割裂感
    val containerColor by animateColorAsState(
        targetValue = if (isQuickSwipeMarkEnabled) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.86f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "swipe_dock_container",
    )

    val contentColor by animateColorAsState(
        targetValue = if (isQuickSwipeMarkEnabled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "swipe_dock_content",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isQuickSwipeMarkEnabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "swipe_dock_border",
    )

    val iconRotation by animateFloatAsState(
        targetValue = if (isQuickSwipeMarkEnabled) 180f else 0f,
        animationSpec = if (reducedMotion) tween(AppMotion.DURATION_INSTANT) else AppMotion.snappySpring(),
        label = "swipe_dock_icon_rotation",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onToggle()
                },
            )
            .semantics {
                role = Role.Switch
                contentDescription = accessibilityLabel
            }
            .testTag(tag),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            contentColor = contentColor,
            border = if (borderColor == Color.Transparent) null else BorderStroke(0.7.dp, borderColor),
            modifier = Modifier.height(34.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier
                        .size(13.5.dp)
                        .graphicsLayer { rotationZ = iconRotation },
                )
                AnimatedContent(
                    targetState = isQuickSwipeMarkEnabled,
                    transitionSpec = {
                        fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                            fadeOut(tween(85, easing = AppMotion.EmphasizedAccelerate))
                    },
                    label = "swipe_dock_label_morph",
                ) { quickSwipe ->
                    Text(
                        text = stringResource(if (quickSwipe) R.string.pill_swipe_mark else R.string.pill_swipe_page),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (quickSwipe) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

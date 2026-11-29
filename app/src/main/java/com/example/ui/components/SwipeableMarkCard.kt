package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * Wraps a flashcard with conflict-free horizontal swipe-to-mark physics:
 * - Dragging RIGHT marks the card as Mastered (已掌握)
 * - Dragging LEFT marks the card as Pending Review (待复习)
 * Includes rubber-band damping past threshold, badge pop, and layered haptics.
 */
@Composable
fun SwipeableMarkCard(
    cardId: String,
    enabled: Boolean,
    onSwipeMastered: () -> Unit,
    onSwipePending: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current

    val triggerDistancePx = with(density) { 104.dp.toPx() }
    val maxDragPx = with(density) { 190.dp.toPx() }
    val minFlickDistancePx = with(density) { 44.dp.toPx() }
    val flickVelocityPx = with(density) { 680.dp.toPx() }

    val offsetX = remember(cardId) { Animatable(0f) }
    val thresholdPop = remember(cardId) { Animatable(1f) }
    var crossedThreshold by remember(cardId) { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled && offsetX.value != 0f) {
            offsetX.snapTo(0f)
        }
    }

    LaunchedEffect(crossedThreshold, reducedMotion) {
        if (crossedThreshold && !reducedMotion) {
            thresholdPop.snapTo(0.94f)
            thresholdPop.animateTo(1.14f, tween(100, easing = AppMotion.EmphasizedDecelerate))
            thresholdPop.animateTo(1f, AppMotion.celebrationSpring())
        } else {
            thresholdPop.snapTo(1f)
        }
    }

    val currentOffset = offsetX.value
    val progress = (currentOffset.absoluteValue / triggerDistancePx).coerceIn(0f, 1f)
    val isSwipingRight = currentOffset > 4f
    val isSwipingLeft = currentOffset < -4f

    val draggableState = rememberDraggableState { delta ->
        scope.launch {
            val current = offsetX.value
            val dampedDelta = if (current.absoluteValue > triggerDistancePx && (current * delta > 0f)) {
                delta * 0.42f
            } else {
                delta
            }
            val next = (current + dampedDelta).coerceIn(-maxDragPx, maxDragPx)
            offsetX.snapTo(next)

            val nowCrossed = next.absoluteValue >= triggerDistancePx
            if (nowCrossed && !crossedThreshold) {
                crossedThreshold = true
                StationeryHaptics.lightTap(view)
            } else if (!nowCrossed && crossedThreshold) {
                crossedThreshold = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("swipeable_mark_container_$cardId"),
    ) {
        // Directional Feedback Backdrop (only visible while dragging)
        if (isSwipingRight || isSwipingLeft) {
            val backdropColor = if (isSwipingRight) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
            val contentColor = if (isSwipingRight) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }
            val badgeBg = if (isSwipingRight) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.tertiary
            }
            val badgeIconTint = if (isSwipingRight) {
                MaterialTheme.colorScheme.onSecondary
            } else {
                MaterialTheme.colorScheme.onTertiary
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(backdropColor.copy(alpha = (0.38f + progress * 0.62f).coerceIn(0f, 1f)))
                    .padding(horizontal = 24.dp),
                contentAlignment = if (isSwipingRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val badgeScale = (0.82f + progress * 0.22f) * thresholdPop.value
                        scaleX = badgeScale
                        scaleY = badgeScale
                        alpha = (0.4f + progress * 0.6f).coerceIn(0f, 1f)
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isSwipingRight) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.Replay
                            },
                            contentDescription = null,
                            tint = badgeIconTint,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    val statusText = stringResource(
                        when {
                            isSwipingRight && progress >= 1f -> R.string.swipe_release_mastered
                            isSwipingRight -> R.string.swipe_right_mastered
                            progress >= 1f -> R.string.swipe_release_pending
                            else -> R.string.swipe_left_pending
                        },
                    )
                    AnimatedContent(
                        targetState = statusText,
                        transitionSpec = {
                            fadeIn(tween(120, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                                fadeOut(tween(75, easing = AppMotion.EmphasizedAccelerate))
                        },
                        label = "swipe_status_label_fade",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = contentColor,
                        )
                    }
                }
            }
        }

        // Foreground Card with Tilt & Spring Physics
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = offsetX.value
                    rotationZ = if (reducedMotion) 0f else (offsetX.value / 46f).coerceIn(-7.5f, 7.5f)
                }
                .then(
                    if (enabled) {
                        Modifier.draggable(
                            orientation = Orientation.Horizontal,
                            state = draggableState,
                            onDragStopped = { velocity ->
                                crossedThreshold = false
                                scope.launch {
                                    val dx = offsetX.value
                                    val triggerMastered = dx >= triggerDistancePx ||
                                        (dx >= minFlickDistancePx && velocity >= flickVelocityPx)
                                    val triggerPending = dx <= -triggerDistancePx ||
                                        (dx <= -minFlickDistancePx && velocity <= -flickVelocityPx)

                                    when {
                                        triggerMastered -> {
                                            StationeryHaptics.confirm(view)
                                            offsetX.animateTo(
                                                targetValue = triggerDistancePx * 1.25f,
                                                animationSpec = tween(durationMillis = 100),
                                            )
                                            onSwipeMastered()
                                            offsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                        }

                                        triggerPending -> {
                                            StationeryHaptics.lightTap(view)
                                            offsetX.animateTo(
                                                targetValue = -triggerDistancePx * 1.25f,
                                                animationSpec = tween(durationMillis = 100),
                                            )
                                            onSwipePending()
                                            offsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                        }

                                        else -> {
                                            offsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = AppMotion.snappySpring(),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            content()
        }
    }
}

package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

/**
 * Layered tactile haptic feedback patterns matching the precision Tokyo Tech Stationery feel.
 * Degrades cleanly across API levels and test hosts without throwing.
 */
object StationeryHaptics {
    fun lightTap(view: View) {
        runCatching {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun confirm(view: View) {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            view.performHapticFeedback(constant)
        }
    }

    fun reject(view: View) {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(constant)
        }
    }

    /**
     * Restrained two-beat celebration haptic when achieving 100% mastery in Today or a Review deck.
     */
    suspend fun celebrate(view: View) {
        lightTap(view)
        delay(85L)
        confirm(view)
    }
}

/**
 * Pure GPU-layer micro-compression on press for tactile stationery feel with zero relayout cost.
 * Automatically disables scaling when system Reduced Motion is active.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f,
    enabled: Boolean = true,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion || !enabled) return this

    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = AppMotion.pressSpring(),
        label = "stationery_press_scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle single-shot card entrance on first appearance (respects Reduced Motion).
 */
@Composable
fun Modifier.stationeryItemEntrance(
    key: Any,
    offsetDp: Dp = 8.dp,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) return this

    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        if (progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 200,
                    easing = AppMotion.EmphasizedDecelerate,
                ),
            )
        }
    }

    return this.graphicsLayer {
        val p = progress.value
        alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)
        translationY = offsetDp.toPx() * (1f - p)
    }
}

/**
 * Live 3-bar stationery waveform indicator for active TTS playback across flashcards and list rows.
 * Renders a crisp static high-contrast wave when idle or when system Reduced Motion is enabled.
 */
@Composable
fun StationeryAudioWave(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val animatedBars = isPlaying && !reducedMotion

    val bar1: Float
    val bar2: Float
    val bar3: Float

    if (animatedBars) {
        val infinite = rememberInfiniteTransition(label = "stationery_audio_wave")
        val b1 by infinite.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wave_bar_1",
        )
        val b2 by infinite.animateFloat(
            initialValue = 0.92f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wave_bar_2",
        )
        val b3 by infinite.animateFloat(
            initialValue = 0.42f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wave_bar_3",
        )
        bar1 = b1
        bar2 = b2
        bar3 = b3
    } else {
        bar1 = 0.46f
        bar2 = 0.86f
        bar3 = 0.56f
    }

    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = (this.size.width * 0.145f).coerceAtLeast(1.6.dp.toPx())
        val xs = floatArrayOf(
            this.size.width * 0.22f,
            this.size.width * 0.50f,
            this.size.width * 0.78f,
        )
        val heights = floatArrayOf(bar1, bar2, bar3)
        val maxHalf = (this.size.height - strokeWidth) * 0.44f
        val cy = this.size.height * 0.5f

        for (i in 0..2) {
            val halfH = (maxHalf * heights[i]).coerceAtLeast(strokeWidth * 0.35f)
            drawLine(
                color = color,
                start = Offset(xs[i], cy - halfH),
                end = Offset(xs[i], cy + halfH),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Unified favorite star icon with crisp spring pop and hairline amber burst ring on favorite activation.
 */
@Composable
fun AnimatedFavoriteStarIcon(
    itemKey: Any,
    isFavorite: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val starScale = remember(itemKey) { Animatable(1f) }
    val burstProgress = remember(itemKey) { Animatable(0f) }
    var previousFavorite by remember(itemKey) { mutableStateOf(isFavorite) }

    val iconTint by animateColorAsState(
        targetValue = if (isFavorite) activeTint else inactiveTint,
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "favorite_star_tint",
    )

    LaunchedEffect(itemKey, isFavorite, reducedMotion) {
        if (isFavorite && !previousFavorite && !reducedMotion) {
            starScale.snapTo(0.84f)
            starScale.animateTo(1.24f, tween(115, easing = AppMotion.EmphasizedDecelerate))
            starScale.animateTo(1f, AppMotion.celebrationSpring())
        } else if (!isFavorite && previousFavorite && !reducedMotion) {
            starScale.snapTo(0.92f)
            starScale.animateTo(1f, AppMotion.gentleSpring())
        }
        previousFavorite = isFavorite
    }

    // Separate side-effect driven purely on false -> true transition so ring never fires on initial mount
    var lastBurstFavorite by remember(itemKey) { mutableStateOf(isFavorite) }
    LaunchedEffect(itemKey, isFavorite, reducedMotion) {
        if (isFavorite && !lastBurstFavorite && !reducedMotion) {
            burstProgress.snapTo(0.01f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(360, easing = AppMotion.EmphasizedDecelerate),
            )
            burstProgress.snapTo(0f)
        }
        lastBurstFavorite = isFavorite
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .drawBehind {
                val p = burstProgress.value
                if (p > 0.01f && p < 0.99f) {
                    val baseR = iconSize.toPx() * 0.42f
                    val radius = baseR + iconSize.toPx() * 0.48f * p
                    val alpha = (1f - p) * 0.55f
                    drawCircle(
                        color = activeTint.copy(alpha = alpha),
                        radius = radius,
                        style = Stroke(width = (1.6.dp.toPx() * (1f - p * 0.5f)).coerceAtLeast(0.7.dp.toPx())),
                    )
                }
            },
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = starScale.value
                    scaleY = starScale.value
                },
        )
    }
}

/**
 * Reusable odometer-style rolling integer display for progress and index counters.
 */
@Composable
fun RollingCounterText(
    value: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { it.toString() },
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            AppMotion.rollingNumberTransform(
                isIncrementing = targetState >= initialState,
                reducedMotion = reducedMotion,
            )
        },
        modifier = modifier,
        label = "rolling_counter_text",
    ) { animatedValue ->
        Text(
            text = formatter(animatedValue),
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 3dp precision stationery mastery progress hairline with smooth spring fill
 * and a restrained single light-sheen sweep when achieving 100% completion.
 */
@Composable
fun MasteryProgressHairline(
    progress: Float,
    modifier: Modifier = Modifier,
    celebrationKey: Int = 0,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
    fillColor: Color = MaterialTheme.colorScheme.secondary,
    sheenHighlightColor: Color = Color.White,
) {
    val reducedMotion = LocalReducedMotion.current
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = AppMotion.DURATION_INSTANT)
        } else {
            AppMotion.gentleSpring()
        },
        label = "mastery_hairline_progress",
    )

    val sheenProgress = remember { Animatable(-0.3f) }
    LaunchedEffect(celebrationKey, reducedMotion) {
        if (celebrationKey > 0 && !reducedMotion) {
            sheenProgress.snapTo(-0.3f)
            sheenProgress.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 680, easing = AppMotion.EmphasizedDecelerate),
            )
            sheenProgress.snapTo(-0.3f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .drawWithContent {
                drawContent()
                val fillW = size.width * animatedProgress
                if (fillW > 0.5f) {
                    val radius = size.height / 2f
                    drawRoundRect(
                        color = fillColor,
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    val s = sheenProgress.value
                    if (s > -0.25f && s < 1.3f) {
                        val centerX = size.width * s
                        val bandW = size.width * 0.32f
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    sheenHighlightColor.copy(alpha = 0.65f),
                                    Color.Transparent,
                                ),
                                startX = centerX - bandW / 2f,
                                endX = centerX + bandW / 2f,
                            ),
                            size = Size(fillW, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }
                }
            },
    )
}

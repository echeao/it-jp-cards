package com.example.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/**
 * Centralized Material 3 Expressive / HyperOS-inspired motion tokens so every screen transition,
 * sheet reveal, list reorder, and micro-interaction shares one cohesive physical rhythm.
 */
object AppMotion {
    // Fast initial launch with a long, velvety deceleration landing
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val DURATION_FAST = 180
    const val DURATION_MEDIUM = 280
    const val DURATION_EMPHASIZED = 360

    private const val TAB_EXIT_DURATION = 85
    private const val TAB_ENTER_DURATION = 220

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    val listPlacementSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /**
     * Ghost-free Material 3 Fade-Through + subtle directional parallax for top-level bottom tabs.
     * The outgoing tab fades out cleanly with LinearEasing before the incoming tab fades and glides in,
     * eliminating semi-transparent double-exposure overlap while keeping total motion crisp (~305ms).
     */
    fun tabSlideTransform(isMovingForward: Boolean): ContentTransform {
        val direction = if (isMovingForward) 1 else -1
        val enter = fadeIn(
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
        ) + slideInHorizontally(
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
            initialOffsetX = { fullWidth -> (fullWidth * 0.035f * direction).toInt() },
        ) + scaleIn(
            initialScale = 0.988f,
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
        )
        val exit = fadeOut(
            animationSpec = tween(
                durationMillis = TAB_EXIT_DURATION,
                easing = LinearEasing,
            ),
        ) + slideOutHorizontally(
            animationSpec = tween(
                durationMillis = TAB_EXIT_DURATION,
                easing = EmphasizedAccelerate,
            ),
            targetOffsetX = { fullWidth -> (-fullWidth * 0.025f * direction).toInt() },
        )
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = null,
        )
    }

    /**
     * Clean sequential depth reveal for mode switches (Today <-> History Review, Shimmer <-> Cards, Empty <-> List).
     */
    fun stateRevealTransform(): ContentTransform {
        val enter = fadeIn(
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
        ) + scaleIn(
            initialScale = 0.975f,
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
        )
        val exit = fadeOut(
            animationSpec = tween(
                durationMillis = TAB_EXIT_DURATION,
                easing = LinearEasing,
            ),
        ) + scaleOut(
            targetScale = 0.985f,
            animationSpec = tween(
                durationMillis = TAB_EXIT_DURATION,
                easing = EmphasizedAccelerate,
            ),
        )
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = null,
        )
    }

    /**
     * Tactile odometer-style vertical digit roll for pager counters (e.g. 1 / 5 -> 2 / 5).
     */
    fun rollingNumberTransform(isIncrementing: Boolean): ContentTransform {
        val direction = if (isIncrementing) 1 else -1
        val enter = fadeIn(
            animationSpec = tween(durationMillis = 200, easing = EmphasizedDecelerate),
        ) + slideInVertically(
            animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate),
            initialOffsetY = { height -> (height * 0.55f * direction).toInt() },
        )
        val exit = fadeOut(
            animationSpec = tween(durationMillis = 150, easing = EmphasizedAccelerate),
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = 180, easing = EmphasizedAccelerate),
            targetOffsetY = { height -> (-height * 0.55f * direction).toInt() },
        )
        return enter togetherWith exit
    }
}

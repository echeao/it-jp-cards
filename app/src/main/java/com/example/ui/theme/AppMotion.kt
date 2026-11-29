package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Global ambient flag reflecting the Android system animator duration scale (Reduced Motion).
 * Automatically observed at theme root and refreshed whenever the app returns to foreground.
 */
val LocalReducedMotion = compositionLocalOf { false }

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    val appContext = context.applicationContext ?: context
    val lifecycleOwner = LocalLifecycleOwner.current

    fun readReducedMotion(): Boolean = try {
        val scale = Settings.Global.getFloat(
            appContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    } catch (_: Throwable) {
        false
    }

    var isReduced by remember(appContext) { mutableStateOf(readReducedMotion()) }

    DisposableEffect(lifecycleOwner, appContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isReduced = readReducedMotion()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    return isReduced
}

/**
 * Centralized Tokyo Tech Stationery × HyperOS 4 motion tokens so every screen transition,
 * sheet reveal, list reorder, and micro-interaction shares one cohesive physical rhythm.
 */
object AppMotion {
    // Fast initial launch with a long, velvety deceleration landing
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    const val DURATION_INSTANT = 90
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

    /**
     * Precision stationery tactile press spring: immediate response with zero wobble.
     */
    fun <T> pressSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 720f,
    )

    /**
     * Restrained celebratory pop spring for mastery badges, star bursts, and completion accents.
     */
    fun <T> celebrationSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium,
    )

    val listPlacementSpring = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    private fun reducedFadeThrough(): ContentTransform = ContentTransform(
        targetContentEnter = fadeIn(
            animationSpec = tween(
                durationMillis = 110,
                delayMillis = 55,
                easing = StandardEasing,
            ),
        ),
        initialContentExit = fadeOut(
            animationSpec = tween(
                durationMillis = 55,
                easing = LinearEasing,
            ),
        ),
        sizeTransform = null,
    )

    /**
     * Ghost-free Material 3 Fade-Through + subtle directional parallax for top-level bottom tabs.
     * The outgoing tab fades out cleanly with LinearEasing before the incoming tab fades and glides in,
     * eliminating semi-transparent double-exposure overlap while keeping total motion crisp (~305ms).
     */
    fun tabSlideTransform(
        isMovingForward: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) return reducedFadeThrough()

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
     * Directional zero-ghosting Fade-Through for hierarchical push/pop navigation
     * (e.g., Settings -> Maintenance, List -> Review Deck, Deck Catalog -> Single Entry Preview).
     */
    fun hierarchicalTransform(
        isForward: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) return reducedFadeThrough()

        val direction = if (isForward) 1 else -1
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
            initialOffsetX = { fullWidth -> (fullWidth * 0.055f * direction).toInt() },
        ) + scaleIn(
            initialScale = if (isForward) 0.98f else 0.99f,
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
            targetOffsetX = { fullWidth -> (-fullWidth * 0.03f * direction).toInt() },
        ) + scaleOut(
            targetScale = if (isForward) 0.985f else 0.975f,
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
     * Clean sequential depth reveal for non-directional state switches (Shimmer <-> Cards, Empty <-> List).
     */
    fun stateRevealTransform(reducedMotion: Boolean = false): ContentTransform {
        if (reducedMotion) return reducedFadeThrough()

        val enter = fadeIn(
            animationSpec = tween(
                durationMillis = TAB_ENTER_DURATION,
                delayMillis = TAB_EXIT_DURATION,
                easing = EmphasizedDecelerate,
            ),
        ) + scaleIn(
            initialScale = 0.978f,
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
            targetScale = 0.986f,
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
     * Tactile odometer-style vertical digit roll for pager and mastery counters.
     */
    fun rollingNumberTransform(
        isIncrementing: Boolean,
        reducedMotion: Boolean = false,
    ): ContentTransform {
        if (reducedMotion) {
            return fadeIn(tween(110, easing = StandardEasing)) togetherWith
                fadeOut(tween(80, easing = LinearEasing))
        }

        val direction = if (isIncrementing) 1 else -1
        val enter = fadeIn(
            animationSpec = tween(durationMillis = 190, easing = EmphasizedDecelerate),
        ) + slideInVertically(
            animationSpec = tween(durationMillis = 210, easing = EmphasizedDecelerate),
            initialOffsetY = { height -> (height * 0.55f * direction).toInt() },
        )
        val exit = fadeOut(
            animationSpec = tween(durationMillis = 130, easing = EmphasizedAccelerate),
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = 160, easing = EmphasizedAccelerate),
            targetOffsetY = { height -> (-height * 0.55f * direction).toInt() },
        )
        return enter togetherWith exit
    }

    /**
     * Smooth top-floating capsule entrance: subtle drop from status bar + depth scale + fade.
     */
    fun toastEnterTransition(reducedMotion: Boolean = false): EnterTransition {
        if (reducedMotion) {
            return fadeIn(animationSpec = tween(durationMillis = 120, easing = StandardEasing))
        }
        return fadeIn(
            animationSpec = tween(durationMillis = 210, easing = EmphasizedDecelerate),
        ) + slideInVertically(
            animationSpec = tween(durationMillis = 250, easing = EmphasizedDecelerate),
            initialOffsetY = { fullHeight -> -fullHeight - (fullHeight / 3) },
        ) + scaleIn(
            initialScale = 0.94f,
            animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
        )
    }

    /**
     * Crisp top-floating capsule dismissal: quick tuck upward + subtle shrink + fade.
     */
    fun toastExitTransition(reducedMotion: Boolean = false): ExitTransition {
        if (reducedMotion) {
            return fadeOut(animationSpec = tween(durationMillis = 100, easing = LinearEasing))
        }
        return fadeOut(
            animationSpec = tween(durationMillis = 150, easing = EmphasizedAccelerate),
        ) + slideOutVertically(
            animationSpec = tween(durationMillis = 170, easing = EmphasizedAccelerate),
            targetOffsetY = { fullHeight -> -(fullHeight * 0.65f).toInt() },
        ) + scaleOut(
            targetScale = 0.96f,
            animationSpec = tween(durationMillis = 160, easing = EmphasizedAccelerate),
        )
    }

    /**
     * Smooth bottom navigation bar tucking when entering full-screen deck browser.
     */
    fun bottomBarEnterTransition(reducedMotion: Boolean = false): EnterTransition {
        if (reducedMotion) {
            return fadeIn(tween(120, easing = StandardEasing))
        }
        return fadeIn(
            animationSpec = tween(durationMillis = 210, easing = EmphasizedDecelerate),
        ) + expandVertically(
            expandFrom = Alignment.Bottom,
            animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
        ) + slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
        )
    }

    fun bottomBarExitTransition(reducedMotion: Boolean = false): ExitTransition {
        if (reducedMotion) {
            return fadeOut(tween(100, easing = LinearEasing))
        }
        return fadeOut(
            animationSpec = tween(durationMillis = 140, easing = EmphasizedAccelerate),
        ) + shrinkVertically(
            shrinkTowards = Alignment.Bottom,
            animationSpec = tween(durationMillis = 180, easing = EmphasizedAccelerate),
        ) + slideOutVertically(
            targetOffsetY = { it / 2 },
            animationSpec = tween(durationMillis = 180, easing = EmphasizedAccelerate),
        )
    }
}

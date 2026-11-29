package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = OnIndigoPrimaryDark,
    primaryContainer = IndigoPrimaryContainerDark,
    onPrimaryContainer = OnIndigoPrimaryContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = OnTealSecondaryDark,
    secondaryContainer = TealSecondaryContainerDark,
    onSecondaryContainer = OnTealSecondaryContainerDark,
    tertiary = CoralTertiaryDark,
    onTertiary = OnCoralTertiaryDark,
    tertiaryContainer = CoralTertiaryContainerDark,
    onTertiaryContainer = OnCoralTertiaryDarkContainer,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = InversePrimaryDark,
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = OnIndigoPrimaryLight,
    primaryContainer = IndigoPrimaryContainerLight,
    onPrimaryContainer = OnIndigoPrimaryContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = OnTealSecondaryLight,
    secondaryContainer = TealSecondaryContainerLight,
    onSecondaryContainer = OnTealSecondaryContainerLight,
    tertiary = CoralTertiaryLight,
    onTertiary = OnCoralTertiaryLight,
    tertiaryContainer = CoralTertiaryContainerLight,
    onTertiaryContainer = OnCoralTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
private fun animateThemeColor(target: Color, reducedMotion: Boolean): Color {
    if (reducedMotion) return target
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 220, easing = AppMotion.StandardEasing),
        label = "theme_color_transition",
    )
    return animated
}

@Composable
private fun ColorScheme.animated(reducedMotion: Boolean): ColorScheme {
    if (reducedMotion) return this
    return copy(
        primary = animateThemeColor(primary, reducedMotion),
        onPrimary = animateThemeColor(onPrimary, reducedMotion),
        primaryContainer = animateThemeColor(primaryContainer, reducedMotion),
        onPrimaryContainer = animateThemeColor(onPrimaryContainer, reducedMotion),
        secondary = animateThemeColor(secondary, reducedMotion),
        onSecondary = animateThemeColor(onSecondary, reducedMotion),
        secondaryContainer = animateThemeColor(secondaryContainer, reducedMotion),
        onSecondaryContainer = animateThemeColor(onSecondaryContainer, reducedMotion),
        tertiary = animateThemeColor(tertiary, reducedMotion),
        onTertiary = animateThemeColor(onTertiary, reducedMotion),
        tertiaryContainer = animateThemeColor(tertiaryContainer, reducedMotion),
        onTertiaryContainer = animateThemeColor(onTertiaryContainer, reducedMotion),
        background = animateThemeColor(background, reducedMotion),
        onBackground = animateThemeColor(onBackground, reducedMotion),
        surface = animateThemeColor(surface, reducedMotion),
        onSurface = animateThemeColor(onSurface, reducedMotion),
        surfaceVariant = animateThemeColor(surfaceVariant, reducedMotion),
        onSurfaceVariant = animateThemeColor(onSurfaceVariant, reducedMotion),
        surfaceContainerLowest = animateThemeColor(surfaceContainerLowest, reducedMotion),
        surfaceContainerLow = animateThemeColor(surfaceContainerLow, reducedMotion),
        surfaceContainer = animateThemeColor(surfaceContainer, reducedMotion),
        surfaceContainerHigh = animateThemeColor(surfaceContainerHigh, reducedMotion),
        surfaceContainerHighest = animateThemeColor(surfaceContainerHighest, reducedMotion),
        outline = animateThemeColor(outline, reducedMotion),
        outlineVariant = animateThemeColor(outlineVariant, reducedMotion),
    )
}

@Composable
fun ItJapaneseCardsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reducedMotion = rememberSystemReducedMotion()
    val targetScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val animatedScheme = targetScheme.animated(reducedMotion = reducedMotion)

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

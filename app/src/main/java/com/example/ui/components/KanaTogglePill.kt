package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Ultra-compact Tokyo Tech Stationery pill toggle for global Japanese kana furigana visibility.
 * Replaces the space-consuming global TopAppBar chip so study screens reclaim ~64dp of viewport height.
 */
@Composable
fun KanaTogglePill(
    showKana: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onInverseSurface: Boolean = false,
) {
    val accessibilityLabel = stringResource(
        if (showKana) R.string.kana_toggle_on else R.string.kana_toggle_off,
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.24f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.12f)
            showKana -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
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

    val borderColor by animateColorAsState(
        targetValue = when {
            onInverseSurface && showKana -> MaterialTheme.colorScheme.inversePrimary.copy(alpha = 0.45f)
            onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.18f)
            showKana -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "kana_pill_border",
    )

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .height(34.dp)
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
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = "假名",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (showKana) FontWeight.SemiBold else FontWeight.Medium,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

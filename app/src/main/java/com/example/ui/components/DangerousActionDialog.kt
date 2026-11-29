package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion

enum class DangerLevel {
    /** Medium-risk destructive or quota-affecting actions (e.g., clearing caches, buffer, API key, single card). */
    CAUTION,

    /** High-risk irreversible bulk deletions (e.g., wiping all local study cards or custom offline deck). */
    CRITICAL,
}

/**
 * Unified Tokyo Tech Stationery × HyperOS 4 dangerous action confirmation dialog.
 * Provides consistent visual hierarchy, explicit impact callouts, haptic feedback,
 * and optional secondary acknowledgement gating for irreversible bulk actions.
 */
@Composable
fun DangerousActionConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dangerLevel: DangerLevel = DangerLevel.CAUTION,
    impactPoints: List<String> = emptyList(),
    cancelLabel: String = stringResource(R.string.action_cancel),
    acknowledgeText: String? = null,
    dialogTestTag: String = "dangerous_action_dialog",
    confirmButtonTestTag: String = "confirm_dangerous_action_button",
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var acknowledged by rememberSaveable(title, acknowledgeText) { mutableStateOf(acknowledgeText == null) }

    val enterProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 210, easing = AppMotion.EmphasizedDecelerate),
            )
        }
    }

    val criticalBorderAlpha = if (dangerLevel == DangerLevel.CRITICAL && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "danger_badge_pulse")
        val a by infinite.animateFloat(
            initialValue = 0.24f,
            targetValue = 0.58f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "danger_badge_alpha",
        )
        a
    } else {
        0.28f
    }

    val accentColor = when (dangerLevel) {
        DangerLevel.CRITICAL -> MaterialTheme.colorScheme.error
        DangerLevel.CAUTION -> MaterialTheme.colorScheme.tertiary
    }
    val accentContainer = when (dangerLevel) {
        DangerLevel.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.55f else 0.72f)
        DangerLevel.CAUTION -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.55f else 0.72f)
    }
    val onAccentColor = when (dangerLevel) {
        DangerLevel.CRITICAL -> MaterialTheme.colorScheme.onError
        DangerLevel.CAUTION -> MaterialTheme.colorScheme.onTertiary
    }
    val badgeLabel = when (dangerLevel) {
        DangerLevel.CRITICAL -> stringResource(R.string.danger_badge_critical)
        DangerLevel.CAUTION -> stringResource(R.string.danger_badge_caution)
    }
    val headerIcon = when (dangerLevel) {
        DangerLevel.CRITICAL -> Icons.Rounded.DeleteForever
        DangerLevel.CAUTION -> Icons.Rounded.WarningAmber
    }

    val canConfirm = acknowledgeText == null || acknowledged

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = enterProgress.value
                    alpha = p
                    val s = 0.94f + 0.06f * p
                    scaleX = s
                    scaleY = s
                }
                .testTag(dialogTestTag),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = if (isDark) 0.dp else 8.dp,
            border = BorderStroke(
                width = 1.dp,
                color = accentColor.copy(alpha = if (isDark) 0.34f else 0.24f),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header: Icon Badge + Severity Tag + Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = accentContainer,
                        border = BorderStroke(0.9.dp, accentColor.copy(alpha = criticalBorderAlpha)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = headerIcon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentContainer,
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Core Description
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Structured Impact Scope Box
                if (impactPoints.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.danger_impact_scope),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            impactPoints.forEach { point ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.85f)),
                                    )
                                    Text(
                                        text = point,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Secondary explicit acknowledgement checkbox for CRITICAL bulk actions
                if (acknowledgeText != null) {
                    val ackBorder by animateColorAsState(
                        targetValue = if (acknowledged) {
                            accentColor.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        },
                        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                        label = "danger_ack_border",
                    )
                    val ackBg by animateColorAsState(
                        targetValue = if (acknowledged) {
                            accentContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                        },
                        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                        label = "danger_ack_bg",
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ackBg,
                        border = BorderStroke(0.8.dp, ackBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Checkbox) {
                                StationeryHaptics.lightTap(view)
                                acknowledged = !acknowledged
                            }
                            .testTag("danger_dialog_acknowledge_checkbox"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Checkbox(
                                checked = acknowledged,
                                onCheckedChange = {
                                    StationeryHaptics.lightTap(view)
                                    acknowledged = it
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accentColor,
                                    checkmarkColor = onAccentColor,
                                ),
                            )
                            Text(
                                text = acknowledgeText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Action Row: Balanced Cancel + Danger Confirm
                val cancelInteraction = remember { MutableInteractionSource() }
                val confirmInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onDismiss()
                        },
                        interactionSource = cancelInteraction,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .pressScale(cancelInteraction, pressedScale = 0.965f)
                            .testTag("danger_dialog_cancel_button"),
                    ) {
                        Text(
                            text = cancelLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Button(
                        onClick = {
                            StationeryHaptics.confirm(view)
                            onConfirm()
                        },
                        enabled = canConfirm,
                        interactionSource = confirmInteraction,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor,
                            disabledContainerColor = accentColor.copy(alpha = 0.24f),
                            disabledContentColor = onAccentColor.copy(alpha = 0.65f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .pressScale(confirmInteraction, pressedScale = 0.965f, enabled = canConfirm)
                            .testTag(confirmButtonTestTag),
                    ) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

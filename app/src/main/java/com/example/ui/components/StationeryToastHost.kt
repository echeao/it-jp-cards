package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Semantic tone for the top-floating Stationery Toast capsule.
 * Maps cleanly onto the Tokyo Tech Stationery × HyperOS 4 low-saturation accent system.
 */
enum class StationeryToastTone {
    FAVORITE_ADDED,
    FAVORITE_REMOVED,
    SUCCESS,
    DELETED,
    WARNING,
    INFO,
}

/**
 * Infers a semantic toast tone from event metadata and message text so all existing
 * ViewModel notifications automatically adopt cohesive icons and subtle glow accents.
 */
fun resolveToastTone(
    message: String,
    isDeleteUndo: Boolean = false,
    isFavoriteUndo: Boolean = false,
): StationeryToastTone {
    if (isDeleteUndo) return StationeryToastTone.DELETED
    if (isFavoriteUndo) return StationeryToastTone.FAVORITE_REMOVED

    return when {
        message.contains("取消收藏") ||
            message.contains("移出收藏") ||
            message.contains("お気に入りから解除") ||
            message.contains("お気に入りを解除") -> StationeryToastTone.FAVORITE_REMOVED

        message.contains("已收藏") ||
            message.contains("恢复收藏") ||
            message.contains("お気に入りに追加") -> StationeryToastTone.FAVORITE_ADDED

        message.contains("已删除") ||
            message.contains("已清空") ||
            message.contains("移除「") ||
            message.contains("を削除しました") ||
            message.contains("をクリアしました") -> StationeryToastTone.DELETED

        message.contains("失败") ||
            message.contains("尚未") ||
            message.contains("未获得") ||
            message.contains("未能") ||
            message.contains("无法") ||
            message.contains("请先") ||
            message.contains("离线状态") ||
            message.contains("错误") ||
            message.contains("异常") ||
            message.contains("无效") ||
            message.contains("暂不可用") ||
            message.contains("额度已用尽") ||
            message.contains("配额已用尽") ||
            message.contains("仅剩") ||
            message.contains("429") ||
            message.contains("失敗") ||
            message.contains("できません") ||
            message.contains("未設定") ||
            message.contains("オフライン") ||
            message.contains("エラー") ||
            message.contains("無効") ||
            message.contains("先に") ||
            message.contains("使い切りました") ||
            message.contains("上限") ||
            message.contains("権限が許可されていない") ||
            message.contains("見つかりません") ||
            message.contains("開けませんでした") ||
            message.contains("残り") -> StationeryToastTone.WARNING

        message.contains("成功") ||
            message.contains("已保存") ||
            message.contains("已开启") ||
            message.contains("已导出") ||
            message.contains("已导入") ||
            message.contains("已载入") ||
            message.contains("已预缓存") ||
            message.contains("已将") ||
            message.contains("已从原文") ||
            message.contains("已发送") ||
            message.contains("已恢复") ||
            message.contains("已设定") ||
            message.contains("已更新") ||
            message.contains("已掌握") ||
            message.contains("已加入") ||
            message.contains("保存しました") ||
            message.contains("有効にしました") ||
            message.contains("エクスポートしました") ||
            message.contains("インポート") ||
            message.contains("読み込みました") ||
            message.contains("先読みしました") ||
            message.contains("追加しました") ||
            message.contains("作成しました") ||
            message.contains("生成しました") ||
            message.contains("送信しました") ||
            message.contains("更新しました") ||
            message.contains("設定しました") ||
            message.contains("習得済みに") ||
            message.contains("抽出しました") ||
            message.contains("抽出完了") ||
            message.contains("同期しました") ||
            message.contains("取込完了") ||
            message.contains("調整しました") ||
            message.contains("リセットしました") ||
            message.contains("切り替えました") ||
            message.contains("戻しました") -> StationeryToastTone.SUCCESS

        else -> StationeryToastTone.INFO
    }
}

@Stable
data class StationeryToastData(
    val id: Long,
    val message: String,
    val tone: StationeryToastTone,
    val actionLabel: String? = null,
    val durationMillis: Long = DEFAULT_DURATION_MS,
    val onAction: (() -> Unit)? = null,
) {
    companion object {
        const val DEFAULT_DURATION_MS = 2400L
        const val EXTENDED_DURATION_MS = 3600L
        const val UNDO_DURATION_MS = 4500L
    }
}

@Stable
class StationeryToastState {
    var currentToast by mutableStateOf<StationeryToastData?>(null)
        private set

    private var dismissJob: Job? = null
    private var nextId: Long = 1L

    fun show(
        scope: CoroutineScope,
        message: String,
        tone: StationeryToastTone,
        actionLabel: String? = null,
        durationMillis: Long = computeRecommendedDuration(message, tone, actionLabel != null),
        onAction: (() -> Unit)? = null,
    ) {
        dismissJob?.cancel()
        val toastId = nextId++
        currentToast = StationeryToastData(
            id = toastId,
            message = message,
            tone = tone,
            actionLabel = actionLabel,
            durationMillis = durationMillis,
            onAction = onAction,
        )
        dismissJob = scope.launch {
            delay(durationMillis)
            if (currentToast?.id == toastId) {
                currentToast = null
            }
        }
    }

    fun dismiss(toastId: Long? = null) {
        if (toastId == null || currentToast?.id == toastId) {
            dismissJob?.cancel()
            dismissJob = null
            currentToast = null
        }
    }

    fun performAction(toast: StationeryToastData) {
        if (currentToast?.id == toast.id) {
            dismissJob?.cancel()
            dismissJob = null
            currentToast = null
        }
        toast.onAction?.invoke()
    }

    private fun computeRecommendedDuration(
        message: String,
        tone: StationeryToastTone,
        hasAction: Boolean,
    ): Long = when {
        hasAction -> StationeryToastData.UNDO_DURATION_MS
        tone == StationeryToastTone.WARNING || message.length > 26 -> StationeryToastData.EXTENDED_DURATION_MS
        else -> StationeryToastData.DEFAULT_DURATION_MS
    }
}

@Composable
fun rememberStationeryToastState(): StationeryToastState = remember { StationeryToastState() }

private data class ToastToneVisuals(
    val icon: ImageVector,
    val accent: Color,
    val badgeBackground: Color,
    val actionBackground: Color,
    val actionContent: Color,
)

@Composable
private fun toastToneVisuals(tone: StationeryToastTone, isDark: Boolean): ToastToneVisuals {
    val favoriteTokens = favoriteColorTokens()
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        StationeryToastTone.FAVORITE_ADDED -> ToastToneVisuals(
            icon = Icons.Rounded.Star,
            accent = favoriteTokens.accent,
            badgeBackground = favoriteTokens.container.copy(alpha = if (isDark) 0.72f else 0.92f),
            actionBackground = favoriteTokens.container.copy(alpha = if (isDark) 0.65f else 0.88f),
            actionContent = favoriteTokens.content,
        )
        StationeryToastTone.FAVORITE_REMOVED -> ToastToneVisuals(
            icon = Icons.Rounded.StarBorder,
            accent = favoriteTokens.accent,
            badgeBackground = favoriteTokens.container.copy(alpha = if (isDark) 0.56f else 0.78f),
            actionBackground = favoriteTokens.container.copy(alpha = if (isDark) 0.68f else 0.92f),
            actionContent = favoriteTokens.content,
        )
        StationeryToastTone.SUCCESS -> ToastToneVisuals(
            icon = Icons.Rounded.Check,
            accent = scheme.secondary,
            badgeBackground = scheme.secondaryContainer.copy(alpha = if (isDark) 0.72f else 0.92f),
            actionBackground = scheme.secondaryContainer.copy(alpha = if (isDark) 0.68f else 0.92f),
            actionContent = scheme.onSecondaryContainer,
        )
        StationeryToastTone.DELETED -> ToastToneVisuals(
            icon = Icons.Rounded.DeleteOutline,
            accent = scheme.tertiary,
            badgeBackground = scheme.tertiaryContainer.copy(alpha = if (isDark) 0.68f else 0.88f),
            actionBackground = scheme.tertiaryContainer.copy(alpha = if (isDark) 0.72f else 0.92f),
            actionContent = scheme.onTertiaryContainer,
        )
        StationeryToastTone.WARNING -> ToastToneVisuals(
            icon = Icons.Rounded.ErrorOutline,
            accent = scheme.tertiary,
            badgeBackground = scheme.tertiaryContainer.copy(alpha = if (isDark) 0.68f else 0.88f),
            actionBackground = scheme.tertiaryContainer.copy(alpha = if (isDark) 0.72f else 0.92f),
            actionContent = scheme.onTertiaryContainer,
        )
        StationeryToastTone.INFO -> ToastToneVisuals(
            icon = Icons.Outlined.Info,
            accent = scheme.primary,
            badgeBackground = scheme.primaryContainer.copy(alpha = if (isDark) 0.68f else 0.90f),
            actionBackground = scheme.primaryContainer.copy(alpha = if (isDark) 0.72f else 0.92f),
            actionContent = scheme.onPrimaryContainer,
        )
    }
}

/**
 * Top-centered floating frosted toast host aligned below the system status bar.
 * Never obscures bottom controls or navigation bars; supports upward or horizontal swipe-to-dismiss.
 */
@Composable
fun StationeryToastHost(
    state: StationeryToastState,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val activeToast = state.currentToast
    var lastRenderedToast by remember { mutableStateOf<StationeryToastData?>(null) }
    if (activeToast != null) {
        lastRenderedToast = activeToast
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = activeToast != null,
            enter = AppMotion.toastEnterTransition(reducedMotion),
            exit = AppMotion.toastExitTransition(reducedMotion),
        ) {
            val toastToRender = activeToast ?: lastRenderedToast
            if (toastToRender != null) {
                StationeryToastCapsule(
                    toast = toastToRender,
                    onActionClick = { state.performAction(toastToRender) },
                    onSwipeDismiss = { state.dismiss(toastToRender.id) },
                )
            }
        }
    }
}

@Composable
private fun StationeryToastCapsule(
    toast: StationeryToastData,
    onActionClick: () -> Unit,
    onSwipeDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val visuals = toastToneVisuals(tone = toast.tone, isDark = isDark)
    val animatedAccent by animateColorAsState(
        targetValue = visuals.accent,
        animationSpec = tween(durationMillis = AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "toast_accent_color",
    )
    val animatedBadgeBg by animateColorAsState(
        targetValue = visuals.badgeBackground,
        animationSpec = tween(durationMillis = AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "toast_badge_bg",
    )

    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dismissUpThresholdPx = with(density) { 24.dp.toPx() }
    val dismissHorizontalThresholdPx = with(density) { 56.dp.toPx() }
    val maxDownPullPx = with(density) { 10.dp.toPx() }

    val reducedMotion = LocalReducedMotion.current
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val pulseScale = remember { Animatable(1f) }

    // Smoothly reset drag offsets and add a subtle tactile pulse when replaced in-place by a new toast
    LaunchedEffect(toast.id, reducedMotion) {
        launch { offsetX.snapTo(0f) }
        launch { offsetY.snapTo(0f) }
        if (reducedMotion) {
            pulseScale.snapTo(1f)
        } else {
            pulseScale.snapTo(0.975f)
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = AppMotion.snappySpring(),
            )
        }
    }

    val swipeProgress = maxOf(
        (-offsetY.value / (dismissUpThresholdPx * 2.2f)).coerceIn(0f, 1f),
        (abs(offsetX.value) / (dismissHorizontalThresholdPx * 2.2f)).coerceIn(0f, 1f),
    )

    val capsuleShape = RoundedCornerShape(24.dp)
    val surfaceColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f)
    }
    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            animatedAccent.copy(alpha = if (isDark) 0.44f else 0.34f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.70f else 0.85f),
        ),
    )
    val hasAction = !toast.actionLabel.isNullOrBlank() && toast.onAction != null

    Surface(
        shape = capsuleShape,
        color = surfaceColor,
        border = BorderStroke(0.85.dp, borderBrush),
        modifier = Modifier
            .testTag("app_toast_capsule")
            .semantics { liveRegion = LiveRegionMode.Polite }
            .graphicsLayer {
                translationX = offsetX.value
                translationY = offsetY.value
                scaleX = pulseScale.value
                scaleY = pulseScale.value
                alpha = (1f - swipeProgress * 0.65f).coerceIn(0.25f, 1f)
            }
            .shadow(
                elevation = if (isDark) 10.dp else 6.dp,
                shape = capsuleShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.16f),
            )
            .pointerInput(toast.id) {
                detectDragGestures(
                    onDragEnd = {
                        val shouldDismissUp = offsetY.value < -dismissUpThresholdPx
                        val shouldDismissHorizontal = abs(offsetX.value) > dismissHorizontalThresholdPx
                        if (shouldDismissUp || shouldDismissHorizontal) {
                            coroutineScope.launch {
                                if (shouldDismissUp) {
                                    offsetY.animateTo(
                                        targetValue = -dismissUpThresholdPx * 2.6f,
                                        animationSpec = tween(110, easing = AppMotion.EmphasizedAccelerate),
                                    )
                                } else {
                                    val sign = if (offsetX.value >= 0f) 1f else -1f
                                    offsetX.animateTo(
                                        targetValue = sign * dismissHorizontalThresholdPx * 2.8f,
                                        animationSpec = tween(110, easing = AppMotion.EmphasizedAccelerate),
                                    )
                                }
                                onSwipeDismiss()
                            }
                        } else {
                            coroutineScope.launch {
                                launch { offsetX.animateTo(0f, AppMotion.gentleSpring()) }
                                launch { offsetY.animateTo(0f, AppMotion.gentleSpring()) }
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            launch { offsetX.animateTo(0f, AppMotion.gentleSpring()) }
                            launch { offsetY.animateTo(0f, AppMotion.gentleSpring()) }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        coroutineScope.launch {
                            val nextX = offsetX.value + dragAmount.x
                            val rawNextY = offsetY.value + dragAmount.y
                            // Free upward flick; gentle rubber-band resistance when pulled downward
                            val nextY = if (rawNextY > 0f) {
                                (offsetY.value + dragAmount.y * 0.25f).coerceAtMost(maxDownPullPx)
                            } else {
                                rawNextY
                            }
                            offsetX.snapTo(nextX)
                            offsetY.snapTo(nextY)
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 148.dp, max = 352.dp)
                .defaultMinSize(minHeight = 46.dp)
                .drawBehind {
                    val glowRadius = 96.dp.toPx()
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = if (isDark) 0.18f else 0.11f),
                                Color.Transparent,
                            ),
                            center = Offset(24.dp.toPx(), size.height * 0.5f),
                            radius = glowRadius,
                        ),
                    )
                }
                .padding(
                    start = 10.dp,
                    end = if (hasAction) 6.dp else 16.dp,
                    top = if (hasAction) 0.dp else 8.dp,
                    bottom = if (hasAction) 0.dp else 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Leading semantic tinted circle badge
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(animatedBadgeBg)
                    .border(
                        width = 0.65.dp,
                        color = animatedAccent.copy(alpha = if (isDark) 0.40f else 0.26f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = visuals.icon,
                    contentDescription = null,
                    tint = animatedAccent,
                    modifier = Modifier.size(15.dp),
                )
            }

            // Message text with smooth in-place crossfade when replaced rapidly
            AnimatedContent(
                targetState = toast.message,
                transitionSpec = {
                    fadeIn(tween(150, easing = AppMotion.EmphasizedDecelerate)) togetherWith
                        fadeOut(tween(90, easing = AppMotion.EmphasizedAccelerate))
                },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = if (hasAction) 8.dp else 0.dp),
                label = "toast_message_crossfade",
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 19.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("app_toast_message"),
                )
            }

            // Optional compact Undo pill with >= 48dp accessible touch target (no redundant × button)
            if (hasAction) {
                val label = toast.actionLabel.orEmpty()
                val actionInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .pressScale(actionInteraction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = actionInteraction,
                            indication = androidx.compose.material3.ripple(),
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onActionClick()
                        }
                        .testTag("app_toast_action_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(visuals.actionBackground)
                            .border(
                                width = 0.7.dp,
                                color = animatedAccent.copy(alpha = if (isDark) 0.45f else 0.28f),
                                shape = RoundedCornerShape(999.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = visuals.actionContent,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

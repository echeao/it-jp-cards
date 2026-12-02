package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CommuteAutoPlayConfig
import com.example.model.CommuteAutoPlayPhase
import com.example.model.StudyCard
import com.example.tts.JapaneseTtsManager
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 纯函数：计算通勤盲听自动连播的起始卡片索引。
 * 若开启了 `pendingOnly` 且当前卡片已掌握，则向后查找第一张未掌握卡片（必要时从头绕回一次）。
 */
internal fun resolveInitialAutoPlayPageIndex(
    cards: List<StudyCard>,
    currentIndex: Int,
    pendingOnly: Boolean,
): Int? {
    if (cards.isEmpty()) return null
    val safeStart = currentIndex.coerceIn(0, cards.lastIndex)
    if (!pendingOnly) return safeStart
    if (!cards[safeStart].isMastered) return safeStart
    for (offset in 1 until cards.size) {
        val candidate = (safeStart + offset) % cards.size
        if (!cards[candidate].isMastered) return candidate
    }
    return null
}

/**
 * 纯函数：计算通勤盲听自动连播在完成当前卡片后应跳转的下一页索引。
 * 返回 `null` 表示已播放完毕（未开启循环，或开启了「仅待复习」但所有卡片均已掌握）。
 */
internal fun resolveNextAutoPlayPageIndex(
    cards: List<StudyCard>,
    currentIndex: Int,
    pendingOnly: Boolean,
    loopDeck: Boolean,
): Int? {
    if (cards.isEmpty()) return null
    val safeCurrent = currentIndex.coerceIn(0, cards.lastIndex)

    // 先向后扫描（不含当前页）
    for (idx in (safeCurrent + 1) until cards.size) {
        if (!pendingOnly || !cards[idx].isMastered) {
            return idx
        }
    }

    if (!loopDeck) return null

    // 开启循环：从头扫描至当前页（含当前页，支持单卡循环）
    for (idx in 0..safeCurrent) {
        if (!pendingOnly || !cards[idx].isMastered) {
            return idx
        }
    }
    return null
}

/**
 * 顶部紧凑「盲听」开关按钮（>= 48.dp 触控热区，适配普通底面与深色反色栏）。
 */
@Composable
fun CommuteAutoPlayToggleButton(
    isActive: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onInverseSurface: Boolean = false,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val containerColor = when {
        isActive && onInverseSurface -> MaterialTheme.colorScheme.primary
        isActive -> MaterialTheme.colorScheme.primaryContainer
        onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDarkSurface) 0.78f else 0.85f)
    }
    val contentColor = when {
        isActive && onInverseSurface -> MaterialTheme.colorScheme.onPrimary
        isActive -> MaterialTheme.colorScheme.onPrimaryContainer
        onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
        onInverseSurface -> MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSurface) 0.35f else 0.42f)
    }
    val toggleCd = stringResource(
        if (isActive) R.string.cd_commute_autoplay_stop else R.string.cd_commute_autoplay_start,
    )

    // 外层保留 >= 48.dp 触控热区，内层统一 32.dp 可视高度以对齐顶部工具栏其他按钮
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (isActive) StationeryHaptics.lightTap(view) else StationeryHaptics.confirm(view)
                    onToggle()
                },
            )
            .semantics { contentDescription = toggleCd }
            .testTag("commute_autoplay_toggle"),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(0.6.dp, borderColor),
            modifier = Modifier.height(32.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AnimatedContent(
                    targetState = isActive,
                    transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(110)) },
                    label = "commute_toggle_icon",
                ) { active ->
                    if (active) {
                        StationeryAudioWave(
                            isPlaying = true,
                            color = contentColor,
                            size = 14.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (isActive) R.string.commute_autoplay_active_short else R.string.commute_autoplay_short,
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 通勤盲听自动连播迷你控制条（悬浮于底部学习 Dock 上方，克制极细描边）。
 */
@Composable
fun CommuteAutoPlayControlBar(
    phase: CommuteAutoPlayPhase,
    currentRepeat: Int,
    config: CommuteAutoPlayConfig,
    onTogglePendingOnly: () -> Unit,
    onToggleRepeatCount: () -> Unit,
    onToggleLoopDeck: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val stopInteraction = remember { MutableInteractionSource() }

    val statusText = when (phase) {
        CommuteAutoPlayPhase.SPEAKING_TERM -> stringResource(R.string.commute_autoplay_phase_term)
        CommuteAutoPlayPhase.PAUSING_BETWEEN_PARTS -> stringResource(R.string.commute_autoplay_phase_pause)
        CommuteAutoPlayPhase.SPEAKING_EXAMPLE -> stringResource(R.string.commute_autoplay_phase_example)
        CommuteAutoPlayPhase.ADVANCING -> stringResource(R.string.commute_autoplay_phase_next)
        CommuteAutoPlayPhase.IDLE -> stringResource(R.string.commute_autoplay_phase_ready)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDarkSurface) 0.96f else 0.97f),
        border = BorderStroke(
            width = 0.85.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkSurface) 0.42f else 0.30f),
        ),
        tonalElevation = 1.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("commute_autoplay_bar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StationeryAudioWave(
                    isPlaying = phase == CommuteAutoPlayPhase.SPEAKING_TERM ||
                        phase == CommuteAutoPlayPhase.SPEAKING_EXAMPLE,
                    color = MaterialTheme.colorScheme.primary,
                    size = 16.dp,
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (config.safeRepeatPerCard > 1) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = "${currentRepeat.coerceIn(1, config.safeRepeatPerCard)}/${config.safeRepeatPerCard}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Surface(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onStop()
                    },
                    interactionSource = stopInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(stopInteraction, pressedScale = 0.92f)
                        .testTag("commute_autoplay_stop_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.cd_commute_autoplay_stop),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.commute_autoplay_stop),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CommuteOptionPill(
                    label = stringResource(R.string.commute_option_pending_only),
                    selected = config.pendingOnly,
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onTogglePendingOnly()
                    },
                    tag = "commute_autoplay_pending_chip",
                )

                CommuteOptionPill(
                    label = stringResource(
                        if (config.safeRepeatPerCard >= 2) {
                            R.string.commute_option_repeat_2x
                        } else {
                            R.string.commute_option_repeat_1x
                        },
                    ),
                    selected = config.safeRepeatPerCard >= 2,
                    leadingIcon = Icons.Rounded.Repeat,
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onToggleRepeatCount()
                    },
                    tag = "commute_autoplay_repeat_chip",
                )

                CommuteOptionPill(
                    label = stringResource(R.string.commute_option_loop_deck),
                    selected = config.loopDeck,
                    leadingIcon = Icons.Rounded.Loop,
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onToggleLoopDeck()
                    },
                    tag = "commute_autoplay_loop_chip",
                )
            }
        }
    }
}

@Composable
private fun CommuteOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fgColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .pressScale(interactionSource, pressedScale = 0.94f)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * 通勤盲听自动连播协调副作用：
 * - 串联朗读「词条 -> 短停顿 -> 例句（若非空）-> 复读（1x/2x）-> 自动翻页」；
 * - 用户手动滑动 Pager、切离页面或系统抢占音频焦点时立即暂停；
 * - 严格复用 `JapaneseTtsManager.speakAndAwaitCompletion`，零重复音频通道。
 */
@Composable
fun CommuteAutoPlayCoordinatorEffect(
    isActive: Boolean,
    cards: List<StudyCard>,
    pagerState: PagerState,
    config: CommuteAutoPlayConfig,
    ttsManager: JapaneseTtsManager?,
    onPhaseChanged: (CommuteAutoPlayPhase, Int) -> Unit,
    onStopAutoPlay: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
) {
    val latestCards by rememberUpdatedState(cards)
    val latestConfig by rememberUpdatedState(config)
    val latestOnPhaseChanged by rememberUpdatedState(onPhaseChanged)
    val latestOnStop by rememberUpdatedState(onStopAutoPlay)
    val latestOnFeedback by rememberUpdatedState(onFeedbackMessage)
    val finishedMsg = stringResource(R.string.toast_commute_autoplay_finished)
    val allMasteredMsg = stringResource(R.string.toast_commute_autoplay_all_mastered)
    val focusLostMsg = stringResource(R.string.toast_commute_autoplay_audio_focus_lost)

    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // 监听音频焦点丢失事件（如接听电话、导航播报、其他音乐 App 启动），立即礼貌暂停
    LaunchedEffect(ttsManager, isActive) {
        val manager = ttsManager ?: return@LaunchedEffect
        if (!isActive) return@LaunchedEffect
        manager.audioFocusLostEvents.collect {
            latestOnStop()
            latestOnFeedback(focusLostMsg)
        }
    }

    // 用户手势拖动或手动翻页时立刻暂停自动连播，避免跟手势打架
    LaunchedEffect(pagerState, isActive) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling && !isProgrammaticScroll) {
                    ttsManager?.stop()
                    latestOnStop()
                }
            }
    }

    // 离开当前屏幕或销毁组件时自动停止连播并释放音频焦点
    DisposableEffect(ttsManager) {
        onDispose {
            if (isActive) {
                ttsManager?.stop()
                latestOnStop()
            }
        }
    }

    LaunchedEffect(isActive, ttsManager) {
        if (!isActive) {
            latestOnPhaseChanged(CommuteAutoPlayPhase.IDLE, 1)
            return@LaunchedEffect
        }
        val manager = ttsManager
        if (manager == null || latestCards.isEmpty()) {
            latestOnStop()
            return@LaunchedEffect
        }

        try {
            val initialIndex = resolveInitialAutoPlayPageIndex(
                cards = latestCards,
                currentIndex = pagerState.currentPage,
                pendingOnly = latestConfig.pendingOnly,
            )
            if (initialIndex == null) {
                latestOnFeedback(allMasteredMsg)
                latestOnStop()
                return@LaunchedEffect
            }
            if (initialIndex != pagerState.currentPage) {
                isProgrammaticScroll = true
                try {
                    pagerState.animateScrollToPage(initialIndex)
                } finally {
                    isProgrammaticScroll = false
                }
            }

            while (true) {
                val deck = latestCards
                if (deck.isEmpty()) {
                    latestOnStop()
                    break
                }
                val pageIndex = pagerState.currentPage.coerceIn(0, deck.lastIndex)
                val currentCard = deck[pageIndex]
                val repeatTarget = latestConfig.safeRepeatPerCard

                var interrupted = false
                for (rep in 1..repeatTarget) {
                    latestOnPhaseChanged(CommuteAutoPlayPhase.SPEAKING_TERM, rep)
                    val termOk = manager.speakAndAwaitCompletion(currentCard.targetTerm)
                    if (!termOk) {
                        interrupted = true
                        break
                    }

                    val exampleText = currentCard.exampleSentence.trim()
                    if (exampleText.isNotEmpty()) {
                        latestOnPhaseChanged(CommuteAutoPlayPhase.PAUSING_BETWEEN_PARTS, rep)
                        delay(420L)
                        latestOnPhaseChanged(CommuteAutoPlayPhase.SPEAKING_EXAMPLE, rep)
                        val exampleOk = manager.speakAndAwaitCompletion(exampleText)
                        if (!exampleOk) {
                            interrupted = true
                            break
                        }
                    }

                    if (rep < repeatTarget) {
                        latestOnPhaseChanged(CommuteAutoPlayPhase.PAUSING_BETWEEN_PARTS, rep)
                        delay(540L)
                    }
                }

                if (interrupted) {
                    latestOnStop()
                    break
                }

                latestOnPhaseChanged(CommuteAutoPlayPhase.ADVANCING, repeatTarget)
                delay(780L)

                val nextDeck = latestCards
                val nextIndex = resolveNextAutoPlayPageIndex(
                    cards = nextDeck,
                    currentIndex = pagerState.currentPage,
                    pendingOnly = latestConfig.pendingOnly,
                    loopDeck = latestConfig.loopDeck,
                )
                if (nextIndex == null) {
                    latestOnFeedback(finishedMsg)
                    latestOnStop()
                    break
                }

                if (nextIndex != pagerState.currentPage) {
                    isProgrammaticScroll = true
                    try {
                        pagerState.animateScrollToPage(nextIndex)
                    } finally {
                        isProgrammaticScroll = false
                    }
                    delay(260L)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            latestOnPhaseChanged(CommuteAutoPlayPhase.IDLE, 1)
        }
    }
}

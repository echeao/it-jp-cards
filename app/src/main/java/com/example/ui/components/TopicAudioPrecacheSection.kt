package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioPackPrecacheProgress
import com.example.model.ExpansionTopicPackIds
import com.example.model.GeminiTtsVoice
import com.example.model.TopicAudioPackSummary
import com.example.ui.theme.JetBrainsMonoFontFamily

@StringRes
fun topicPackTitleRes(packId: String): Int = when (packId) {
    ExpansionTopicPackIds.SRE_INCIDENT_SECURITY -> R.string.topic_pack_01_title
    ExpansionTopicPackIds.KATAKANA_TRAPS -> R.string.topic_pack_02_title
    ExpansionTopicPackIds.QA_UAT_RELEASE -> R.string.topic_pack_03_title
    ExpansionTopicPackIds.COLLOCATIONS_GRAMMAR -> R.string.topic_pack_04_title
    ExpansionTopicPackIds.NEGOTIATION_SES -> R.string.topic_pack_05_title
    else -> R.string.topic_pack_default_title
}

@StringRes
fun topicPackSubtitleRes(packId: String): Int = when (packId) {
    ExpansionTopicPackIds.SRE_INCIDENT_SECURITY -> R.string.topic_pack_01_subtitle
    ExpansionTopicPackIds.KATAKANA_TRAPS -> R.string.topic_pack_02_subtitle
    ExpansionTopicPackIds.QA_UAT_RELEASE -> R.string.topic_pack_03_subtitle
    ExpansionTopicPackIds.COLLOCATIONS_GRAMMAR -> R.string.topic_pack_04_subtitle
    ExpansionTopicPackIds.NEGOTIATION_SES -> R.string.topic_pack_05_subtitle
    else -> R.string.topic_pack_default_subtitle
}

/**
 * 方案 B：5 个后增 N2-N1 专题包按需预缓 Gemini 真人语音卡片。
 * 复用在「设置 → 高级与数据维护」以及「词库浏览器」底部弹窗中。
 */
@Composable
fun TopicAudioPrecacheCard(
    packs: List<TopicAudioPackSummary>,
    isLoadingPacks: Boolean,
    activeProgress: AudioPackPrecacheProgress?,
    geminiVoice: GeminiTtsVoice,
    isOnline: Boolean,
    isApiConfigured: Boolean,
    onRefreshCoverage: () -> Unit,
    onStartPrecachePack: (String) -> Unit,
    onCancelPrecache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val totalClips = packs.sumOf { it.totalClips }
    val coveredClips = packs.sumOf { it.coveredClips }
    val totalCards = packs.sumOf { it.cardCount }

    SettingsGroupCard(
        modifier = modifier.testTag("topic_audio_precache_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.topic_precache_card_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (totalClips > 0) {
                            stringResource(
                                R.string.topic_precache_summary_line,
                                totalCards,
                                coveredClips,
                                totalClips,
                                geminiVoice.voiceName,
                            )
                        } else {
                            stringResource(R.string.topic_precache_loading_summary)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onRefreshCoverage()
                    },
                    enabled = !isLoadingPacks && activeProgress == null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_topic_precache_button"),
                ) {
                    if (isLoadingPacks) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_topic_audio_coverage),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.topic_precache_policy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!isApiConfigured) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.topic_precache_need_key_banner),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            if (activeProgress != null) {
                val stopInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (isDarkSurface) 0.42f else 0.52f,
                    ),
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topic_precache_active_banner"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.topic_precache_running_title,
                                        stringResource(topicPackTitleRes(activeProgress.packId)),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.topic_precache_running_detail,
                                        activeProgress.completedClips,
                                        activeProgress.totalClips,
                                        activeProgress.currentTerm,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Surface(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onCancelPrecache()
                                },
                                enabled = !activeProgress.isCancelling,
                                interactionSource = stopInteraction,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .pressScale(stopInteraction, pressedScale = 0.93f)
                                    .testTag("cancel_precache_pack_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = stringResource(R.string.cd_cancel_precache),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.topic_precache_stop_action),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        MasteryProgressHairline(
                            progress = activeProgress.progressFraction,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        packs.forEachIndexed { index, pack ->
            if (index > 0 || packs.isNotEmpty()) {
                SettingsInsetDivider()
            }
            TopicAudioPackRow(
                pack = pack,
                isThisPackRunning = activeProgress?.packId == pack.packId,
                isAnyPackRunning = activeProgress != null,
                canStart = isOnline && isApiConfigured && activeProgress == null && !pack.isFullyCovered,
                onStartClick = {
                    StationeryHaptics.confirm(view)
                    onStartPrecachePack(pack.packId)
                },
            )
        }
    }
}

@Composable
private fun TopicAudioPackRow(
    pack: TopicAudioPackSummary,
    isThisPackRunning: Boolean,
    isAnyPackRunning: Boolean,
    canStart: Boolean,
    onStartClick: () -> Unit,
) {
    val btnInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(topicPackTitleRes(pack.packId)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = stringResource(R.string.topic_pack_card_count_badge, pack.cardCount),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                    )
                }
            }

            Text(
                text = stringResource(topicPackSubtitleRes(pack.packId)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MasteryProgressHairline(
                    progress = pack.coverageRatio,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${pack.coveredClips}/${pack.totalClips}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                    ),
                    color = if (pack.isFullyCovered) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (pack.isFullyCovered) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("precache_pack_button_${pack.packId}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.topic_precache_done_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        } else {
            FilledTonalButton(
                onClick = onStartClick,
                enabled = canStart,
                interactionSource = btnInteraction,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .pressScale(btnInteraction, pressedScale = 0.95f)
                    .testTag("precache_pack_button_${pack.packId}"),
            ) {
                if (isThisPackRunning) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.topic_precache_running_short),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (isAnyPackRunning) R.string.topic_precache_wait_short else R.string.topic_precache_start_action,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicAudioPrecacheBottomSheet(
    packs: List<TopicAudioPackSummary>,
    isLoadingPacks: Boolean,
    activeProgress: AudioPackPrecacheProgress?,
    geminiVoice: GeminiTtsVoice,
    isOnline: Boolean,
    isApiConfigured: Boolean,
    onRefreshCoverage: () -> Unit,
    onStartPrecachePack: (String) -> Unit,
    onCancelPrecache: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("topic_audio_precache_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TopicAudioPrecacheCard(
                packs = packs,
                isLoadingPacks = isLoadingPacks,
                activeProgress = activeProgress,
                geminiVoice = geminiVoice,
                isOnline = isOnline,
                isApiConfigured = isApiConfigured,
                onRefreshCoverage = onRefreshCoverage,
                onStartPrecachePack = onStartPrecachePack,
                onCancelPrecache = onCancelPrecache,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

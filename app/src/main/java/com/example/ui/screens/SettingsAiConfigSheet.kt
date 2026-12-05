package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppLocaleManager
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AiQuotaStatusLevel
import com.example.model.GeminiModelDescriptor
import com.example.model.GeminiModelOptions
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.formatMixedMonoText
import com.example.ui.components.pressScale
import com.example.ui.components.stationeryOutlinedTextFieldColors
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens

@Composable
internal fun quotaStatusAccentColor(level: AiQuotaStatusLevel): Color {
    val favoriteTokens = favoriteColorTokens()
    return when (level) {
        AiQuotaStatusLevel.HEALTHY -> MaterialTheme.colorScheme.secondary
        AiQuotaStatusLevel.LOW -> favoriteTokens.accent
        AiQuotaStatusLevel.EXHAUSTED -> MaterialTheme.colorScheme.tertiary
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsAiConfigSheetContent(
    savedApiKey: String,
    savedModelName: String,
    apiKeyDraft: String,
    modelDraft: String,
    isOnline: Boolean,
    liveAvailableModels: List<GeminiModelDescriptor>,
    isFetchingModels: Boolean,
    quotaForModel: (String) -> AiModelQuotaSnapshot,
    onApiKeyDraftChange: (String) -> Unit,
    onModelDraftChange: (String) -> Unit,
    onFetchLiveModels: (String) -> Unit,
    onUpdateModelDailyLimit: (modelId: String, dailyLimit: Int?) -> Unit,
    onCalibrateModelUsedCount: (modelId: String, usedCount: Int) -> Unit,
    onSaveClick: () -> Unit,
) {
    val view = LocalView.current
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    val mergedModels = remember(liveAvailableModels) {
        val map = linkedMapOf<String, GeminiModelDescriptor>()
        liveAvailableModels.forEach { live ->
            map.putIfAbsent(live.id, live)
        }
        GeminiModelOptions.supportedModels.forEach { preset ->
            map.putIfAbsent(
                preset,
                GeminiModelDescriptor(
                    id = preset,
                    displayName = "",
                    isFromLiveApi = false,
                ),
            )
        }
        map.values.toList()
    }

    val knownModelIds = remember(mergedModels) { mergedModels.map { it.id }.toSet() }
    var isCustomModelMode by remember(savedModelName, knownModelIds) {
        mutableStateOf(savedModelName !in knownModelIds)
    }

    val effectiveDraftModel = GeminiModelOptions.sanitizeModelName(modelDraft)
    val activeQuota = quotaForModel(effectiveDraftModel)
    val hasUnsavedApiChanges = apiKeyDraft.trim() != savedApiKey.trim() ||
        effectiveDraftModel != savedModelName

    SettingsSheetContainer(
        title = stringResource(R.string.settings_row_ai_engine),
        modifier = Modifier.testTag("ai_config_sheet_content"),
    ) {
        OutlinedTextField(
            value = apiKeyDraft,
            onValueChange = onApiKeyDraftChange,
            label = { Text(stringResource(R.string.settings_ai_key_label)) },
            placeholder = { Text(stringResource(R.string.settings_ai_key_placeholder_full)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = stationeryOutlinedTextFieldColors(),
            visualTransformation = if (showApiKey) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = { showApiKey = !showApiKey },
                    modifier = Modifier.testTag("toggle_api_key_visibility_button"),
                ) {
                    Icon(
                        imageVector = if (showApiKey) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("api_key_input"),
        )

        // Model selector header + one-tap live sync button
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_ai_model_section),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (liveAvailableModels.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_ai_synced_badge, liveAvailableModels.size),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                    .testTag("live_models_synced_badge"),
                            )
                        }
                    }
                }

                val fetchInteraction = remember { MutableInteractionSource() }
                val canFetch = !isFetchingModels && apiKeyDraft.trim().isNotEmpty() && isOnline
                val fetchCd = stringResource(R.string.cd_fetch_live_models)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(fetchInteraction, pressedScale = 0.94f, enabled = canFetch)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = fetchInteraction,
                            indication = null,
                            enabled = !isFetchingModels,
                            role = Role.Button,
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onFetchLiveModels(apiKeyDraft)
                            },
                        )
                        .semantics { contentDescription = fetchCd }
                        .testTag("fetch_live_models_button"),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (canFetch) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        contentColor = if (canFetch) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = if (canFetch) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.8.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = if (isFetchingModels) {
                                    stringResource(R.string.settings_ai_sync_models_loading)
                                } else {
                                    stringResource(R.string.settings_ai_fetch_models)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            val dropdownLabel = if (isCustomModelMode) {
                stringResource(R.string.settings_ai_custom_model_id)
            } else {
                val matched = mergedModels.firstOrNull { it.id == modelDraft }
                val badge = stringResource(AppLocaleManager.modelBadgeRes(modelDraft))
                val liveTag = if (matched?.isFromLiveApi == true) {
                    stringResource(R.string.settings_ai_live_prefix)
                } else {
                    ""
                }
                if (badge.isNotBlank()) "$modelDraft（$liveTag$badge）" else modelDraft
            }

            ExposedDropdownMenuBox(
                expanded = modelDropdownExpanded,
                onExpandedChange = { modelDropdownExpanded = !modelDropdownExpanded },
            ) {
                OutlinedTextField(
                    value = dropdownLabel,
                    onValueChange = {},
                    readOnly = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = stationeryOutlinedTextFieldColors(),
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(
                            expanded = modelDropdownExpanded,
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                    ),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("model_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = modelDropdownExpanded,
                    onDismissRequest = { modelDropdownExpanded = false },
                ) {
                    mergedModels.forEach { descriptor ->
                        val badge = stringResource(AppLocaleManager.modelBadgeRes(descriptor.id))
                        val rpdHint = GeminiModelOptions.defaultFreeTierRpd(descriptor.id)
                        val profile = GeminiModelOptions.resolveBatchProfile(descriptor.id, mergedModels)
                        val batchCapText = stringResource(
                            R.string.settings_ai_batch_cap_hint,
                            profile.maxBatchCount,
                        )
                        val tokenBadge = GeminiModelOptions.formatOutputTokenBadge(descriptor.outputTokenLimit)
                        val livePrefix = if (descriptor.isFromLiveApi) {
                            stringResource(R.string.settings_ai_live_prefix)
                        } else {
                            ""
                        }
                        val rpdText = stringResource(R.string.settings_ai_rpd_hint, rpdHint)
                        val metaLine = buildString {
                            append(livePrefix)
                            append(badge)
                            append(" · ")
                            append(batchCapText)
                            if (tokenBadge.isNotEmpty()) {
                                append(" · ")
                                append(tokenBadge)
                            }
                            append(" · ")
                            append(rpdText)
                        }
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = descriptor.id,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = if (descriptor.id == modelDraft) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                            ),
                                            color = if (descriptor.id == modelDraft) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = metaLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                isCustomModelMode = false
                                onModelDraftChange(descriptor.id)
                                modelDropdownExpanded = false
                            },
                            modifier = Modifier.testTag("model_option_${descriptor.id}"),
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.settings_ai_custom_model_option),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        onClick = {
                            isCustomModelMode = true
                            modelDropdownExpanded = false
                        },
                        modifier = Modifier.testTag("model_option_custom"),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isCustomModelMode,
            enter = fadeIn(tween(AppMotion.DURATION_FAST)) +
                expandVertically(tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(120)) +
                shrinkVertically(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedAccelerate)),
        ) {
            OutlinedTextField(
                value = modelDraft,
                onValueChange = onModelDraftChange,
                label = { Text(stringResource(R.string.settings_ai_custom_model_id)) },
                placeholder = { Text(stringResource(R.string.settings_ai_model_placeholder)) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                ),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_model_input"),
            )
        }

        // Daily Free-Tier Quota Summary & Calibration Card
        AiQuotaSummaryCard(
            snapshot = activeQuota,
            onUpdateDailyLimit = { newLimit ->
                onUpdateModelDailyLimit(effectiveDraftModel, newLimit)
            },
            onCalibrateUsedCount = { used ->
                onCalibrateModelUsedCount(effectiveDraftModel, used)
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(R.string.settings_ai_local_only_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val saveInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                StationeryHaptics.confirm(view)
                onSaveClick()
            },
            interactionSource = saveInteraction,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pressScale(saveInteraction, pressedScale = 0.97f)
                .testTag("save_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Save,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (hasUnsavedApiChanges) {
                    stringResource(R.string.settings_ai_save_button)
                } else {
                    stringResource(R.string.settings_ai_confirm_button)
                },
            )
        }
    }
}

@Composable
private fun AiQuotaSummaryCard(
    snapshot: AiModelQuotaSnapshot,
    onUpdateDailyLimit: (Int?) -> Unit,
    onCalibrateUsedCount: (Int) -> Unit,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var isEditorExpanded by rememberSaveable(snapshot.modelId) { mutableStateOf(false) }
    var customLimitInput by remember(snapshot.modelId, snapshot.dailyLimit) {
        mutableStateOf(snapshot.dailyLimit.toString())
    }

    LaunchedEffect(snapshot.dailyLimit) {
        customLimitInput = snapshot.dailyLimit.toString()
    }

    val accentColor by animateColorAsState(
        targetValue = quotaStatusAccentColor(snapshot.statusLevel),
        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
        label = "ai_quota_accent",
    )
    val animatedProgress by animateFloatAsState(
        targetValue = snapshot.usageRatio.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) {
            tween(AppMotion.DURATION_INSTANT)
        } else {
            tween(AppMotion.DURATION_MEDIUM, easing = AppMotion.EmphasizedDecelerate)
        },
        label = "ai_quota_progress",
    )

    val containerColor = when (snapshot.statusLevel) {
        AiQuotaStatusLevel.EXHAUSTED -> MaterialTheme.colorScheme.tertiaryContainer.copy(
            alpha = if (isDark) 0.32f else 0.42f,
        )
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when (snapshot.statusLevel) {
        AiQuotaStatusLevel.EXHAUSTED -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
        AiQuotaStatusLevel.LOW -> accentColor.copy(alpha = 0.32f)
        AiQuotaStatusLevel.HEALTHY -> MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = if (isDark) 0.38f else 0.52f,
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(0.85.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_quota_summary_card"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                    Text(
                        text = if (snapshot.isCustomLimit) {
                            stringResource(R.string.settings_ai_quota_custom_title)
                        } else {
                            stringResource(R.string.settings_ai_quota_ref_title)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val remainingLabel = stringResource(
                        R.string.settings_ai_quota_remaining_fmt,
                        snapshot.remainingToday,
                        snapshot.dailyLimit,
                    )
                    Text(
                        text = remember(remainingLabel) {
                            formatMixedMonoText(remainingLabel, monoFontSize = 12.sp)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = accentColor,
                        modifier = Modifier.testTag("ai_quota_remaining_text"),
                    )

                    val editInteraction = remember { MutableInteractionSource() }
                    val editCd = stringResource(R.string.cd_toggle_quota_editor)
                    Surface(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            isEditorExpanded = !isEditorExpanded
                        },
                        interactionSource = editInteraction,
                        shape = RoundedCornerShape(8.dp),
                        color = if (isEditorExpanded) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .pressScale(editInteraction, pressedScale = 0.94f)
                            .semantics { contentDescription = editCd }
                            .testTag("ai_quota_edit_toggle_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (isEditorExpanded) {
                                    stringResource(R.string.settings_ai_quota_collapse_short)
                                } else {
                                    stringResource(R.string.settings_ai_quota_adjust_short)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // 3dp progress hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val usedModelText = if (snapshot.hitRateLimitToday) {
                    stringResource(R.string.settings_ai_quota_hit_429_hint)
                } else {
                    stringResource(
                        R.string.settings_ai_quota_used_model_fmt,
                        snapshot.usedToday,
                        GeminiModelOptions.shortDisplayName(snapshot.modelId),
                    )
                }
                Text(
                    text = remember(usedModelText) {
                        formatMixedMonoText(usedModelText, monoFontSize = 11.sp)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                    ),
                    color = if (snapshot.hitRateLimitToday) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_ai_quota_pt_reset),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                    ),
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }

            // Collapsible Limit & Used-Count Calibration Editor
            AnimatedVisibility(
                visible = isEditorExpanded,
                enter = fadeIn(tween(AppMotion.DURATION_FAST, easing = AppMotion.EmphasizedDecelerate)) +
                    expandVertically(tween(220, easing = AppMotion.EmphasizedDecelerate)),
                exit = fadeOut(tween(120, easing = AppMotion.EmphasizedAccelerate)) +
                    shrinkVertically(tween(180, easing = AppMotion.EmphasizedAccelerate)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("ai_quota_editor_panel"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f),
                    )

                    Text(
                        text = stringResource(R.string.settings_ai_quota_presets_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GeminiModelOptions.quickQuotaLimitPresets.forEach { preset ->
                            val isSelected = snapshot.dailyLimit == preset
                            val chipInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onUpdateDailyLimit(preset)
                                },
                                interactionSource = chipInteraction,
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 0.9.dp else 0.6.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .pressScale(chipInteraction, pressedScale = 0.94f)
                                    .testTag("ai_quota_preset_$preset"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$preset",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customLimitInput,
                            onValueChange = { raw ->
                                customLimitInput = raw.filter { it.isDigit() }.take(5)
                            },
                            label = { Text(stringResource(R.string.settings_ai_quota_custom_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = stationeryOutlinedTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_quota_custom_limit_input"),
                        )
                        val parsedLimit = customLimitInput.toIntOrNull()
                        FilledTonalButton(
                            onClick = {
                                if (parsedLimit != null && parsedLimit > 0) {
                                    StationeryHaptics.confirm(view)
                                    onUpdateDailyLimit(parsedLimit)
                                }
                            },
                            enabled = parsedLimit != null && parsedLimit > 0 && parsedLimit != snapshot.dailyLimit,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_quota_apply_limit_button"),
                        ) {
                            Text(stringResource(R.string.settings_ai_quota_apply))
                        }
                    }

                    // Calibration actions: reset used count / restore reference limit
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onCalibrateUsedCount(0)
                            },
                            enabled = snapshot.usedToday > 0 || snapshot.hitRateLimitToday,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_quota_reset_used_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.settings_ai_quota_reset_used))
                        }

                        if (snapshot.isCustomLimit) {
                            TextButton(
                                onClick = {
                                    StationeryHaptics.lightTap(view)
                                    onUpdateDailyLimit(null)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_quota_restore_default_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    stringResource(
                                        R.string.settings_ai_quota_restore_default,
                                        snapshot.defaultReferenceLimit,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

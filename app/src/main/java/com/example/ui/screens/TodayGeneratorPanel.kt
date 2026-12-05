package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteSearch
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.annotation.StringRes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.displayNameRes
import com.example.model.AiModelQuotaSnapshot
import com.example.model.AiQuotaStatusLevel
import com.example.model.GeminiModelOptions
import com.example.model.StudyScenario
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySegmentedControl
import com.example.ui.components.pressScale
import com.example.ui.components.stationeryOutlinedButtonBorder
import com.example.ui.components.stationeryOutlinedTextFieldColors
import com.example.ui.theme.AppMotion
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.favoriteColorTokens
import com.example.ui.theme.scenarioColorTokensFor

private enum class GeneratorPanelMode(@StringRes val labelRes: Int) {
    OFFLINE_DRAW(R.string.generator_mode_offline),
    PASTE_ANALYZE(R.string.generator_mode_paste),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeneratorBottomSheet(
    selectedScenario: StudyScenario,
    batchCount: Int,
    batchOptions: List<Int> = GeminiModelOptions.batchCounts,
    modelTierLabel: String = "",
    maxPasteExtractCards: Int = 12,
    isGenerating: Boolean,
    isOnline: Boolean,
    hasApiKey: Boolean,
    modelName: String,
    currentModelQuota: AiModelQuotaSnapshot,
    prefetchQueueCount: Int,
    availableCustomDeckCount: Int,
    availableBuiltInCount: Int,
    pasteSourceText: String,
    autoFavoritePastedCards: Boolean,
    pasteModeRequestVersion: Int,
    offlineDrawModeRequestVersion: Int = 0,
    onSelectScenario: (StudyScenario) -> Unit,
    onSelectBatchCount: (Int) -> Unit,
    onUpdatePasteSourceText: (String) -> Unit,
    onSetAutoFavoritePastedCards: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onExtractFromPastedText: () -> Unit,
    onPickImageForExtraction: () -> Unit = {},
    onDrawOffline: () -> Unit,
    onOpenDeckBrowser: () -> Unit,
    onGoToSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var scenarioMenuExpanded by remember { mutableStateOf(false) }
    var panelMode by rememberSaveable { mutableStateOf(GeneratorPanelMode.OFFLINE_DRAW) }
    val totalOfflineAvailable = prefetchQueueCount + availableCustomDeckCount + availableBuiltInCount
    val favoriteColors = favoriteColorTokens()

    LaunchedEffect(pasteModeRequestVersion) {
        if (pasteModeRequestVersion > 0) {
            panelMode = GeneratorPanelMode.PASTE_ANALYZE
        }
    }

    LaunchedEffect(offlineDrawModeRequestVersion) {
        if (offlineDrawModeRequestVersion > 0) {
            panelMode = GeneratorPanelMode.OFFLINE_DRAW
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SettingsSheetContainer(
            title = stringResource(R.string.generator_sheet_title),
            trailingAction = {
                val deckBtnInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        StationeryHaptics.lightTap(view)
                        onDismiss()
                        onOpenDeckBrowser()
                    },
                    interactionSource = deckBtnInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressScale(deckBtnInteraction, pressedScale = 0.94f)
                        .testTag("today_open_deck_browser_button"),
                ) {
                    Text(
                        text = stringResource(R.string.generator_open_deck_cta),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generator_panel"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                StationerySegmentedControl(
                    options = GeneratorPanelMode.entries,
                    selectedOption = panelMode,
                    labelFor = { context.getString(it.labelRes) },
                    tagFor = { "generator_mode_${it.name.lowercase()}" },
                    onSelect = { if (!isGenerating) panelMode = it },
                    modifier = Modifier.testTag("generator_mode_segmented"),
                )

                AnimatedContent(
                    targetState = panelMode,
                    transitionSpec = {
                        AppMotion.hierarchicalTransform(
                            isForward = targetState.ordinal >= initialState.ordinal,
                            reducedMotion = reducedMotion,
                        )
                    },
                    modifier = Modifier.clipToBounds(),
                    label = "generator_mode_content",
                ) { mode ->
                    when (mode) {
                        GeneratorPanelMode.OFFLINE_DRAW -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // 与下方「抽取张数」同构的和纸段标 + 柔和细描边选择胶囊，彻底取代原生硬边框 OutlinedTextField
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.generator_scenario_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val isDarkSheet = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                                    val scenarioDotColor = if (selectedScenario == StudyScenario.MIXED) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        scenarioColorTokensFor(selectedScenario.displayName).accent
                                    }
                                    val chevronAngle by animateFloatAsState(
                                        targetValue = if (scenarioMenuExpanded) 180f else 0f,
                                        animationSpec = tween(AppMotion.DURATION_FAST, easing = AppMotion.StandardEasing),
                                        label = "scenario_dropdown_chevron",
                                    )
                                    ExposedDropdownMenuBox(
                                        expanded = scenarioMenuExpanded,
                                        onExpandedChange = {
                                            if (!isGenerating) scenarioMenuExpanded = !scenarioMenuExpanded
                                        },
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(
                                                alpha = if (isDarkSheet) 0.78f else 0.92f,
                                            ),
                                            border = BorderStroke(
                                                width = if (scenarioMenuExpanded) 1.1.dp else 0.85.dp,
                                                color = if (scenarioMenuExpanded) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(
                                                        alpha = if (isDarkSheet) 0.42f else 0.62f,
                                                    )
                                                },
                                            ),
                                            modifier = Modifier
                                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("scenario_dropdown"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(scenarioDotColor),
                                                )
                                                Text(
                                                    text = stringResource(selectedScenario.displayNameRes()),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .graphicsLayer { rotationZ = chevronAngle },
                                                )
                                            }
                                        }
                                        ExposedDropdownMenu(
                                            expanded = scenarioMenuExpanded,
                                            onDismissRequest = { scenarioMenuExpanded = false },
                                        ) {
                                            StudyScenario.entries.forEach { scenario ->
                                                val itemDotColor = if (scenario == StudyScenario.MIXED) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    scenarioColorTokensFor(scenario.displayName).accent
                                                }
                                                DropdownMenuItem(
                                                    leadingIcon = {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(CircleShape)
                                                                .background(itemDotColor),
                                                        )
                                                    },
                                                    text = {
                                                        Text(
                                                            text = stringResource(scenario.displayNameRes()),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                        )
                                                    },
                                                    onClick = {
                                                        onSelectScenario(scenario)
                                                        scenarioMenuExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.generator_batch_count_label),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val inventoryLabel = when {
                                            availableCustomDeckCount > 0 && prefetchQueueCount > 0 -> stringResource(
                                                R.string.generator_inventory_custom_builtin_prefetch,
                                                totalOfflineAvailable,
                                                availableCustomDeckCount,
                                                availableBuiltInCount,
                                                prefetchQueueCount,
                                            )
                                            availableCustomDeckCount > 0 -> stringResource(
                                                R.string.generator_inventory_custom_builtin,
                                                totalOfflineAvailable,
                                                availableCustomDeckCount,
                                                availableBuiltInCount,
                                            )
                                            prefetchQueueCount > 0 -> stringResource(
                                                R.string.generator_inventory_builtin_prefetch,
                                                totalOfflineAvailable,
                                                availableBuiltInCount,
                                                prefetchQueueCount,
                                            )
                                            else -> stringResource(
                                                R.string.generator_inventory_base,
                                                totalOfflineAvailable,
                                            )
                                        }
                                        Text(
                                            text = inventoryLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    val resolvedBatchOptions = batchOptions.ifEmpty { GeminiModelOptions.batchCounts }
                                    StationerySegmentedControl(
                                        options = resolvedBatchOptions,
                                        selectedOption = batchCount,
                                        labelFor = { context.getString(R.string.unit_cards, it) },
                                        tagFor = { "batch_count_$it" },
                                        onSelect = { if (!isGenerating) onSelectBatchCount(it) },
                                        modifier = Modifier.testTag("batch_count_segmented"),
                                    )
                                    if (hasApiKey && modelTierLabel.isNotBlank()) {
                                        val maxCap = resolvedBatchOptions.maxOrNull() ?: batchCount
                                        Text(
                                            text = stringResource(
                                                R.string.generator_batch_tier_hint,
                                                modelTierLabel,
                                                maxCap,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("generator_batch_tier_hint"),
                                        )
                                    }
                                }

                                val offlineDrawInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onDrawOffline()
                                    },
                                    enabled = !isGenerating && totalOfflineAvailable > 0,
                                    interactionSource = offlineDrawInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(
                                            offlineDrawInteraction,
                                            pressedScale = 0.97f,
                                            enabled = !isGenerating && totalOfflineAvailable > 0,
                                        )
                                        .testTag("offline_draw_primary_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OfflineBolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (totalOfflineAvailable > 0) {
                                            stringResource(R.string.generator_offline_draw_cta, batchCount)
                                        } else {
                                            stringResource(R.string.generator_offline_empty_cta)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                if (isOnline) {
                                    val aiGenInteraction = remember { MutableInteractionSource() }
                                    val shortModel = GeminiModelOptions.shortDisplayName(modelName)
                                    OutlinedButton(
                                        onClick = {
                                            StationeryHaptics.lightTap(view)
                                            if (hasApiKey) {
                                                onGenerate()
                                            } else {
                                                onDismiss()
                                                onGoToSettings()
                                            }
                                        },
                                        enabled = !isGenerating,
                                        interactionSource = aiGenInteraction,
                                        shape = RoundedCornerShape(14.dp),
                                        border = stationeryOutlinedButtonBorder(MaterialTheme.colorScheme.primary),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .pressScale(
                                                aiGenInteraction,
                                                pressedScale = 0.97f,
                                                enabled = !isGenerating,
                                            )
                                            .testTag("generate_cards_button"),
                                    ) {
                                        if (isGenerating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(15.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(stringResource(R.string.generator_generating_short))
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            val overflowCount = (batchCount - GeminiModelOptions.TODAY_AI_IMMEDIATE_LIMIT)
                                                .coerceAtLeast(0)
                                            Text(
                                                text = when {
                                                    !hasApiKey -> stringResource(R.string.generator_config_api_cta)
                                                    overflowCount > 0 -> stringResource(
                                                        R.string.generator_ai_draw_split_cta,
                                                        batchCount,
                                                        overflowCount,
                                                        shortModel,
                                                    )
                                                    else -> stringResource(
                                                        R.string.generator_ai_draw_cta,
                                                        batchCount,
                                                        shortModel,
                                                    )
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (hasApiKey) {
                                        AiQuotaInlineStrip(
                                            snapshot = currentModelQuota,
                                            onClickAdjust = {
                                                onDismiss()
                                                onGoToSettings()
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        GeneratorPanelMode.PASTE_ANALYZE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = pasteSourceText,
                                    onValueChange = onUpdatePasteSourceText,
                                    enabled = !isGenerating,
                                    label = { Text(stringResource(R.string.generator_paste_input_label)) },
                                    placeholder = {
                                        Text(stringResource(R.string.generator_paste_input_placeholder))
                                    },
                                    minLines = 3,
                                    maxLines = 5,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = stationeryOutlinedTextFieldColors(),
                                    trailingIcon = {
                                        if (pasteSourceText.isNotEmpty() && !isGenerating) {
                                            IconButton(
                                                onClick = { onUpdatePasteSourceText("") },
                                                modifier = Modifier.testTag("clear_paste_source_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.cd_clear_paste),
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("paste_source_input"),
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                                    border = BorderStroke(
                                        width = 0.6.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("paste_auto_mode_hint"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.generator_paste_auto_mode_hint,
                                                maxPasteExtractCards,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = favoriteColors.accent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.generator_paste_auto_favorite),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Switch(
                                            checked = autoFavoritePastedCards,
                                            onCheckedChange = onSetAutoFavoritePastedCards,
                                            enabled = !isGenerating,
                                            modifier = Modifier.testTag("auto_favorite_pasted_switch"),
                                        )
                                    }
                                }

                                if (!isOnline || !hasApiKey) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = if (!isOnline) {
                                                    stringResource(R.string.generator_paste_offline_hint)
                                                } else {
                                                    stringResource(R.string.generator_paste_need_api_hint)
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (!hasApiKey) {
                                                TextButton(
                                                    onClick = {
                                                        onDismiss()
                                                        onGoToSettings()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.testTag("goto_settings_inline_button"),
                                                ) {
                                                    Text(stringResource(R.string.action_go_settings))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    AiQuotaInlineStrip(
                                        snapshot = currentModelQuota,
                                        onClickAdjust = {
                                            onDismiss()
                                            onGoToSettings()
                                        },
                                    )
                                }

                                val extractInteraction = remember { MutableInteractionSource() }
                                val extractEnabled = !isGenerating && pasteSourceText.isNotBlank() && isOnline && hasApiKey
                                Button(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onExtractFromPastedText()
                                    },
                                    enabled = extractEnabled,
                                    interactionSource = extractInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(
                                            extractInteraction,
                                            pressedScale = 0.97f,
                                            enabled = extractEnabled,
                                        )
                                        .testTag("extract_from_text_button"),
                                ) {
                                    if (isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(stringResource(R.string.generator_paste_extracting, modelName))
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPasteSearch,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.generator_paste_extract_cta_smart))
                                    }
                                }

                                val imageExtractInteraction = remember { MutableInteractionSource() }
                                val imageExtractEnabled = !isGenerating && isOnline && hasApiKey
                                OutlinedButton(
                                    onClick = {
                                        StationeryHaptics.lightTap(view)
                                        onPickImageForExtraction()
                                    },
                                    enabled = imageExtractEnabled,
                                    interactionSource = imageExtractInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    border = stationeryOutlinedButtonBorder(
                                        if (imageExtractEnabled) MaterialTheme.colorScheme.primary else null,
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.20f),
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(
                                            imageExtractInteraction,
                                            pressedScale = 0.97f,
                                            enabled = imageExtractEnabled,
                                        )
                                        .testTag("pick_image_extract_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ImageSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.generator_pick_image_cta),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiQuotaInlineStrip(
    snapshot: AiModelQuotaSnapshot,
    onClickAdjust: () -> Unit,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val accent = quotaStatusAccentColor(snapshot.statusLevel)
    val shortModel = GeminiModelOptions.shortDisplayName(snapshot.modelId)
    val isExhausted = snapshot.statusLevel == AiQuotaStatusLevel.EXHAUSTED
    val containerColor = when (snapshot.statusLevel) {
        AiQuotaStatusLevel.EXHAUSTED -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        AiQuotaStatusLevel.LOW -> favoriteColorTokens().container.copy(alpha = 0.45f)
        AiQuotaStatusLevel.HEALTHY -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when (snapshot.statusLevel) {
        AiQuotaStatusLevel.EXHAUSTED -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
        AiQuotaStatusLevel.LOW -> accent.copy(alpha = 0.32f)
        AiQuotaStatusLevel.HEALTHY -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    Surface(
        onClick = {
            StationeryHaptics.lightTap(view)
            onClickAdjust()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(0.7.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressScale(interactionSource, pressedScale = 0.985f)
            .testTag("generator_ai_quota_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = if (isExhausted) {
                        stringResource(R.string.generator_quota_exhausted, shortModel, snapshot.dailyLimit)
                    } else {
                        stringResource(
                            R.string.generator_quota_remaining,
                            shortModel,
                            snapshot.remainingToday,
                            snapshot.dailyLimit,
                        )
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (isExhausted) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isExhausted) {
                    stringResource(R.string.generator_quota_switch)
                } else {
                    stringResource(R.string.generator_quota_settings)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
internal fun EmptyTodayState(
    hasApiKey: Boolean,
    isOnline: Boolean,
    offlineTotalAvailable: Int,
    batchCount: Int,
    onDrawOffline: () -> Unit,
    onOpenGeneratorSheet: () -> Unit,
    onOpenDailySummary: () -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    val entranceProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            entranceProgress.snapTo(1f)
        } else {
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AppMotion.DURATION_EMPHASIZED,
                    easing = AppMotion.EmphasizedDecelerate,
                ),
            )
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .graphicsLayer {
                val p = entranceProgress.value
                alpha = 0.2f + 0.8f * p
                translationY = (1f - p) * 14.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_cards_1795828146989),
            contentDescription = stringResource(R.string.cd_empty_illustration),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 240.dp)
                .height(162.dp)
                .clip(RoundedCornerShape(20.dp)),
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.today_empty_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                !isOnline -> stringResource(R.string.today_empty_desc_offline, offlineTotalAvailable)
                hasApiKey -> stringResource(R.string.today_empty_desc_api)
                else -> stringResource(R.string.today_empty_desc_builtin, offlineTotalAvailable)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))

        val primaryCtaInteraction = remember { MutableInteractionSource() }
        if (offlineTotalAvailable > 0) {
            Button(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onDrawOffline()
                },
                interactionSource = primaryCtaInteraction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .widthIn(min = 200.dp)
                    .height(48.dp)
                    .pressScale(primaryCtaInteraction, pressedScale = 0.96f)
                    .testTag("empty_draw_offline_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OfflineBolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.today_empty_cta_draw, batchCount))
            }
        } else {
            Button(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onOpenGeneratorSheet()
                },
                interactionSource = primaryCtaInteraction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .widthIn(min = 200.dp)
                    .height(48.dp)
                    .pressScale(primaryCtaInteraction, pressedScale = 0.96f)
                    .testTag("empty_draw_offline_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.today_empty_cta_open_panel))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onOpenGeneratorSheet,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(stringResource(R.string.today_empty_cta_custom_paste))
            }
            TextButton(
                onClick = onOpenDailySummary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("daily_summary_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Summarize,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.today_empty_cta_summary))
            }
        }

        if (!hasApiKey) {
            TextButton(
                onClick = onGoToSettings,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("empty_goto_settings_button"),
            ) {
                Text(
                    text = stringResource(R.string.today_empty_cta_config_api),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

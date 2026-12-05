package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.model.CardQuiz
import com.example.model.RegeneratedCardContent
import com.example.model.StudyCard

private val PRESET_CARD_CATEGORIES = listOf(
    "仕様書・条件",
    "コード・設計",
    "障害・原因調査",
    "Teams・確認",
    "IT現場",
)

/**
 * 闪卡原地微调编辑 + AI 一键重生成例句/剖析底部表单（Tokyo Tech Stationery × HyperOS 4）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditorBottomSheet(
    card: StudyCard,
    isOnline: Boolean,
    isApiConfigured: Boolean,
    isRegeneratingWithAi: Boolean,
    onRequestAiRegenerate: (
        cardId: String,
        focusHint: String,
        onCompleted: (Result<RegeneratedCardContent>) -> Unit,
    ) -> Unit,
    onSave: (
        cardId: String,
        category: String,
        kanaReading: String,
        meaningCn: String,
        exampleSentence: String,
        exampleKana: String,
        exampleTranslation: String,
        logicBreakdown: String,
        updatedQuiz: CardQuiz?,
    ) -> Unit,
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
        CardEditorSheetContent(
            card = card,
            isOnline = isOnline,
            isApiConfigured = isApiConfigured,
            isRegeneratingWithAi = isRegeneratingWithAi,
            onRequestAiRegenerate = onRequestAiRegenerate,
            onSave = onSave,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun CardEditorSheetContent(
    card: StudyCard,
    isOnline: Boolean,
    isApiConfigured: Boolean,
    isRegeneratingWithAi: Boolean,
    onRequestAiRegenerate: (
        cardId: String,
        focusHint: String,
        onCompleted: (Result<RegeneratedCardContent>) -> Unit,
    ) -> Unit,
    onSave: (
        cardId: String,
        category: String,
        kanaReading: String,
        meaningCn: String,
        exampleSentence: String,
        exampleKana: String,
        exampleTranslation: String,
        logicBreakdown: String,
        updatedQuiz: CardQuiz?,
    ) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    var categoryDraft by remember(card.id) { mutableStateOf(card.category) }
    var kanaDraft by remember(card.id) { mutableStateOf(card.kanaReading) }
    var meaningDraft by remember(card.id) { mutableStateOf(card.meaningCn) }
    var exampleDraft by remember(card.id) { mutableStateOf(card.exampleSentence) }
    var exampleKanaDraft by remember(card.id) { mutableStateOf(card.exampleKana) }
    var exampleTransDraft by remember(card.id) { mutableStateOf(card.exampleTranslation) }
    var logicDraft by remember(card.id) { mutableStateOf(card.logicBreakdown) }
    var aiFocusHintDraft by remember(card.id) { mutableStateOf("") }
    var pendingRegeneratedQuiz by remember(card.id) { mutableStateOf<CardQuiz?>(null) }
    var showMeaningError by remember(card.id) { mutableStateOf(false) }

    val aiBtnInteraction = remember { MutableInteractionSource() }
    val saveBtnInteraction = remember { MutableInteractionSource() }
    val categoryOptions = remember(card.category) {
        if (card.category.isNotBlank() && card.category !in PRESET_CARD_CATEGORIES) {
            listOf(card.category) + PRESET_CARD_CATEGORIES
        } else {
            PRESET_CARD_CATEGORIES
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .testTag("card_editor_sheet"),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.card_editor_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = card.targetTerm,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("card_editor_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_card_editor),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Scrollable form body
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // AI One-Tap Example & Breakdown Regeneration Panel
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 0.85.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = if (isDarkSurface) 0.44f else 0.65f,
                    ),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.card_editor_ai_section_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    OutlinedTextField(
                        value = aiFocusHintDraft,
                        onValueChange = { aiFocusHintDraft = it.take(120) },
                        singleLine = true,
                        label = { Text(stringResource(R.string.card_editor_ai_hint_label)) },
                        placeholder = { Text(stringResource(R.string.card_editor_ai_hint_placeholder)) },
                        shape = RoundedCornerShape(12.dp),
                        colors = stationeryOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_editor_ai_hint_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val aiHelperText = when {
                            pendingRegeneratedQuiz != null -> stringResource(R.string.card_editor_ai_quiz_synced_hint)
                            !isOnline -> stringResource(R.string.card_editor_ai_offline_hint)
                            !isApiConfigured -> stringResource(R.string.card_editor_ai_need_key_hint)
                            else -> stringResource(R.string.card_editor_ai_ready_hint)
                        }
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (pendingRegeneratedQuiz != null) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = aiHelperText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pendingRegeneratedQuiz != null) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                StationeryHaptics.confirm(view)
                                onRequestAiRegenerate(card.id, aiFocusHintDraft) { result ->
                                    result.onSuccess { regenerated ->
                                        exampleDraft = regenerated.exampleSentence
                                        exampleKanaDraft = regenerated.exampleKana
                                        exampleTransDraft = regenerated.exampleTranslation
                                        logicDraft = regenerated.logicBreakdown
                                        pendingRegeneratedQuiz = regenerated.quiz
                                    }
                                }
                            },
                            enabled = !isRegeneratingWithAi,
                            interactionSource = aiBtnInteraction,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .pressScale(aiBtnInteraction, pressedScale = 0.96f)
                                .testTag("card_editor_ai_regen_button"),
                        ) {
                            if (isRegeneratingWithAi) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.card_editor_ai_regen_loading),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.card_editor_ai_regen_action),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.card_editor_field_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categoryOptions.forEach { option ->
                        val selected = categoryDraft == option
                        Surface(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                categoryDraft = option
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            border = BorderStroke(
                                width = 0.8.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = kanaDraft,
                onValueChange = { kanaDraft = it },
                singleLine = true,
                label = { Text(stringResource(R.string.card_editor_field_kana)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_kana_input"),
            )

            OutlinedTextField(
                value = meaningDraft,
                onValueChange = {
                    meaningDraft = it
                    if (showMeaningError && it.isNotBlank()) showMeaningError = false
                },
                minLines = 2,
                maxLines = 4,
                isError = showMeaningError,
                supportingText = if (showMeaningError) {
                    { Text(stringResource(R.string.toast_card_edit_meaning_required)) }
                } else {
                    null
                },
                label = { Text(stringResource(R.string.card_editor_field_meaning)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_meaning_input"),
            )

            OutlinedTextField(
                value = exampleDraft,
                onValueChange = { exampleDraft = it },
                minLines = 2,
                maxLines = 4,
                label = { Text(stringResource(R.string.card_editor_field_example)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_example_input"),
            )

            OutlinedTextField(
                value = exampleKanaDraft,
                onValueChange = { exampleKanaDraft = it },
                minLines = 2,
                maxLines = 4,
                label = { Text(stringResource(R.string.card_editor_field_example_kana)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_example_kana_input"),
            )

            OutlinedTextField(
                value = exampleTransDraft,
                onValueChange = { exampleTransDraft = it },
                minLines = 2,
                maxLines = 4,
                label = { Text(stringResource(R.string.card_editor_field_example_trans)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_example_trans_input"),
            )

            OutlinedTextField(
                value = logicDraft,
                onValueChange = { logicDraft = it },
                minLines = 3,
                maxLines = 6,
                label = { Text(stringResource(R.string.card_editor_field_logic)) },
                shape = RoundedCornerShape(12.dp),
                colors = stationeryOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_editor_logic_input"),
            )
        }

        // Sticky footer buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    StationeryHaptics.lightTap(view)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                border = stationeryOutlinedButtonBorder(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("card_editor_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Button(
                onClick = {
                    if (meaningDraft.trim().isEmpty()) {
                        showMeaningError = true
                        return@Button
                    }
                    StationeryHaptics.confirm(view)
                    onSave(
                        card.id,
                        categoryDraft,
                        kanaDraft,
                        meaningDraft,
                        exampleDraft,
                        exampleKanaDraft,
                        exampleTransDraft,
                        logicDraft,
                        pendingRegeneratedQuiz,
                    )
                    onDismiss()
                },
                interactionSource = saveBtnInteraction,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.35f)
                    .height(48.dp)
                    .pressScale(saveBtnInteraction, pressedScale = 0.96f)
                    .testTag("card_editor_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.card_editor_save),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

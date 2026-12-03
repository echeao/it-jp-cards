package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FolderSyncStatus
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsInsetDivider
import com.example.ui.components.SettingsSheetContainer
import com.example.ui.components.SettingsSheetSectionLabel
import com.example.ui.components.SettingsValueRow
import com.example.ui.components.StationeryHaptics
import com.example.ui.components.StationerySwitch
import com.example.ui.components.formatMixedMonoText
import com.example.ui.components.pressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.StudyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsBackupSheetContent(
    uiState: StudyUiState,
    onRequestBindFolder: () -> Unit,
    onSetFolderAutoSyncEnabled: (Boolean) -> Unit,
    onSyncFolderNow: () -> Unit,
    onRequestUnbindFolder: () -> Unit,
    onRequestExportBackup: () -> Unit,
    onRequestImportBackup: () -> Unit,
) {
    val view = LocalView.current
    val isBound = uiState.isFolderSyncBound
    val isSyncing = uiState.folderSyncStatus == FolderSyncStatus.SYNCING
    val isPermissionLost = uiState.folderSyncStatus == FolderSyncStatus.PERMISSION_LOST
    val isError = uiState.folderSyncStatus == FolderSyncStatus.ERROR
    val statusDotColor = folderSyncStatusColor(uiState.folderSyncStatus)
    val statusLabel = folderSyncStatusLabel(uiState.folderSyncStatus)
    val syncDecksTotal = uiState.totalCustomDeckCount + uiState.prefetchQueueCount

    SettingsSheetContainer(
        title = stringResource(R.string.settings_row_backup_restore),
        modifier = Modifier.testTag("backup_sheet_content"),
    ) {
        // 1. Local Folder Auto-Backup & Sync Section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(
                title = stringResource(R.string.settings_backup_folder_section),
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusDotColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.6.dp, statusDotColor.copy(alpha = 0.30f)),
                        modifier = Modifier.testTag("folder_sync_status_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(statusDotColor, CircleShape),
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = statusDotColor,
                                maxLines = 1,
                                modifier = Modifier.testTag("folder_sync_status_text"),
                            )
                        }
                    }
                },
            )

            SettingsGroupCard(
                modifier = Modifier.testTag("folder_sync_section_card"),
            ) {
            if (!isBound) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_folder_sync_unbound_desc),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_cards, uiState.allCards.size),
                            isMono = true,
                        )
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_decks, syncDecksTotal),
                            isMono = true,
                        )
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_no_key),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            showLockIcon = true,
                        )
                    }

                    val bindInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            StationeryHaptics.lightTap(view)
                            onRequestBindFolder()
                        },
                        interactionSource = bindInteraction,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .pressScale(bindInteraction, pressedScale = 0.97f)
                            .testTag("bind_sync_folder_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_folder_sync_bind_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    // Folder path & last sync timestamp strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = stringResource(R.string.cd_sync_folder_status),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = uiState.folderSyncDisplayName.ifBlank { "IT_JP_Cards" },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("folder_sync_path_text"),
                                )
                                val lastTimeText = if (uiState.folderSyncLastSyncedAtMillis > 0L) {
                                    stringResource(
                                        R.string.settings_folder_sync_last_time,
                                        formatSyncDateTime(uiState.folderSyncLastSyncedAtMillis),
                                    )
                                } else {
                                    stringResource(R.string.settings_folder_sync_never_synced)
                                }
                                Text(
                                    text = remember(lastTimeText) {
                                        formatMixedMonoText(lastTimeText, monoFontSize = 11.sp)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("folder_sync_last_time_text"),
                                )
                            }
                        }
                    }

                    // Scope pills (always remind API Key is excluded)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_cards, uiState.allCards.size),
                            isMono = true,
                        )
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_decks, syncDecksTotal),
                            isMono = true,
                        )
                        SyncScopePill(
                            text = stringResource(R.string.settings_folder_sync_scope_no_key),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            showLockIcon = true,
                        )
                    }

                    // Permission lost or error inline callout
                    if (isPermissionLost || isError) {
                        val bannerColor = MaterialTheme.colorScheme.error
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            border = BorderStroke(0.6.dp, bannerColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("folder_sync_warning_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = bannerColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (isPermissionLost) {
                                        stringResource(R.string.settings_folder_sync_permission_lost_hint)
                                    } else {
                                        uiState.folderSyncErrorMessage.orEmpty()
                                            .ifBlank { stringResource(R.string.toast_folder_sync_corrupt) }
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Auto-sync toggle row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_folder_sync_auto_switch_title),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_folder_sync_auto_switch_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StationerySwitch(
                            checked = uiState.folderSyncAutoEnabled,
                            onCheckedChange = onSetFolderAutoSyncEnabled,
                            modifier = Modifier.testTag("folder_auto_sync_switch"),
                        )
                    }

                    // Primary Sync Now or Re-authorize CTA
                    val primaryInteraction = remember { MutableInteractionSource() }
                    if (isPermissionLost) {
                        Button(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onRequestBindFolder()
                            },
                            interactionSource = primaryInteraction,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .pressScale(primaryInteraction, pressedScale = 0.97f)
                                .testTag("rebind_sync_folder_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_folder_sync_rebind_button),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onSyncFolderNow()
                            },
                            enabled = !isSyncing,
                            interactionSource = primaryInteraction,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .pressScale(primaryInteraction, pressedScale = 0.97f, enabled = !isSyncing)
                                .testTag("sync_folder_now_button"),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_folder_sync_status_syncing),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_folder_sync_now_button),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    // Secondary actions: Change folder + Unbind
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val changeInteraction = remember { MutableInteractionSource() }
                        TextButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onRequestBindFolder()
                            },
                            interactionSource = changeInteraction,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .pressScale(changeInteraction, pressedScale = 0.95f)
                                .testTag("change_sync_folder_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.settings_folder_sync_change_button),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        val unbindInteraction = remember { MutableInteractionSource() }
                        TextButton(
                            onClick = {
                                StationeryHaptics.lightTap(view)
                                onRequestUnbindFolder()
                            },
                            interactionSource = unbindInteraction,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .pressScale(unbindInteraction, pressedScale = 0.95f)
                                .testTag("unbind_sync_folder_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LinkOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.settings_folder_sync_unbind_button),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            }
        }

        // 2. Manual Single-File JSON Backup / Restore (kept intact)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSheetSectionLabel(title = stringResource(R.string.settings_backup_manual_section))
            SettingsGroupCard {
                SettingsValueRow(
                    icon = Icons.Rounded.FileUpload,
                    title = stringResource(R.string.settings_backup_export),
                    valueText = stringResource(R.string.unit_cards, uiState.allCards.size),
                    isMonoValue = true,
                    onClick = onRequestExportBackup,
                    modifier = Modifier.testTag("export_json_button"),
                )
                SettingsInsetDivider()
                SettingsValueRow(
                    icon = Icons.Rounded.FileDownload,
                    title = stringResource(R.string.settings_backup_import_merge),
                    valueText = stringResource(R.string.settings_backup_auto_dedup),
                    onClick = onRequestImportBackup,
                    modifier = Modifier.testTag("import_json_button"),
                )
            }
        }
    }
}

@Composable
private fun SyncScopePill(
    text: String,
    isMono: Boolean = false,
    accentColor: Color? = null,
    showLockIcon: Boolean = false,
) {
    val fg = accentColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val bg = accentColor?.copy(alpha = 0.11f) ?: MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = accentColor?.copy(alpha = 0.28f)
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(0.55.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (showLockIcon) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(11.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (isMono) JetBrainsMonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                    fontSize = 10.5.sp,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun folderSyncStatusColor(status: FolderSyncStatus): Color = when (status) {
    FolderSyncStatus.SYNCED -> MaterialTheme.colorScheme.secondary
    FolderSyncStatus.SYNCING -> MaterialTheme.colorScheme.primary
    FolderSyncStatus.IDLE -> MaterialTheme.colorScheme.secondary
    FolderSyncStatus.PERMISSION_LOST, FolderSyncStatus.ERROR -> MaterialTheme.colorScheme.error
    FolderSyncStatus.UNBOUND -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun folderSyncStatusLabel(status: FolderSyncStatus): String = when (status) {
    FolderSyncStatus.UNBOUND -> stringResource(R.string.settings_folder_sync_status_unbound)
    FolderSyncStatus.IDLE -> stringResource(R.string.settings_folder_sync_status_idle)
    FolderSyncStatus.SYNCING -> stringResource(R.string.settings_folder_sync_status_syncing)
    FolderSyncStatus.SYNCED -> stringResource(R.string.settings_folder_sync_status_synced)
    FolderSyncStatus.PERMISSION_LOST -> stringResource(R.string.settings_folder_sync_status_permission_lost)
    FolderSyncStatus.ERROR -> stringResource(R.string.settings_folder_sync_status_error)
}

internal fun formatSyncShortTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMillis))
}

internal fun formatSyncDateTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(epochMillis))
}

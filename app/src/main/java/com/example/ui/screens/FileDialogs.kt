package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.core.FormatUtils
import com.example.core.LanguageRegistry
import com.example.core.SearchHit
import com.example.data.DeleteProgress
import com.example.data.FileEntry
import com.example.data.FolderDeleteStats
import com.example.data.FolderInfoStats
import com.example.data.SortConfig
import com.example.data.SortField
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuInsetWell
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.NeuSkyButton
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.neumorphicRaised
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeuBorderSoft
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkySurfaceInset
import com.example.ui.theme.SkySurfaceRaised
import com.example.ui.theme.StatusDanger

@Composable
fun NameInputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initialValue) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(22.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SkySurfaceInset.copy(alpha = 0.7f),
                    unfocusedContainerColor = SkySurfaceInset.copy(alpha = 0.55f),
                    focusedBorderColor = SkyPrimary,
                    unfocusedBorderColor = NeuBorderSoft,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialog_name_input"),
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeuSoftButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NeuSkyButton(
                    text = confirmText,
                    onClick = { onConfirm(value.trim()) },
                    enabled = value.trim().isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dialog_confirm_button"),
                )
            }
        }
    }
}

@Composable
fun DeleteConfirmDialog(
    entry: FileEntry,
    stats: FolderDeleteStats?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(22.dp),
        ) {
            Text("Delete \"${entry.name}\"?", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Spacer(Modifier.height(10.dp))
            if (entry.isDirectory) {
                NeuInsetWell(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    if (stats == null || stats.isCalculating) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SkyPrimary)
                            Text("Counting folders & files inside…", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PropertyRow(
                                label = "Inside",
                                value = "${stats.subFolderCount} ${if (stats.subFolderCount == 1) "folder" else "folders"} · ${stats.fileCount} ${if (stats.fileCount == 1) "file" else "files"}",
                            )
                            PropertyRow(
                                label = "Total",
                                value = "${stats.totalFoldersIncludingRoot} ${if (stats.totalFoldersIncludingRoot == 1) "folder" else "folders"} (incl. this) · ${FormatUtils.formatBytes(stats.totalBytes)}",
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Everything inside will be permanently removed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            } else {
                Text(
                    text = if (entry.sizeBytes == 0L) {
                        "This empty file (0 B) will be permanently removed."
                    } else {
                        "This file (${FormatUtils.formatBytes(entry.sizeBytes)}) will be permanently removed."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeuSoftButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NeuSoftButton(
                    text = stringResource(R.string.delete),
                    icon = Icons.Rounded.DeleteOutline,
                    tint = StatusDanger,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("delete_confirm_button"),
                )
            }
        }
    }
}

@Composable
fun DeleteProgressDialog(
    progress: DeleteProgress,
) {
    Dialog(onDismissRequest = { /* non-dismissible while deleting */ }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = StatusDanger,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (progress.isDirectory) "Deleting folder…" else "Deleting file…",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
            }
            Spacer(Modifier.height(14.dp))
            NeuProgressBar(
                progress = progress.fraction,
                height = 10.dp,
                accentStart = StatusDanger.copy(alpha = 0.78f),
                accentEnd = StatusDanger,
            )
            Spacer(Modifier.height(12.dp))
            NeuInsetWell(contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress.isDirectory) {
                        PropertyRow(
                            label = "Folders",
                            value = "${progress.deletedFolders} / ${progress.totalFolders} deleted (${progress.subFoldersDeleted} / ${progress.subFoldersTotal} inside)",
                        )
                    }
                    PropertyRow(
                        label = "Files",
                        value = "${progress.deletedFiles} / ${progress.totalFiles} deleted",
                    )
                    if (progress.currentItemName.isNotBlank()) {
                        PropertyRow(label = "Current", value = progress.currentItemName)
                    }
                }
            }
        }
    }
}

@Composable
fun PropertiesDialog(
    entry: FileEntry,
    isComputingHash: Boolean,
    hashValue: String?,
    onComputeHash: () -> Unit,
    onCopyPath: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LanguageRegistry.detect(entry.name)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(name = entry.name, isDirectory = entry.isDirectory, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (entry.isDirectory) "Folder" else lang.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            NeuInsetWell(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertyRow("Size", if (entry.isDirectory) "—" else "${FormatUtils.formatBytes(entry.sizeBytes)} (${FormatUtils.formatCount(entry.sizeBytes)} B)")
                    PropertyRow("Modified", FormatUtils.formatDateTime(entry.lastModifiedMillis))
                    PropertyRow("MIME", entry.mimeType)
                    PropertyRow("Access", buildString {
                        append(if (entry.canRead) "Read" else "No read")
                        append(" · ")
                        append(if (entry.canWrite) "Write" else "Read-only")
                    })
                    if (!entry.isDirectory) {
                        PropertyRow(
                            "Line nos.",
                            if (lang.showLineNumbersByDefault) "ON by default" else "OFF by default",
                        )
                    }
                    PropertyRow("Path", entry.pathOrUri)
                }
            }

            if (!entry.isDirectory) {
                Spacer(Modifier.height(12.dp))
                if (hashValue != null) {
                    NeuInsetWell(contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("SHA-256", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hashValue,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = InkPrimary,
                            )
                        }
                    }
                } else {
                    NeuSoftButton(
                        text = if (isComputingHash) "Hashing…" else "Compute SHA-256 checksum",
                        icon = if (isComputingHash) null else Icons.Rounded.Info,
                        onClick = { if (!isComputingHash) onComputeHash() },
                        tint = SkyPrimaryDeep,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isComputingHash) {
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SkyPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeuSoftButton(
                    text = "Copy path",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = { onCopyPath(entry.pathOrUri) },
                    modifier = Modifier.weight(1f),
                )
                NeuSkyButton(
                    text = stringResource(R.string.close),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun FolderInfoDialog(
    entry: FileEntry,
    stats: FolderInfoStats?,
    onRefresh: () -> Unit,
    onCopyPath: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = stats ?: FolderInfoStats(isCalculating = true)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(name = entry.name, isDirectory = true, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Folder info",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                        if (s.isCalculating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = SkyPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Scanning…",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyPrimaryDeep,
                            )
                        } else {
                            NeuPillBadge(text = "EXACT")
                        }
                    }
                }
                NeuIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh),
                    onClick = onRefresh,
                    tint = SkyPrimaryDeep,
                    visualSize = 36.dp,
                    modifier = Modifier.testTag("folder_info_refresh_button"),
                )
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero exact GB.00 size card
                NeuInsetWell(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_info_size_card"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Total Folder Size",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = FormatUtils.formatGigabytes(s.totalBytes),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = SkyPrimaryDeep,
                            modifier = Modifier.testTag("folder_info_gb_text"),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${FormatUtils.formatBytes(s.totalBytes)} · ${FormatUtils.formatCount(s.totalBytes)} bytes",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Exact recursive Files & Folders tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NeuInsetWell(
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("folder_info_files_card"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Exact Files",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatCount(s.totalFiles),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = "inside total",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                    NeuInsetWell(
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("folder_info_folders_card"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Exact Folders",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatCount(s.totalFolders),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = "inside total",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }

                // Breakdown details
                NeuInsetWell(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PropertyRow(
                            "Direct items",
                            "${FormatUtils.formatCount(s.directFolders)} folders · ${FormatUtils.formatCount(s.directFiles)} files",
                        )
                        if (s.hiddenFiles > 0L || s.hiddenFolders > 0L) {
                            PropertyRow(
                                "Hidden",
                                "${FormatUtils.formatCount(s.hiddenFolders)} folders · ${FormatUtils.formatCount(s.hiddenFiles)} files",
                            )
                        }
                        PropertyRow("Total items", FormatUtils.formatCount(s.totalItems))
                        PropertyRow("Modified", FormatUtils.formatDateTime(entry.lastModifiedMillis))
                        PropertyRow(
                            "Access",
                            buildString {
                                append(if (entry.canRead) "Read" else "No read")
                                append(" · ")
                                append(if (entry.canWrite) "Write" else "Read-only")
                            },
                        )
                        PropertyRow("Path", entry.pathOrUri)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NeuSoftButton(
                    text = "Copy path",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = { onCopyPath(entry.pathOrUri) },
                    modifier = Modifier.weight(1f),
                )
                NeuSkyButton(
                    text = stringResource(R.string.close),
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("folder_info_close_button"),
                )
            }
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkMuted,
            modifier = Modifier.width(74.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = InkPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun JumpToDialog(
    totalBytes: Long,
    totalLines: Long,
    isIndexing: Boolean,
    onJumpPercent: (Float) -> Unit,
    onJumpLine: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var modeLine by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp)
                .padding(22.dp),
        ) {
            Text(stringResource(R.string.jump_to), style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterModeChip(
                    label = "Line #",
                    selected = modeLine,
                    onClick = { modeLine = true; input = "" },
                    modifier = Modifier.weight(1f),
                )
                FilterModeChip(
                    label = "Percent %",
                    selected = !modeLine,
                    onClick = { modeLine = false; input = "" },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (modeLine) {
                    if (isIndexing) "Indexed ${FormatUtils.formatCount(totalLines)} lines so far…"
                    else "Total lines: ${FormatUtils.formatCount(totalLines)}"
                } else {
                    "File size: ${FormatUtils.formatBytes(totalBytes)} (0–100%)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { s -> input = s.filter { it.isDigit() || (!modeLine && it == '.') } },
                label = { Text(if (modeLine) "Target line number" else "Position (0–100)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (modeLine) KeyboardType.Number else KeyboardType.Decimal,
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SkySurfaceInset.copy(alpha = 0.7f),
                    unfocusedContainerColor = SkySurfaceInset.copy(alpha = 0.55f),
                    focusedBorderColor = SkyPrimary,
                    unfocusedBorderColor = NeuBorderSoft,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("jump_input"),
            )
            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuSoftButton(text = stringResource(R.string.cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                NeuSkyButton(
                    text = "Jump",
                    enabled = input.isNotBlank(),
                    onClick = {
                        if (modeLine) {
                            input.toLongOrNull()?.let { onJumpLine(it.coerceAtLeast(1L)) }
                        } else {
                            input.toFloatOrNull()?.let { onJumpPercent((it / 100f).coerceIn(0f, 1f)) }
                        }
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FilterModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(shape)
            .background(if (selected) SkyPrimary.copy(alpha = 0.16f) else SkySurfaceInset)
            .border(
                1.dp,
                if (selected) SkyPrimary else Color.White.copy(alpha = 0.6f),
                shape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) SkyPrimaryDeep else InkSecondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionSheet(
    entry: FileEntry,
    isStarred: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onGetInfo: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SkySurfaceRaised,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(name = entry.name, isDirectory = entry.isDirectory, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (entry.isDirectory) "Folder · ${FormatUtils.formatDateShort(entry.lastModifiedMillis)}"
                        else "${FormatUtils.formatBytes(entry.sizeBytes)} · ${FormatUtils.formatDateShort(entry.lastModifiedMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = NeuBorderSoft)
            Spacer(Modifier.height(8.dp))

            SheetActionItem(Icons.Rounded.FolderOpen, if (entry.isDirectory) "Open folder" else "Read in Skylem") {
                onDismiss(); onOpen()
            }
            if (entry.isDirectory) {
                SheetActionItem(
                    icon = Icons.Rounded.Info,
                    label = stringResource(R.string.get_info),
                    tint = SkyPrimaryDeep,
                    testTag = "action_get_info",
                ) {
                    onDismiss(); onGetInfo()
                }
            }
            SheetActionItem(
                if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                if (isStarred) "Remove from Starred" else "Add to Starred",
                tint = if (isStarred) SkyPrimaryDeep else InkPrimary,
            ) { onDismiss(); onToggleStar() }

            if (!entry.isDirectory) {
                SheetActionItem(Icons.Rounded.OpenInNew, stringResource(R.string.open_with)) {
                    onDismiss(); onOpenExternal()
                }
                SheetActionItem(Icons.Rounded.Share, stringResource(R.string.share)) {
                    onDismiss(); onShare()
                }
            }
            SheetActionItem(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.rename)) {
                onDismiss(); onRename()
            }
            SheetActionItem(Icons.Rounded.ContentCopy, stringResource(R.string.copy)) {
                onDismiss(); onCopy()
            }
            SheetActionItem(Icons.Rounded.DriveFileMove, stringResource(R.string.move)) {
                onDismiss(); onMove()
            }
            SheetActionItem(Icons.Rounded.Info, stringResource(R.string.properties)) {
                onDismiss(); onProperties()
            }
            SheetActionItem(Icons.Rounded.DeleteOutline, stringResource(R.string.delete), tint = StatusDanger) {
                onDismiss(); onDelete()
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = InkPrimary,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortSheet(
    current: SortConfig,
    onApply: (SortConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SkySurfaceRaised,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Sort items", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
            Spacer(Modifier.height(12.dp))
            SortField.entries.forEach { field ->
                val selected = current.field == field
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) SkyPrimary.copy(alpha = 0.1f) else Color.Transparent)
                        .clickable {
                            val next = if (selected) {
                                current.copy(ascending = !current.ascending)
                            } else {
                                current.copy(field = field, ascending = field == SortField.NAME || field == SortField.TYPE)
                            }
                            onApply(next)
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) SkyPrimaryDeep else InkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = if (current.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = if (current.ascending) "Ascending" else "Descending",
                            tint = SkyPrimaryDeep,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = NeuBorderSoft)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Keep folders first", style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
                Switch(
                    checked = current.foldersFirst,
                    onCheckedChange = { onApply(current.copy(foldersFirst = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SkyPrimary,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchHitsSheet(
    query: String,
    hits: List<SearchHit>,
    activeIndex: Int,
    truncated: Boolean,
    onSelect: (SearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SkySurfaceRaised,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Matches for \"$query\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                NeuPillBadge(text = if (truncated) "${hits.size}+" else "${hits.size}")
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(hits, key = { "${it.index}_${it.byteOffset}" }) { hit ->
                    val isActive = hit.index == activeIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) SkyPrimary.copy(alpha = 0.14f) else SkySurfaceInset.copy(alpha = 0.65f))
                            .border(
                                1.dp,
                                if (isActive) SkyPrimary else Color.White.copy(alpha = 0.65f),
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { onSelect(hit); onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeuPillBadge(text = "L${hit.lineNumber}")
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = hit.snippet,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

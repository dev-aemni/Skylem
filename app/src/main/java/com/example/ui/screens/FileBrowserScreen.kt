package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FormatUtils
import com.example.core.LanguageRegistry
import com.example.data.ClipboardMode
import com.example.data.FileEntry
import com.example.data.SortConfig
import com.example.data.StorageVolumeInfo
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuInsetWell
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuSkyButton
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.openEntryExternally
import com.example.ui.components.shareFileEntry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkyPrimaryLight
import com.example.ui.theme.SkySurfaceRaised
import com.example.data.BrowserSettings
import com.example.data.DeleteProgress
import com.example.data.FolderDeleteStats
import com.example.data.FolderInfoStats
import com.example.data.formatFolderItemsLabel
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft
import com.example.viewmodel.BrowserUiState

@Composable
fun FileBrowserScreen(
    browser: BrowserUiState,
    browserSettings: BrowserSettings,
    volumes: List<StorageVolumeInfo>,
    isComputingHash: Boolean,
    activeHashValue: String?,
    deletePreviewStats: FolderDeleteStats?,
    deleteProgress: DeleteProgress?,
    folderInfoStats: FolderInfoStats?,
    isBookmarked: (String) -> Boolean,
    onNavigateUp: () -> Boolean,
    onOpenVolume: (StorageVolumeInfo) -> Unit,
    onOpenEntry: (FileEntry) -> Unit,
    onBreadcrumbClick: (Int) -> Unit,
    onFilterChange: (String) -> Unit,
    onSortChange: (SortConfig) -> Unit,
    onToggleGrid: () -> Unit,
    onRefresh: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameEntry: (FileEntry, String) -> Unit,
    onPrepareDelete: (FileEntry) -> Unit,
    onClearDeletePreview: () -> Unit,
    onDeleteEntry: (FileEntry) -> Unit,
    onStageClipboard: (FileEntry, ClipboardMode) -> Unit,
    onPasteHere: () -> Unit,
    onClearClipboard: () -> Unit,
    onToggleBookmark: (FileEntry) -> Unit,
    onComputeHash: (FileEntry) -> Unit,
    onClearHash: () -> Unit,
    onLoadFolderInfo: (FileEntry) -> Unit,
    onClearFolderInfo: () -> Unit,
    onPickAnyFile: () -> Unit,
    onLinkFolder: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var actionTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }
    var propsTarget by remember { mutableStateOf<FileEntry?>(null) }
    var folderInfoTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var showCreateFile by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = browser.isNavigatingInsideVolume) {
        onNavigateUp()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))

            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (browser.isNavigatingInsideVolume) {
                    NeuIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        onClick = { onNavigateUp() },
                        visualSize = 38.dp,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = browser.currentLabel.ifBlank { "Files" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val folderTotal = browser.displayEntries.count { it.isDirectory }
                    val fileTotal = browser.displayEntries.size - folderTotal
                    Text(
                        text = formatFolderItemsLabel(folderTotal, fileTotal),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
                NeuIconButton(
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = stringResource(R.string.cd_sort),
                    onClick = { showSortSheet = true },
                    tint = SkyPrimaryDeep,
                    visualSize = 38.dp,
                    modifier = Modifier.testTag("sort_button"),
                )
                NeuIconButton(
                    icon = if (browser.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = stringResource(R.string.cd_view_toggle),
                    onClick = onToggleGrid,
                    tint = SkyPrimaryDeep,
                    visualSize = 38.dp,
                    modifier = Modifier.testTag("view_toggle_button"),
                )
                Box {
                    NeuIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add),
                        onClick = { showCreateMenu = true },
                        active = true,
                        visualSize = 38.dp,
                        modifier = Modifier.testTag("create_add_button"),
                    )
                    DropdownMenu(
                        expanded = showCreateMenu,
                        onDismissRequest = { showCreateMenu = false },
                        containerColor = SkySurfaceRaised,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.create_folder)) },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = SkyPrimaryDeep) },
                            onClick = { showCreateMenu = false; showCreateFolder = true },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.create_file)) },
                            leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null, tint = SkyPrimaryDeep) },
                            onClick = { showCreateMenu = false; showCreateFile = true },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_any_file)) },
                            leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, tint = SkyPrimaryDeep) },
                            onClick = { showCreateMenu = false; onPickAnyFile() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.link_drive)) },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = SkyPrimaryDeep) },
                            onClick = { showCreateMenu = false; onLinkFolder() },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick Volume Switcher Strip
            if (volumes.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    volumes.forEach { vol ->
                        val activeRoot = browser.breadcrumbs.firstOrNull()?.pathOrUri == vol.pathOrUri
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (activeRoot) {
                                        Brush.linearGradient(listOf(SkyPrimaryLight, SkyPrimary))
                                    } else {
                                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), SkySurfaceRaised))
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (activeRoot) Color.White.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.85f),
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onOpenVolume(vol) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = vol.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeRoot) Color.White else InkSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Recessed Breadcrumb Bar
            if (browser.breadcrumbs.isNotEmpty()) {
                NeuInsetWell(
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        browser.breadcrumbs.forEachIndexed { idx, seg ->
                            val isLast = idx == browser.breadcrumbs.lastIndex
                            Text(
                                text = seg.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                color = if (isLast) SkyPrimaryDeep else InkSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onBreadcrumbClick(idx) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = InkMuted,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Recessed Filter Input Well
            NeuInsetWell(
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (browser.filterQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_files_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted,
                            )
                        }
                        BasicTextField(
                            value = browser.filterQuery,
                            onValueChange = onFilterChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                            cursorBrush = SolidColor(SkyPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("folder_filter_input"),
                        )
                    }
                    if (browser.filterQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(24.dp)
                                .clickable { onFilterChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter", tint = InkMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clipboard Paste Banner when copying/moving
            AnimatedVisibility(visible = browser.clipboard != null) {
                val clip = browser.clipboard
                if (clip != null) {
                    NeuCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (clip.mode == ClipboardMode.COPY) "Copy \"${clip.entry.name}\"" else "Move \"${clip.entry.name}\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Navigate to destination and paste",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            NeuSoftButton(text = stringResource(R.string.cancel), onClick = onClearClipboard)
                            Spacer(Modifier.width(8.dp))
                            NeuSkyButton(text = stringResource(R.string.paste_here), onClick = onPasteHere)
                        }
                    }
                }
            }

            // Content Area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    browser.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = SkyPrimary, strokeWidth = 3.dp)
                        }
                    }
                    browser.errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = SkyPrimary, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = browser.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NeuSoftButton(text = "Link folder", icon = Icons.Rounded.FolderOpen, onClick = onLinkFolder)
                                NeuSkyButton(text = "All files", icon = Icons.Rounded.LockOpen, onClick = onRequestAllFilesAccess)
                            }
                            Spacer(Modifier.height(10.dp))
                            NeuSoftButton(text = "Retry", icon = Icons.Rounded.Refresh, onClick = onRefresh)
                        }
                    }
                    browser.displayEntries.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_empty_vault),
                                contentDescription = stringResource(R.string.cd_empty_illustration),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(168.dp)
                                    .clip(RoundedCornerShape(24.dp)),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.empty_folder_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_folder_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    browser.isGridView -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 136.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 110.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(browser.displayEntries, key = { it.id }) { entry ->
                                FileGridItemCard(
                                    entry = entry,
                                    browserSettings = browserSettings,
                                    onClick = { onOpenEntry(entry) },
                                    onMore = { actionTarget = entry },
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(if (browserSettings.compactRows) 6.dp else 10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(browser.displayEntries, key = { it.id }) { entry ->
                                FileListItemRow(
                                    entry = entry,
                                    browserSettings = browserSettings,
                                    onClick = { onOpenEntry(entry) },
                                    onMore = { actionTarget = entry },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Dialogs & Sheets ----
    actionTarget?.let { entry ->
        val starKey = if (entry.isSafUri) entry.pathOrUri else "file://${entry.pathOrUri}"
        FileActionSheet(
            entry = entry,
            isStarred = isBookmarked(starKey),
            onDismiss = { actionTarget = null },
            onOpen = { onOpenEntry(entry) },
            onToggleStar = { onToggleBookmark(entry) },
            onRename = { renameTarget = entry },
            onCopy = { onStageClipboard(entry, ClipboardMode.COPY) },
            onMove = { onStageClipboard(entry, ClipboardMode.MOVE) },
            onShare = {
                shareFileEntry(context, entry).onFailure { onMessage("Unable to share file") }
            },
            onOpenExternal = {
                openEntryExternally(context, entry).onFailure { onMessage("No external app found") }
            },
            onGetInfo = {
                onLoadFolderInfo(entry)
                folderInfoTarget = entry
            },
            onProperties = {
                onClearHash()
                propsTarget = entry
            },
            onDelete = {
                onPrepareDelete(entry)
                deleteTarget = entry
            },
        )
    }

    renameTarget?.let { entry ->
        NameInputDialog(
            title = "Rename item",
            label = "New name",
            initialValue = entry.name,
            confirmText = stringResource(R.string.save),
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameEntry(entry, newName)
            },
        )
    }

    deleteTarget?.let { entry ->
        DeleteConfirmDialog(
            entry = entry,
            stats = deletePreviewStats,
            onDismiss = {
                deleteTarget = null
                onClearDeletePreview()
            },
            onConfirm = {
                deleteTarget = null
                onDeleteEntry(entry)
            },
        )
    }

    deleteProgress?.let { prog ->
        DeleteProgressDialog(progress = prog)
    }

    propsTarget?.let { entry ->
        PropertiesDialog(
            entry = entry,
            isComputingHash = isComputingHash,
            hashValue = activeHashValue,
            onComputeHash = { onComputeHash(entry) },
            onCopyPath = { path ->
                clipboardManager.setText(AnnotatedString(path))
                onMessage("Path copied")
            },
            onDismiss = { propsTarget = null; onClearHash() },
        )
    }

    folderInfoTarget?.let { entry ->
        FolderInfoDialog(
            entry = entry,
            stats = folderInfoStats,
            onRefresh = { onLoadFolderInfo(entry) },
            onCopyPath = { path ->
                clipboardManager.setText(AnnotatedString(path))
                onMessage("Path copied")
            },
            onDismiss = {
                folderInfoTarget = null
                onClearFolderInfo()
            },
        )
    }

    if (showCreateFolder) {
        NameInputDialog(
            title = stringResource(R.string.create_folder),
            label = "Folder name",
            confirmText = "Create",
            onDismiss = { showCreateFolder = false },
            onConfirm = { name ->
                showCreateFolder = false
                onCreateFolder(name)
            },
        )
    }

    if (showCreateFile) {
        NameInputDialog(
            title = stringResource(R.string.create_file),
            label = "File name (e.g. notes.kt, index.html)",
            initialValue = "untitled.txt",
            confirmText = "Create",
            onDismiss = { showCreateFile = false },
            onConfirm = { name ->
                showCreateFile = false
                onCreateFile(name)
            },
        )
    }

    if (showSortSheet) {
        SortSheet(
            current = browser.sortConfig,
            onApply = { onSortChange(it) },
            onDismiss = { showSortSheet = false },
        )
    }
}

@Composable
private fun FileListItemRow(
    entry: FileEntry,
    browserSettings: BrowserSettings,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val lang = if (!entry.isDirectory) LanguageRegistry.detect(entry.name) else null
    val isHeavy = !entry.isDirectory && entry.sizeBytes >= 5L * 1024L * 1024L
    val isEmptyFile = !entry.isDirectory && entry.sizeBytes == 0L
    val isHidden = entry.name.startsWith(".")
    val badgeSize = if (browserSettings.compactRows) 36.dp else 44.dp
    val vertPad = if (browserSettings.compactRows) 6.dp else 10.dp

    val subLabel = if (entry.isDirectory) {
        val fCount = entry.displayFolderCount(browserSettings.showHiddenFiles)
        val fiCount = entry.displayFileCount(browserSettings.showHiddenFiles)
        formatFolderItemsLabel(fCount, fiCount)
    } else {
        "${FormatUtils.formatBytes(entry.sizeBytes)} · ${FormatUtils.formatDateShort(entry.lastModifiedMillis)}"
    }

    NeuCard(
        cornerRadius = if (browserSettings.compactRows) 14.dp else 18.dp,
        elevation = if (browserSettings.compactRows) 3.dp else 5.dp,
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = vertPad, bottom = vertPad),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("file_row_${entry.name}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FileTypeBadge(
                name = entry.name,
                isDirectory = entry.isDirectory,
                size = badgeSize,
                pathOrUri = entry.pathOrUri,
                isSafUri = entry.isSafUri,
                enableSmartFolderIcons = browserSettings.smartFolderIcons,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isHidden) InkSecondary else InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isEmptyFile) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isEmptyFile) StatusWarning else InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isEmptyFile) {
                        NeuPillBadge(text = "EMPTY", tint = StatusWarning, containerColor = StatusWarningSoft)
                    } else if (isHidden) {
                        NeuPillBadge(text = "HIDDEN", tint = InkMuted, containerColor = Color.White.copy(alpha = 0.7f))
                    } else if (isHeavy) {
                        NeuPillBadge(text = "HEAVY")
                    } else if (browserSettings.showExtensionBadges && lang != null && lang.showLineNumbersByDefault) {
                        NeuPillBadge(text = FormatUtils.fileExtension(entry.name).uppercase())
                    }
                }
            }
            NeuIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.cd_more),
                onClick = onMore,
                tint = InkSecondary,
                visualSize = 36.dp,
            )
        }
    }
}

@Composable
private fun FileGridItemCard(
    entry: FileEntry,
    browserSettings: BrowserSettings,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val isHidden = entry.name.startsWith(".")
    val isEmptyFile = !entry.isDirectory && entry.sizeBytes == 0L
    val subLabel = if (entry.isDirectory) {
        val fCount = entry.displayFolderCount(browserSettings.showHiddenFiles)
        val fiCount = entry.displayFileCount(browserSettings.showHiddenFiles)
        formatFolderItemsLabel(fCount, fiCount)
    } else {
        if (isEmptyFile) "0 B · Empty" else FormatUtils.formatBytes(entry.sizeBytes)
    }

    NeuCard(
        cornerRadius = 20.dp,
        elevation = 5.dp,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                FileTypeBadge(
                    name = entry.name,
                    isDirectory = entry.isDirectory,
                    size = 44.dp,
                    pathOrUri = entry.pathOrUri,
                    isSafUri = entry.isSafUri,
                    enableSmartFolderIcons = browserSettings.smartFolderIcons,
                )
                NeuIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more),
                    onClick = onMore,
                    tint = InkMuted,
                    visualSize = 32.dp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isHidden) InkSecondary else InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isEmptyFile) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isEmptyFile) StatusWarning else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

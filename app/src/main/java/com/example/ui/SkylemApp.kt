package com.example.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FormatUtils
import com.example.data.AppTab
import com.example.ui.components.SkylemBackdrop
import com.example.ui.components.neumorphicRaised
import com.example.ui.components.openEntryExternally
import com.example.ui.screens.AllFilesPermissionScreen
import com.example.ui.screens.DrivesDashboardScreen
import com.example.ui.screens.FileBrowserScreen
import com.example.ui.screens.LargeFileReaderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarredScreen
import com.example.ui.screens.SystemInfoScreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkyPrimaryLight
import com.example.ui.theme.SkySurfaceRaised
import com.example.viewmodel.SkylemViewModel

@Composable
fun SkylemApp(viewModel: SkylemViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Collect toast/snackbar feedback
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Refresh drives & All Files Access status when returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshVolumes()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Live mount/unmount listener for SD cards & USB drives (/mnt/media_rw/xxxx-xxxx/)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.refreshVolumes()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addDataScheme("file")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    // SAF OpenDocument (open any single file from anywhere)
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.openExternalUri(uri)
        }
    }

    // SAF OpenDocumentTree (link SD card / USB OTG / /mnt/media_rw volume / any folder)
    val linkFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onSafTreeLinked(uri)
        }
    }

    val requestAllFilesAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        } else {
            viewModel.emitMessage("Storage permission granted on this Android version")
        }
    }

    // First-launch All Files Access permission gate
    if (!state.hasAllFilesAccess && !state.permissionPromptDismissed && !state.reader.isOpen) {
        AllFilesPermissionScreen(
            onGrantClick = requestAllFilesAccess,
            onContinueLimited = viewModel::dismissPermissionPrompt,
        )
        return
    }

    // Dedicated System Info screen opened from Settings
    if (state.isSystemInfoOpen && !state.reader.isOpen) {
        SystemInfoScreen(
            hasAllFilesAccess = state.hasAllFilesAccess,
            mountedVolumesCount = state.volumes.size,
            onBack = viewModel::closeSystemInfo,
        )
        return
    }

    // Full-screen immersive large-file reader takes over cleanly when active
    if (state.reader.isOpen) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = InkPrimary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            },
            containerColor = Color.Transparent,
        ) { innerPadding ->
            LargeFileReaderScreen(
                reader = state.reader,
                onClose = viewModel::closeReader,
                onViewportBudgetChanged = viewModel::updateViewportCharBudget,
                onNextWindow = viewModel::stepForwardWindow,
                onPrevWindow = viewModel::stepBackwardWindow,
                onScrubToFraction = viewModel::jumpToPercent,
                onJumpToLine = viewModel::jumpToLine,
                onToggleLineNumbers = viewModel::toggleLineNumbers,
                onToggleWordWrap = viewModel::toggleWordWrap,
                onFontSizeChange = viewModel::updateFontSize,
                onToggleSearchBar = viewModel::setSearchBarVisible,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onToggleSearchCase = viewModel::toggleSearchCaseSensitive,
                onRunSearch = viewModel::runFileSearch,
                onCancelSearch = viewModel::cancelFileSearch,
                onNextMatch = viewModel::nextSearchHit,
                onPrevMatch = viewModel::previousSearchHit,
                onJumpToHit = { viewModel.jumpToSearchHit(it) },
                onMessage = viewModel::emitMessage,
                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
            )
        }
        return
    }

    SkylemBackdrop(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = InkPrimary,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        SkylemNavRail(
                            activeTab = state.activeTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AnimatedContent(
                            targetState = state.activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "SkylemTabContent",
                        ) { tab ->
                            when (tab) {
                                AppTab.DRIVES -> DrivesDashboardScreen(
                                    volumes = state.volumes,
                                    recents = state.recents,
                                    hasAllFilesAccess = state.hasAllFilesAccess,
                                    benchmarkProgress = state.benchmarkProgress,
                                    onOpenVolume = { viewModel.openVolumeInBrowser(it) },
                                    onOpenRecent = viewModel::openRecent,
                                    onPickAnyFile = { openFileLauncher.launch(arrayOf("*/*")) },
                                    onLinkFolder = { linkFolderLauncher.launch(null) },
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onRefreshVolumes = viewModel::refreshVolumes,
                                    onGenerateBenchmark = viewModel::generateTenMbBenchmark,
                                )

                                AppTab.FILES -> FileBrowserScreen(
                                    browser = state.browser,
                                    browserSettings = state.browserSettings,
                                    volumes = state.volumes,
                                    isComputingHash = state.isComputingHash,
                                    activeHashValue = state.activeHashResult,
                                    deletePreviewStats = state.deletePreviewStats,
                                    deleteProgress = state.deleteProgress,
                                    folderInfoStats = state.folderInfoStats,
                                    isBookmarked = viewModel::isBookmarked,
                                    onNavigateUp = viewModel::navigateUpInBrowser,
                                    onOpenVolume = { viewModel.openVolumeInBrowser(it) },
                                    onOpenEntry = { entry ->
                                        if (entry.isDirectory) {
                                            viewModel.openDirectoryEntry(entry)
                                        } else if (FormatUtils.isLikelyTextOrCodeFile(entry.name, entry.mimeType)) {
                                            viewModel.openFileInReader(entry.toFileSource(), entry.sizeBytes)
                                        } else {
                                            viewModel.openFileInReader(entry.toFileSource(), entry.sizeBytes)
                                        }
                                    },
                                    onBreadcrumbClick = viewModel::navigateToBreadcrumb,
                                    onFilterChange = viewModel::updateFolderFilter,
                                    onSortChange = viewModel::updateSortConfig,
                                    onToggleGrid = viewModel::toggleGridView,
                                    onRefresh = viewModel::refreshCurrentDirectory,
                                    onCreateFolder = viewModel::createFolder,
                                    onCreateFile = viewModel::createFileAndOpen,
                                    onRenameEntry = viewModel::renameEntry,
                                    onPrepareDelete = viewModel::prepareDelete,
                                    onClearDeletePreview = viewModel::clearDeletePreview,
                                    onDeleteEntry = viewModel::deleteEntry,
                                    onStageClipboard = viewModel::stageClipboard,
                                    onPasteHere = viewModel::pasteClipboardHere,
                                    onClearClipboard = viewModel::clearClipboard,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onComputeHash = viewModel::computePropertiesHash,
                                    onClearHash = viewModel::clearPropertiesHash,
                                    onLoadFolderInfo = viewModel::loadFolderInfo,
                                    onClearFolderInfo = viewModel::clearFolderInfo,
                                    onPickAnyFile = { openFileLauncher.launch(arrayOf("*/*")) },
                                    onLinkFolder = { linkFolderLauncher.launch(null) },
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onMessage = viewModel::emitMessage,
                                )

                                AppTab.STARRED -> StarredScreen(
                                    bookmarks = state.bookmarks,
                                    recents = state.recents,
                                    onOpenBookmark = viewModel::openBookmark,
                                    onRemoveBookmark = viewModel::removeBookmark,
                                    onOpenRecent = viewModel::openRecent,
                                    onClearRecents = viewModel::clearRecents,
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = state.reader.settings,
                                    browserSettings = state.browserSettings,
                                    accentPreset = state.accentPreset,
                                    hasAllFilesAccess = state.hasAllFilesAccess,
                                    linkedSafTrees = state.linkedSafTrees,
                                    onFontSizeChange = viewModel::updateFontSize,
                                    onToggleWordWrap = viewModel::toggleWordWrap,
                                    onToggleTelemetry = viewModel::toggleWindowTelemetry,
                                    onTabWidthChange = viewModel::updateTabWidth,
                                    onUpdateBrowserSettings = viewModel::updateBrowserSettings,
                                    onAccentPresetChange = viewModel::updateAccentPreset,
                                    onRequestAllFilesAccess = requestAllFilesAccess,
                                    onLinkFolder = { linkFolderLauncher.launch(null) },
                                    onRemoveLinkedTree = viewModel::removeLinkedSafTree,
                                    onOpenSystemInfo = viewModel::openSystemInfo,
                                )
                            }
                        }

                        if (!useRail) {
                            SkylemBottomNavBar(
                                activeTab = state.activeTab,
                                onSelectTab = viewModel::selectTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcons(tab: AppTab): Pair<ImageVector, ImageVector> = when (tab) {
    AppTab.DRIVES -> Icons.Rounded.Storage to Icons.Outlined.Storage
    AppTab.FILES -> Icons.Rounded.Folder to Icons.Outlined.Folder
    AppTab.STARRED -> Icons.Rounded.Star to Icons.Outlined.StarBorder
    AppTab.SETTINGS -> Icons.Rounded.Settings to Icons.Outlined.Settings
}

@Composable
private fun SkylemBottomNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .neumorphicRaised(cornerRadius = 26.dp, elevation = 10.dp, surfaceColor = SkySurfaceRaised)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val (filled, outlined) = tabIcons(tab)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) {
                            Brush.linearGradient(listOf(SkyPrimaryLight.copy(alpha = 0.25f), SkyPrimary.copy(alpha = 0.14f)))
                        } else {
                            Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelectTab(tab) }
                    .testTag("nav_tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) filled else outlined,
                    contentDescription = tab.label,
                    tint = if (selected) SkyPrimaryDeep else InkMuted,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) SkyPrimaryDeep else InkMuted,
                )
            }
        }
    }
}

@Composable
private fun SkylemNavRail(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(88.dp)
            .padding(vertical = 20.dp, horizontal = 10.dp)
            .neumorphicRaised(cornerRadius = 26.dp, elevation = 8.dp)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val (filled, outlined) = tabIcons(tab)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(60.dp)
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) SkyPrimary.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTab(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (selected) filled else outlined,
                    contentDescription = tab.label,
                    tint = if (selected) SkyPrimaryDeep else InkMuted,
                    modifier = Modifier.size(23.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) SkyPrimaryDeep else InkMuted,
                )
            }
        }
    }
}

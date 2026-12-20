package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CodeLanguage
import com.example.core.FileSource
import com.example.core.FormatUtils
import com.example.core.IndexProgress
import com.example.core.LanguageRegistry
import com.example.core.LargeFileReaderEngine
import com.example.core.ReaderWindow
import com.example.core.SearchHit
import com.example.core.SearchProgress
import com.example.data.AppTab
import com.example.data.BookmarkEntry
import com.example.data.BreadcrumbSegment
import com.example.data.BrowserSettings
import com.example.data.ClipboardItem
import com.example.data.ClipboardMode
import com.example.data.DeleteProgress
import com.example.data.FileEntry
import com.example.data.FolderDeleteStats
import com.example.data.FolderInfoStats
import com.example.data.PreferencesRepository
import com.example.data.ReaderSettings
import com.example.data.RecentFileEntry
import com.example.data.SortConfig
import com.example.data.SortField
import com.example.data.StorageManagerHelper
import com.example.data.StorageVolumeInfo
import com.example.data.UiAccentPreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class BrowserUiState(
    val currentPathOrUri: String = "",
    val currentLabel: String = "Files",
    val isSafMode: Boolean = false,
    val activeSafTreeUri: String? = null,
    val breadcrumbs: List<BreadcrumbSegment> = emptyList(),
    val rawEntries: List<FileEntry> = emptyList(),
    val displayEntries: List<FileEntry> = emptyList(),
    val filterQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sortConfig: SortConfig = SortConfig(),
    val isGridView: Boolean = false,
    val clipboard: ClipboardItem? = null,
    val isNavigatingInsideVolume: Boolean = false,
)

data class ReaderUiState(
    val isOpen: Boolean = false,
    val source: FileSource? = null,
    val language: CodeLanguage = CodeLanguage.PLAIN,
    val showLineNumbers: Boolean = false,
    val window: ReaderWindow? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val indexProgress: IndexProgress = IndexProgress(false, 0L, 0L, 1L),
    val searchQuery: String = "",
    val searchCaseSensitive: Boolean = false,
    val isSearchBarVisible: Boolean = false,
    val searchProgress: SearchProgress? = null,
    val activeMatchByteOffset: Long? = null,
    val visibleCharBudget: Int = 2200,
    val settings: ReaderSettings = ReaderSettings(),
    val scrollJumpCounter: Int = 0,
)

data class SkylemUiState(
    val activeTab: AppTab = AppTab.DRIVES,
    val hasAllFilesAccess: Boolean = false,
    val permissionPromptDismissed: Boolean = false,
    val isSystemInfoOpen: Boolean = false,
    val accentPreset: UiAccentPreset = UiAccentPreset.SKY,
    val browserSettings: BrowserSettings = BrowserSettings(),
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val linkedSafTrees: List<Pair<String, String>> = emptyList(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val recents: List<RecentFileEntry> = emptyList(),
    val browser: BrowserUiState = BrowserUiState(),
    val reader: ReaderUiState = ReaderUiState(),
    val benchmarkProgress: Float? = null,
    val isComputingHash: Boolean = false,
    val activeHashResult: String? = null,
    val deletePreviewStats: FolderDeleteStats? = null,
    val deleteProgress: DeleteProgress? = null,
    val folderInfoStats: FolderInfoStats? = null,
)

class SkylemViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository(application)
    val storageHelper = StorageManagerHelper(application)
    private val readerEngine = LargeFileReaderEngine(application)

    private val _uiState = MutableStateFlow(SkylemUiState())
    val uiState: StateFlow<SkylemUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var indexJob: Job? = null
    private var searchJob: Job? = null
    private var windowJob: Job? = null
    private var folderInfoJob: Job? = null

    private val historyStack = ArrayDeque<BreadcrumbSegment>()

    init {
        val settings = prefs.loadReaderSettings()
        val browserSettings = prefs.loadBrowserSettings()
        val accentPreset = prefs.loadAccentPreset()
        val sort = prefs.loadSortConfig()
        val grid = prefs.loadGridView()
        val bookmarks = prefs.loadBookmarks()
        val recents = prefs.loadRecents()
        val linkedTrees = prefs.loadLinkedSafTrees()

        _uiState.update {
            it.copy(
                hasAllFilesAccess = storageHelper.hasAllFilesAccess(),
                accentPreset = accentPreset,
                browserSettings = browserSettings,
                linkedSafTrees = linkedTrees,
                bookmarks = bookmarks,
                recents = recents,
                browser = it.browser.copy(sortConfig = sort, isGridView = grid),
                reader = it.reader.copy(settings = settings),
            )
        }
        refreshVolumes()

        // Default browser path starts on Internal Storage if readable, otherwise Skylem Workspace
        val initialVol = _uiState.value.volumes.firstOrNull { it.isReadable && !it.isSafUri }
        if (initialVol != null) {
            openVolumeInBrowser(initialVol, switchTab = false)
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.DRIVES) {
            refreshVolumes()
        }
    }

    fun refreshVolumes() {
        val linked = prefs.loadLinkedSafTrees()
        val hasAccess = storageHelper.hasAllFilesAccess()
        val vols = storageHelper.discoverVolumes(linked)
        _uiState.update {
            it.copy(
                hasAllFilesAccess = hasAccess,
                linkedSafTrees = linked,
                volumes = vols,
            )
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    // ---- Browser & Volume Navigation ----

    fun openVolumeInBrowser(volume: StorageVolumeInfo, switchTab: Boolean = true) {
        historyStack.clear()
        val rootSeg = BreadcrumbSegment(
            label = volume.label,
            pathOrUri = volume.pathOrUri,
            isSafUri = volume.isSafUri,
            rootTreeUri = if (volume.isSafUri) volume.pathOrUri else null,
        )
        historyStack.addLast(rootSeg)
        _uiState.update {
            it.copy(
                activeTab = if (switchTab) AppTab.FILES else it.activeTab,
                browser = it.browser.copy(filterQuery = ""),
            )
        }
        loadDirectory(rootSeg)
    }

    fun openDirectoryEntry(entry: FileEntry) {
        if (!entry.isDirectory) return
        val currentTree = _uiState.value.browser.activeSafTreeUri
        val seg = BreadcrumbSegment(
            label = entry.name,
            pathOrUri = entry.pathOrUri,
            isSafUri = entry.isSafUri,
            rootTreeUri = if (entry.isSafUri) (entry.parentTreeUri ?: currentTree) else null,
        )
        historyStack.addLast(seg)
        _uiState.update { it.copy(browser = it.browser.copy(filterQuery = "")) }
        loadDirectory(seg)
    }

    fun navigateToBreadcrumb(index: Int) {
        if (index < 0 || index >= historyStack.size) return
        val target = historyStack.elementAt(index)
        while (historyStack.size > index + 1) {
            historyStack.removeLast()
        }
        _uiState.update { it.copy(browser = it.browser.copy(filterQuery = "")) }
        loadDirectory(target)
    }

    fun canNavigateUpInBrowser(): Boolean = historyStack.size > 1

    fun navigateUpInBrowser(): Boolean {
        if (historyStack.size <= 1) return false
        historyStack.removeLast()
        val parent = historyStack.last()
        _uiState.update { it.copy(browser = it.browser.copy(filterQuery = "")) }
        loadDirectory(parent)
        return true
    }

    fun refreshCurrentDirectory() {
        val current = historyStack.lastOrNull() ?: return
        loadDirectory(current)
    }

    private fun loadDirectory(segment: BreadcrumbSegment) {
        val crumbs = historyStack.toList()
        _uiState.update {
            it.copy(
                browser = it.browser.copy(
                    currentPathOrUri = segment.pathOrUri,
                    currentLabel = segment.label,
                    isSafMode = segment.isSafUri,
                    activeSafTreeUri = segment.rootTreeUri,
                    breadcrumbs = crumbs,
                    isLoading = true,
                    errorMessage = null,
                    isNavigatingInsideVolume = crumbs.size > 1,
                ),
            )
        }
        viewModelScope.launch {
            val result = if (segment.isSafUri && segment.rootTreeUri != null) {
                val docUriArg = if (segment.pathOrUri == segment.rootTreeUri) null else segment.pathOrUri
                storageHelper.listSafDirectory(segment.rootTreeUri, docUriArg)
            } else {
                storageHelper.listLocalDirectory(segment.pathOrUri)
            }
            result.onSuccess { entries ->
                _uiState.update { state ->
                    val filteredSorted = applyFilterAndSort(
                        entries,
                        state.browser.filterQuery,
                        state.browser.sortConfig,
                        state.browserSettings.showHiddenFiles,
                    )
                    state.copy(
                        browser = state.browser.copy(
                            rawEntries = entries,
                            displayEntries = filteredSorted,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
                // Lazily enrich folder child counts for SAF linked drives
                if (segment.isSafUri && segment.rootTreeUri != null) {
                    enrichSafFolderCounts(segment.rootTreeUri, entries)
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        browser = state.browser.copy(
                            rawEntries = emptyList(),
                            displayEntries = emptyList(),
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to read folder",
                        ),
                    )
                }
            }
        }
    }

    fun updateFolderFilter(query: String) {
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    filterQuery = query,
                    displayEntries = applyFilterAndSort(
                        state.browser.rawEntries,
                        query,
                        state.browser.sortConfig,
                        state.browserSettings.showHiddenFiles,
                    ),
                ),
            )
        }
    }

    fun updateSortConfig(config: SortConfig) {
        prefs.saveSortConfig(config)
        _uiState.update { state ->
            state.copy(
                browser = state.browser.copy(
                    sortConfig = config,
                    displayEntries = applyFilterAndSort(
                        state.browser.rawEntries,
                        state.browser.filterQuery,
                        config,
                        state.browserSettings.showHiddenFiles,
                    ),
                ),
            )
        }
    }

    fun toggleGridView() {
        val next = !_uiState.value.browser.isGridView
        prefs.saveGridView(next)
        _uiState.update { it.copy(browser = it.browser.copy(isGridView = next)) }
    }

    fun dismissPermissionPrompt() {
        _uiState.update { it.copy(permissionPromptDismissed = true) }
    }

    fun openSystemInfo() {
        _uiState.update { it.copy(isSystemInfoOpen = true) }
    }

    fun closeSystemInfo() {
        _uiState.update { it.copy(isSystemInfoOpen = false) }
    }

    fun updateAccentPreset(preset: UiAccentPreset) {
        prefs.saveAccentPreset(preset)
        _uiState.update { it.copy(accentPreset = preset) }
    }

    fun updateBrowserSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val next = transform(_uiState.value.browserSettings)
        prefs.saveBrowserSettings(next)
        _uiState.update { state ->
            state.copy(
                browserSettings = next,
                browser = state.browser.copy(
                    displayEntries = applyFilterAndSort(
                        state.browser.rawEntries,
                        state.browser.filterQuery,
                        state.browser.sortConfig,
                        next.showHiddenFiles,
                    ),
                ),
            )
        }
    }

    private fun applyFilterAndSort(
        entries: List<FileEntry>,
        query: String,
        sort: SortConfig,
        showHiddenFiles: Boolean,
    ): List<FileEntry> {
        val visible = if (showHiddenFiles) entries else entries.filterNot { it.name.startsWith(".") }
        val filtered = if (query.isBlank()) {
            visible
        } else {
            val q = query.trim().lowercase(Locale.ROOT)
            visible.filter { it.name.lowercase(Locale.ROOT).contains(q) }
        }
        val comparator = Comparator<FileEntry> { a, b ->
            if (sort.foldersFirst && a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val raw = when (sort.field) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                SortField.DATE -> a.lastModifiedMillis.compareTo(b.lastModifiedMillis)
                SortField.TYPE -> {
                    val ea = FormatUtils.fileExtension(a.name)
                    val eb = FormatUtils.fileExtension(b.name)
                    val c = ea.compareTo(eb, ignoreCase = true)
                    if (c != 0) c else a.name.compareTo(b.name, ignoreCase = true)
                }
            }
            if (sort.ascending) raw else -raw
        }
        return filtered.sortedWith(comparator)
    }

    // ---- File Manager CRUD Operations ----

    fun createFolder(name: String) {
        val b = _uiState.value.browser
        val targetParent = if (b.isSafMode && b.activeSafTreeUri != null && b.currentPathOrUri == b.activeSafTreeUri) {
            val docId = DocumentsContract.getTreeDocumentId(Uri.parse(b.activeSafTreeUri))
            DocumentsContract.buildDocumentUriUsingTree(Uri.parse(b.activeSafTreeUri), docId).toString()
        } else {
            b.currentPathOrUri
        }
        viewModelScope.launch {
            storageHelper.createFolder(targetParent, b.isSafMode, b.activeSafTreeUri, name)
                .onSuccess {
                    emitMessage("Folder created")
                    refreshCurrentDirectory()
                }
                .onFailure { emitMessage(it.message ?: "Failed to create folder") }
        }
    }

    fun createFileAndOpen(name: String) {
        val b = _uiState.value.browser
        val targetParent = if (b.isSafMode && b.activeSafTreeUri != null && b.currentPathOrUri == b.activeSafTreeUri) {
            val docId = DocumentsContract.getTreeDocumentId(Uri.parse(b.activeSafTreeUri))
            DocumentsContract.buildDocumentUriUsingTree(Uri.parse(b.activeSafTreeUri), docId).toString()
        } else {
            b.currentPathOrUri
        }
        viewModelScope.launch {
            storageHelper.createFile(targetParent, b.isSafMode, b.activeSafTreeUri, name)
                .onSuccess { created ->
                    emitMessage("Created ${created.name}")
                    refreshCurrentDirectory()
                    openFileInReader(created.toFileSource(), created.sizeBytes)
                }
                .onFailure { emitMessage(it.message ?: "Failed to create file") }
        }
    }

    fun renameEntry(entry: FileEntry, newName: String) {
        viewModelScope.launch {
            storageHelper.renameEntry(entry, newName)
                .onSuccess {
                    emitMessage("Renamed to $newName")
                    refreshCurrentDirectory()
                }
                .onFailure { emitMessage(it.message ?: "Rename failed") }
        }
    }

    private fun enrichSafFolderCounts(treeUri: String, entries: List<FileEntry>) {
        val folders = entries.filter { it.isDirectory && it.documentId != null && it.folderCount < 0 }
        if (folders.isEmpty()) return
        viewModelScope.launch {
            val updates = HashMap<String, StorageManagerHelper.QuadCounts>()
            for (folder in folders) {
                val docId = folder.documentId ?: continue
                val counts = storageHelper.countSafDirectoryChildren(treeUri, docId)
                if (counts != null) {
                    updates[folder.id] = counts
                }
            }
            if (updates.isNotEmpty()) {
                _uiState.update { state ->
                    val updatedRaw = state.browser.rawEntries.map { entry ->
                        val c = updates[entry.id]
                        if (c != null) {
                            entry.copy(
                                folderCount = c.folders,
                                fileCount = c.files,
                                hiddenFolderCount = c.hiddenFolders,
                                hiddenFileCount = c.hiddenFiles,
                            )
                        } else {
                            entry
                        }
                    }
                    state.copy(
                        browser = state.browser.copy(
                            rawEntries = updatedRaw,
                            displayEntries = applyFilterAndSort(
                                updatedRaw,
                                state.browser.filterQuery,
                                state.browser.sortConfig,
                                state.browserSettings.showHiddenFiles,
                            ),
                        ),
                    )
                }
            }
        }
    }

    fun prepareDelete(entry: FileEntry) {
        if (!entry.isDirectory) {
            _uiState.update {
                it.copy(
                    deletePreviewStats = FolderDeleteStats(
                        isCalculating = false,
                        subFolderCount = 0,
                        fileCount = 1,
                        totalBytes = entry.sizeBytes.coerceAtLeast(0L),
                    ),
                )
            }
            return
        }
        _uiState.update { it.copy(deletePreviewStats = FolderDeleteStats(isCalculating = true)) }
        viewModelScope.launch {
            val stats = storageHelper.countFolderContentsForDelete(entry)
            _uiState.update { it.copy(deletePreviewStats = stats) }
        }
    }

    fun clearDeletePreview() {
        _uiState.update { it.copy(deletePreviewStats = null) }
    }

    fun deleteEntry(entry: FileEntry) {
        val stats = _uiState.value.deletePreviewStats ?: FolderDeleteStats(
            isCalculating = false,
            subFolderCount = 0,
            fileCount = if (entry.isDirectory) 0 else 1,
            totalBytes = entry.sizeBytes.coerceAtLeast(0L),
        )
        _uiState.update {
            it.copy(
                deletePreviewStats = null,
                deleteProgress = DeleteProgress(
                    targetName = entry.name,
                    isDirectory = entry.isDirectory,
                    deletedFolders = 0,
                    totalFolders = if (entry.isDirectory) stats.totalFoldersIncludingRoot else 0,
                    deletedFiles = 0,
                    totalFiles = if (entry.isDirectory) stats.fileCount else 1,
                    currentItemName = entry.name,
                    isRunning = true,
                ),
            )
        }
        viewModelScope.launch {
            storageHelper.deleteEntryWithProgress(entry, stats) { progress ->
                _uiState.update { it.copy(deleteProgress = progress) }
            }.onSuccess { done ->
                _uiState.update { it.copy(deleteProgress = null) }
                val summary = if (entry.isDirectory) {
                    val insideCount = done.subFoldersDeleted
                    "Deleted ${done.deletedFolders} ${if (done.deletedFolders == 1) "folder" else "folders"}" +
                        (if (insideCount > 0) " ($insideCount inside)" else "") +
                        " & ${done.deletedFiles} ${if (done.deletedFiles == 1) "file" else "files"}"
                } else {
                    "Deleted \"${entry.name}\""
                }
                emitMessage(summary)
                refreshCurrentDirectory()
                refreshVolumes()
            }.onFailure { err ->
                _uiState.update { it.copy(deleteProgress = null) }
                emitMessage(err.message ?: "Delete failed")
                refreshCurrentDirectory()
            }
        }
    }

    fun stageClipboard(entry: FileEntry, mode: ClipboardMode) {
        _uiState.update { it.copy(browser = it.browser.copy(clipboard = ClipboardItem(entry, mode))) }
        emitMessage(
            if (mode == ClipboardMode.COPY) "Copied ${entry.name} — navigate & tap Paste"
            else "Ready to move ${entry.name} — navigate & tap Paste",
        )
    }

    fun clearClipboard() {
        _uiState.update { it.copy(browser = it.browser.copy(clipboard = null)) }
    }

    fun pasteClipboardHere() {
        val b = _uiState.value.browser
        val clip = b.clipboard ?: return
        val targetParent = if (b.isSafMode && b.activeSafTreeUri != null && b.currentPathOrUri == b.activeSafTreeUri) {
            val docId = DocumentsContract.getTreeDocumentId(Uri.parse(b.activeSafTreeUri))
            DocumentsContract.buildDocumentUriUsingTree(Uri.parse(b.activeSafTreeUri), docId).toString()
        } else {
            b.currentPathOrUri
        }
        viewModelScope.launch {
            storageHelper.pasteEntry(clip, targetParent, b.isSafMode, b.activeSafTreeUri)
                .onSuccess {
                    _uiState.update { it.copy(browser = it.browser.copy(clipboard = null)) }
                    emitMessage(if (clip.mode == ClipboardMode.MOVE) "Moved successfully" else "Copied successfully")
                    refreshCurrentDirectory()
                    refreshVolumes()
                }
                .onFailure { emitMessage(it.message ?: "Paste failed") }
        }
    }

    fun computePropertiesHash(entry: FileEntry) {
        _uiState.update { it.copy(isComputingHash = true, activeHashResult = null) }
        viewModelScope.launch {
            storageHelper.computeSha256(entry)
                .onSuccess { hash ->
                    _uiState.update { it.copy(isComputingHash = false, activeHashResult = hash) }
                }
                .onFailure {
                    _uiState.update { it.copy(isComputingHash = false, activeHashResult = "Unavailable") }
                }
        }
    }

    fun clearPropertiesHash() {
        _uiState.update { it.copy(isComputingHash = false, activeHashResult = null) }
    }

    fun loadFolderInfo(entry: FileEntry) {
        folderInfoJob?.cancel()
        _uiState.update { it.copy(folderInfoStats = FolderInfoStats(isCalculating = true)) }
        folderInfoJob = viewModelScope.launch {
            val finalStats = storageHelper.scanFolderInfo(entry) { progress ->
                _uiState.update { it.copy(folderInfoStats = progress) }
            }
            _uiState.update { it.copy(folderInfoStats = finalStats) }
        }
    }

    fun clearFolderInfo() {
        folderInfoJob?.cancel()
        folderInfoJob = null
        _uiState.update { it.copy(folderInfoStats = null) }
    }

    // ---- SAF Tree & External File Intake ----

    fun onSafTreeLinked(uri: Uri) {
        val context = getApplication<Application>()
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val uriStr = uri.toString()
        val label = storageHelper.labelForSafTree(uri)
        val updated = _uiState.value.linkedSafTrees.filterNot { it.first == uriStr } + (uriStr to label)
        prefs.saveLinkedSafTrees(updated)
        refreshVolumes()
        val vol = _uiState.value.volumes.firstOrNull { it.pathOrUri == uriStr }
        if (vol != null) {
            emitMessage("Linked \"$label\"")
            openVolumeInBrowser(vol, switchTab = true)
        }
    }

    fun removeLinkedSafTree(uriStr: String) {
        val context = getApplication<Application>()
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uriStr), flags)
        }
        val updated = _uiState.value.linkedSafTrees.filterNot { it.first == uriStr }
        prefs.saveLinkedSafTrees(updated)
        refreshVolumes()
        emitMessage("Unlinked folder")
    }

    fun openExternalUri(uri: Uri) {
        if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            openFileInReader(FileSource.LocalFile(f.absolutePath), f.length())
            return
        }
        val (name, size) = storageHelper.resolveDocumentMetadata(uri)
        openFileInReader(
            source = FileSource.ContentUri(
                uriString = uri.toString(),
                displayName = name,
                sizeHint = size,
                providerPath = name,
            ),
            sizeHint = size,
        )
    }

    // ---- Bookmarks & Recents ----

    fun isBookmarked(key: String): Boolean = _uiState.value.bookmarks.any { it.key == key }

    fun toggleBookmark(entry: FileEntry) {
        val key = if (entry.isSafUri) entry.pathOrUri else "file://${entry.pathOrUri}"
        val current = _uiState.value.bookmarks
        val updated = if (current.any { it.key == key }) {
            emitMessage("Removed from Starred")
            current.filterNot { it.key == key }
        } else {
            emitMessage("Added to Starred")
            listOf(
                BookmarkEntry(
                    key = key,
                    name = entry.name,
                    pathOrUri = entry.pathOrUri,
                    isDirectory = entry.isDirectory,
                    isSafUri = entry.isSafUri,
                    sizeBytes = entry.sizeBytes,
                    rootTreeUri = entry.parentTreeUri,
                    addedAtMillis = System.currentTimeMillis(),
                ),
            ) + current
        }
        prefs.saveBookmarks(updated)
        _uiState.update { it.copy(bookmarks = updated) }
    }

    fun removeBookmark(key: String) {
        val updated = _uiState.value.bookmarks.filterNot { it.key == key }
        prefs.saveBookmarks(updated)
        _uiState.update { it.copy(bookmarks = updated) }
    }

    fun openBookmark(bookmark: BookmarkEntry) {
        if (bookmark.isDirectory) {
            historyStack.clear()
            val seg = BreadcrumbSegment(
                label = bookmark.name,
                pathOrUri = bookmark.pathOrUri,
                isSafUri = bookmark.isSafUri,
                rootTreeUri = bookmark.rootTreeUri,
            )
            historyStack.addLast(seg)
            _uiState.update { it.copy(activeTab = AppTab.FILES) }
            loadDirectory(seg)
        } else {
            val source = if (bookmark.isSafUri) {
                FileSource.ContentUri(bookmark.pathOrUri, bookmark.name, bookmark.sizeBytes, bookmark.name)
            } else {
                FileSource.LocalFile(bookmark.pathOrUri)
            }
            openFileInReader(source, bookmark.sizeBytes)
        }
    }

    fun openRecent(recent: RecentFileEntry) {
        val source = if (recent.isSafUri) {
            FileSource.ContentUri(recent.pathOrUri, recent.name, recent.sizeBytes, recent.name)
        } else {
            FileSource.LocalFile(recent.pathOrUri)
        }
        openFileInReader(source, recent.sizeBytes, initialOffset = recent.lastOffsetBytes)
    }

    fun clearRecents() {
        prefs.saveRecents(emptyList())
        _uiState.update { it.copy(recents = emptyList()) }
        emitMessage("Recent history cleared")
    }

    // ---- Benchmark Generator ----

    fun generateTenMbBenchmark() {
        if (_uiState.value.benchmarkProgress != null) return
        _uiState.update { it.copy(benchmarkProgress = 0.02f) }
        viewModelScope.launch {
            storageHelper.createBenchmarkFile { p ->
                _uiState.update { it.copy(benchmarkProgress = p) }
            }.onSuccess { entry ->
                _uiState.update { it.copy(benchmarkProgress = null) }
                emitMessage("Created 10 MB Java sample — opening smoothly")
                refreshVolumes()
                openFileInReader(entry.toFileSource(), entry.sizeBytes)
            }.onFailure { err ->
                _uiState.update { it.copy(benchmarkProgress = null) }
                emitMessage(err.message ?: "Failed to create sample")
            }
        }
    }

    // ---- Windowed Large File Reader ----

    fun openFileInReader(
        source: FileSource,
        sizeHint: Long = -1L,
        initialOffset: Long = 0L,
    ) {
        indexJob?.cancel()
        searchJob?.cancel()
        windowJob?.cancel()

        val language = LanguageRegistry.detect(source.displayName)
        val defaultLineNums = LanguageRegistry.defaultLineNumbersForFile(source.displayName)
        val settings = _uiState.value.reader.settings

        _uiState.update {
            it.copy(
                reader = ReaderUiState(
                    isOpen = true,
                    source = source,
                    language = language,
                    showLineNumbers = defaultLineNums,
                    window = null,
                    isLoading = true,
                    errorMessage = null,
                    indexProgress = IndexProgress(true, 0L, sizeHint.coerceAtLeast(0L), 1L),
                    visibleCharBudget = it.reader.visibleCharBudget,
                    settings = settings,
                ),
            )
        }

        viewModelScope.launch {
            val openResult = readerEngine.open(source)
            openResult.onSuccess { totalSize ->
                val budget = _uiState.value.reader.visibleCharBudget
                val safeInitial = initialOffset.coerceIn(0L, (totalSize - 1L).coerceAtLeast(0L))
                val initialWindow = readerEngine.readWindow(safeInitial, budget)
                _uiState.update {
                    it.copy(
                        reader = it.reader.copy(
                            window = initialWindow,
                            isLoading = false,
                            errorMessage = null,
                            scrollJumpCounter = it.reader.scrollJumpCounter + 1,
                        ),
                    )
                }
                recordRecent(source, totalSize, initialWindow.startByteOffset, initialWindow.startLineNumber)

                // Start background sparse line index builder
                indexJob = viewModelScope.launch {
                    readerEngine.buildLineIndex { progress ->
                        _uiState.update { it.copy(reader = it.reader.copy(indexProgress = progress)) }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        reader = it.reader.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Cannot open file",
                        ),
                    )
                }
            }
        }
    }

    fun closeReader() {
        // Persist reading position before closing
        val r = _uiState.value.reader
        val src = r.source
        val w = r.window
        if (src != null && w != null) {
            recordRecent(src, w.fileSizeBytes, w.startByteOffset, w.startLineNumber)
        }
        indexJob?.cancel()
        searchJob?.cancel()
        windowJob?.cancel()
        readerEngine.close()
        _uiState.update {
            it.copy(
                reader = it.reader.copy(
                    isOpen = false,
                    isSearchBarVisible = false,
                    searchProgress = null,
                    activeMatchByteOffset = null,
                ),
            )
        }
    }

    fun updateViewportCharBudget(budget: Int) {
        val clamped = budget.coerceIn(600, 4800)
        val current = _uiState.value.reader
        if (kotlin.math.abs(clamped - current.visibleCharBudget) < 180) return
        _uiState.update { it.copy(reader = it.reader.copy(visibleCharBudget = clamped)) }
        val w = current.window ?: return
        if (current.isOpen) {
            loadWindowAt(w.startByteOffset, bumpScrollReset = false)
        }
    }

    fun loadWindowAt(byteOffset: Long, alignToLineStart: Boolean = true, bumpScrollReset: Boolean = true) {
        if (!_uiState.value.reader.isOpen) return
        windowJob?.cancel()
        windowJob = viewModelScope.launch {
            val budget = _uiState.value.reader.visibleCharBudget
            val win = readerEngine.readWindow(byteOffset, budget, alignToLineStart = alignToLineStart)
            _uiState.update {
                it.copy(
                    reader = it.reader.copy(
                        window = win,
                        isLoading = false,
                        scrollJumpCounter = if (bumpScrollReset) it.reader.scrollJumpCounter + 1 else it.reader.scrollJumpCounter,
                    ),
                )
            }
        }
    }

    fun stepForwardWindow() {
        val win = _uiState.value.reader.window ?: return
        if (!win.canScrollForward) return
        windowJob?.cancel()
        windowJob = viewModelScope.launch {
            val nextOff = readerEngine.nextWindowOffset(win)
            if (nextOff != win.startByteOffset) {
                val nextWin = readerEngine.readWindow(nextOff, _uiState.value.reader.visibleCharBudget)
                _uiState.update {
                    it.copy(
                        reader = it.reader.copy(
                            window = nextWin,
                            scrollJumpCounter = it.reader.scrollJumpCounter + 1,
                        ),
                    )
                }
            }
        }
    }

    fun stepBackwardWindow() {
        val win = _uiState.value.reader.window ?: return
        if (!win.canScrollBack) return
        windowJob?.cancel()
        windowJob = viewModelScope.launch {
            val prevOff = readerEngine.previousWindowOffset(win.startByteOffset, _uiState.value.reader.visibleCharBudget)
            val prevWin = readerEngine.readWindow(prevOff, _uiState.value.reader.visibleCharBudget)
            _uiState.update {
                it.copy(
                    reader = it.reader.copy(
                        window = prevWin,
                        scrollJumpCounter = it.reader.scrollJumpCounter + 1,
                    ),
                )
            }
        }
    }

    fun jumpToPercent(fraction: Float) {
        val size = _uiState.value.reader.window?.fileSizeBytes ?: return
        val target = (size.toDouble() * fraction.coerceIn(0f, 1f)).toLong()
        loadWindowAt(target)
    }

    fun jumpToLine(lineNumber: Long) {
        viewModelScope.launch {
            val offset = readerEngine.findOffsetForLine(lineNumber)
            loadWindowAt(offset, alignToLineStart = true, bumpScrollReset = true)
            emitMessage("Jumped to line ${FormatUtils.formatCount(lineNumber)}")
        }
    }

    fun toggleLineNumbers() {
        _uiState.update { it.copy(reader = it.reader.copy(showLineNumbers = !it.reader.showLineNumbers)) }
    }

    fun toggleWordWrap() {
        val next = _uiState.value.reader.settings.copy(wordWrap = !_uiState.value.reader.settings.wordWrap)
        prefs.saveReaderSettings(next)
        _uiState.update { it.copy(reader = it.reader.copy(settings = next)) }
    }

    fun updateFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(10f, 22f)
        val next = _uiState.value.reader.settings.copy(fontSizeSp = clamped)
        prefs.saveReaderSettings(next)
        _uiState.update { it.copy(reader = it.reader.copy(settings = next)) }
    }

    fun toggleWindowTelemetry() {
        val next = _uiState.value.reader.settings.copy(
            showWindowTelemetry = !_uiState.value.reader.settings.showWindowTelemetry,
        )
        prefs.saveReaderSettings(next)
        _uiState.update { it.copy(reader = it.reader.copy(settings = next)) }
    }

    fun updateTabWidth(tabWidth: Int) {
        val next = _uiState.value.reader.settings.copy(tabWidth = tabWidth.coerceIn(2, 8))
        prefs.saveReaderSettings(next)
        _uiState.update { it.copy(reader = it.reader.copy(settings = next)) }
    }

    // ---- Streaming Full-File Search ----

    fun setSearchBarVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                reader = it.reader.copy(
                    isSearchBarVisible = visible,
                    searchProgress = if (!visible) null else it.reader.searchProgress,
                    activeMatchByteOffset = if (!visible) null else it.reader.activeMatchByteOffset,
                ),
            )
        }
        if (!visible) searchJob?.cancel()
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(reader = it.reader.copy(searchQuery = query)) }
    }

    fun toggleSearchCaseSensitive() {
        _uiState.update {
            it.copy(reader = it.reader.copy(searchCaseSensitive = !it.reader.searchCaseSensitive))
        }
    }

    fun runFileSearch() {
        val r = _uiState.value.reader
        val q = r.searchQuery
        if (q.isEmpty()) {
            _uiState.update { it.copy(reader = it.reader.copy(searchProgress = null, activeMatchByteOffset = null)) }
            return
        }
        searchJob?.cancel()
        var autoJumped = false
        searchJob = viewModelScope.launch {
            readerEngine.searchFile(q, r.searchCaseSensitive) { progress ->
                _uiState.update { state ->
                    state.copy(reader = state.reader.copy(searchProgress = progress))
                }
                if (!autoJumped && progress.hits.isNotEmpty()) {
                    autoJumped = true
                    jumpToSearchHit(progress.hits.first())
                }
            }
        }
    }

    fun cancelFileSearch() {
        searchJob?.cancel()
        _uiState.update { state ->
            state.copy(
                reader = state.reader.copy(
                    searchProgress = state.reader.searchProgress?.copy(isSearching = false),
                ),
            )
        }
    }

    fun nextSearchHit() {
        val prog = _uiState.value.reader.searchProgress ?: return
        if (prog.hits.isEmpty()) return
        val nextIdx = (prog.activeHitIndex + 1) % prog.hits.size
        jumpToSearchHit(prog.hits[nextIdx], nextIdx)
    }

    fun previousSearchHit() {
        val prog = _uiState.value.reader.searchProgress ?: return
        if (prog.hits.isEmpty()) return
        val prevIdx = if (prog.activeHitIndex <= 0) prog.hits.lastIndex else prog.activeHitIndex - 1
        jumpToSearchHit(prog.hits[prevIdx], prevIdx)
    }

    fun jumpToSearchHit(hit: SearchHit, explicitIndex: Int = hit.index) {
        _uiState.update { state ->
            state.copy(
                reader = state.reader.copy(
                    searchProgress = state.reader.searchProgress?.copy(activeHitIndex = explicitIndex),
                    activeMatchByteOffset = hit.byteOffset,
                ),
            )
        }
        loadWindowAt(hit.byteOffset, alignToLineStart = true, bumpScrollReset = true)
    }

    private fun recordRecent(source: FileSource, size: Long, offset: Long, line: Long) {
        val entry = RecentFileEntry(
            key = source.key,
            name = source.displayName,
            pathOrUri = when (source) {
                is FileSource.LocalFile -> source.path
                is FileSource.ContentUri -> source.uriString
            },
            isSafUri = source is FileSource.ContentUri,
            sizeBytes = size,
            lastOffsetBytes = offset,
            lastLineNumber = line,
            openedAtMillis = System.currentTimeMillis(),
        )
        val updated = listOf(entry) + _uiState.value.recents.filterNot { it.key == source.key }
        prefs.saveRecents(updated)
        _uiState.update { it.copy(recents = updated.take(25)) }
    }

    override fun onCleared() {
        folderInfoJob?.cancel()
        readerEngine.close()
        super.onCleared()
    }
}

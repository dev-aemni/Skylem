package com.example.data

import com.example.core.FileSource

enum class VolumeKind {
    INTERNAL,
    REMOVABLE_SD,
    USB_OTG,
    MEDIA_RW,
    SAF_TREE,
    APP_WORKSPACE,
}

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val pathOrUri: String,
    val kind: VolumeKind,
    val totalBytes: Long = -1L,
    val freeBytes: Long = -1L,
    val isReadable: Boolean = true,
    val isWritable: Boolean = true,
    val isSafUri: Boolean = false,
    val mountHint: String? = null,
) {
    val usedBytes: Long
        get() = if (totalBytes > 0 && freeBytes >= 0) (totalBytes - freeBytes).coerceAtLeast(0L) else 0L

    val usedFraction: Float
        get() = if (totalBytes > 0 && freeBytes >= 0) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class FileEntry(
    val id: String,
    val name: String,
    val pathOrUri: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val isSafUri: Boolean = false,
    val mimeType: String = "application/octet-stream",
    val parentTreeUri: String? = null,
    val documentId: String? = null,
    val canRead: Boolean = true,
    val canWrite: Boolean = true,
    val folderCount: Int = -1,
    val fileCount: Int = -1,
    val hiddenFolderCount: Int = 0,
    val hiddenFileCount: Int = 0,
) {
    fun displayFolderCount(includeHidden: Boolean): Int {
        if (folderCount < 0) return -1
        return if (includeHidden) folderCount else (folderCount - hiddenFolderCount).coerceAtLeast(0)
    }

    fun displayFileCount(includeHidden: Boolean): Int {
        if (fileCount < 0) return -1
        return if (includeHidden) fileCount else (fileCount - hiddenFileCount).coerceAtLeast(0)
    }

    fun toFileSource(): FileSource {
        return if (isSafUri) {
            FileSource.ContentUri(
                uriString = pathOrUri,
                displayName = name,
                sizeHint = sizeBytes,
                providerPath = name,
            )
        } else {
            FileSource.LocalFile(pathOrUri)
        }
    }
}

data class FolderDeleteStats(
    val isCalculating: Boolean = false,
    val subFolderCount: Int = 0,
    val fileCount: Int = 0,
    val totalBytes: Long = 0L,
) {
    val totalFoldersIncludingRoot: Int get() = subFolderCount + 1
}

data class FolderInfoStats(
    val isCalculating: Boolean = false,
    val totalFiles: Long = 0L,
    val totalFolders: Long = 0L,
    val hiddenFiles: Long = 0L,
    val hiddenFolders: Long = 0L,
    val directFiles: Int = 0,
    val directFolders: Int = 0,
    val totalBytes: Long = 0L,
) {
    val totalItems: Long get() = totalFiles + totalFolders
}

data class DeleteProgress(
    val targetName: String,
    val isDirectory: Boolean,
    val deletedFolders: Int = 0,
    val totalFolders: Int = 0,
    val deletedFiles: Int = 0,
    val totalFiles: Int = 0,
    val currentItemName: String = "",
    val isRunning: Boolean = true,
    val errorMessage: String? = null,
) {
    val subFoldersDeleted: Int get() = if (isDirectory) deletedFolders.coerceAtMost((totalFolders - 1).coerceAtLeast(0)) else 0
    val subFoldersTotal: Int get() = if (isDirectory) (totalFolders - 1).coerceAtLeast(0) else 0
    val fraction: Float
        get() {
            val total = (totalFolders + totalFiles).coerceAtLeast(1)
            val done = (deletedFolders + deletedFiles).coerceIn(0, total)
            return done.toFloat() / total.toFloat()
        }
}

fun formatFolderItemsLabel(folders: Int, files: Int): String {
    if (folders < 0 || files < 0) return "Folder"
    if (folders == 0 && files == 0) return "Empty"
    val fPart = if (folders > 0) "$folders ${if (folders == 1) "folder" else "folders"}" else ""
    val fiPart = if (files > 0) "$files ${if (files == 1) "file" else "files"}" else ""
    return when {
        fPart.isNotEmpty() && fiPart.isNotEmpty() -> "$fPart · $fiPart"
        fPart.isNotEmpty() -> fPart
        else -> fiPart
    }
}

data class BreadcrumbSegment(
    val label: String,
    val pathOrUri: String,
    val isSafUri: Boolean = false,
    val rootTreeUri: String? = null,
)

data class BookmarkEntry(
    val key: String,
    val name: String,
    val pathOrUri: String,
    val isDirectory: Boolean,
    val isSafUri: Boolean,
    val sizeBytes: Long,
    val rootTreeUri: String? = null,
    val addedAtMillis: Long,
)

data class RecentFileEntry(
    val key: String,
    val name: String,
    val pathOrUri: String,
    val isSafUri: Boolean,
    val sizeBytes: Long,
    val lastOffsetBytes: Long = 0L,
    val lastLineNumber: Long = 1L,
    val openedAtMillis: Long,
)

enum class SortField(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Modified"),
    TYPE("Type"),
}

data class SortConfig(
    val field: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val foldersFirst: Boolean = true,
)

enum class ClipboardMode {
    COPY,
    MOVE,
}

data class ClipboardItem(
    val entry: FileEntry,
    val mode: ClipboardMode,
)

enum class UiAccentPreset(
    val label: String,
    val primaryHex: Long,
    val deepHex: Long,
    val lightHex: Long,
) {
    SKY("Sky Blue", 0xFF2896F0, 0xFF1576D1, 0xFF63BCFF),
    TEAL("Glacier Teal", 0xFF0EA5B7, 0xFF0B7285, 0xFF56D4E3),
    INDIGO("Mist Indigo", 0xFF5C6DF2, 0xFF3E4CC4, 0xFF8F9CFF),
    SLATE("Frost Slate", 0xFF47698A, 0xFF2B4661, 0xFF7B9DBE),
}

data class BrowserSettings(
    val showHiddenFiles: Boolean = true,
    val smartFolderIcons: Boolean = true,
    val compactRows: Boolean = false,
    val showExtensionBadges: Boolean = true,
)

data class ReaderSettings(
    val fontSizeSp: Float = 13f,
    val wordWrap: Boolean = false,
    val showWindowTelemetry: Boolean = true,
    val tabWidth: Int = 4,
)

enum class AppTab(val label: String) {
    DRIVES("Drives"),
    FILES("Files"),
    STARRED("Starred"),
    SETTINGS("Settings"),
}

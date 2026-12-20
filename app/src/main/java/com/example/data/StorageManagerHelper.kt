package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.core.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

class StorageManagerHelper(private val context: Context) {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun workspaceDirectory(): File {
        return File(context.filesDir, "Skylem").apply { if (!exists()) mkdirs() }
    }

    /**
     * Discovers Internal Storage, StorageManager mounted SD/USB volumes,
     * /mnt/media_rw/xxxx-xxxx/ paths, /storage/<uuid> volumes, and persisted SAF folders.
     */
    fun discoverVolumes(linkedSafTrees: List<Pair<String, String>>): List<StorageVolumeInfo> {
        val results = mutableListOf<StorageVolumeInfo>()
        val seenPaths = mutableSetOf<String>()

        // 1. Internal Storage
        val internalDir = Environment.getExternalStorageDirectory()
        if (internalDir != null) {
            val stats = readStatFs(internalDir.absolutePath)
            val canonical = runCatching { internalDir.canonicalPath }.getOrDefault(internalDir.absolutePath)
            seenPaths.add(canonical)
            seenPaths.add(internalDir.absolutePath)
            results.add(
                StorageVolumeInfo(
                    id = "internal",
                    label = "Internal storage",
                    pathOrUri = internalDir.absolutePath,
                    kind = VolumeKind.INTERNAL,
                    totalBytes = stats.first,
                    freeBytes = stats.second,
                    isReadable = internalDir.canRead(),
                    isWritable = internalDir.canWrite(),
                    mountHint = internalDir.absolutePath,
                ),
            )
        }

        // 2. Android StorageManager volumes (detects SD cards & USB OTG reliably across API levels)
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (storageManager != null) {
            runCatching {
                storageManager.storageVolumes.forEach { vol ->
                    if (vol.isPrimary) return@forEach
                    val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        vol.directory
                    } else {
                        runCatching {
                            val getPath = vol.javaClass.getMethod("getPath")
                            val path = getPath.invoke(vol) as? String
                            path?.let { File(it) }
                        }.getOrNull()
                    }
                    val uuid = vol.uuid
                    val path = dir?.absolutePath ?: uuid?.let { "/storage/$it" } ?: return@forEach
                    val canonical = runCatching { File(path).canonicalPath }.getOrDefault(path)
                    if (!seenPaths.add(canonical)) return@forEach

                    val file = File(path)
                    val stats = readStatFs(path)
                    val desc = vol.getDescription(context)?.takeIf { it.isNotBlank() }
                        ?: uuid?.let { "Drive $it" }
                        ?: "External drive"
                    val isUsb = desc.lowercase(Locale.ROOT).contains("usb") ||
                        path.lowercase(Locale.ROOT).contains("usb")

                    // Check if a mirror /mnt/media_rw/<uuid> exists & is directly accessible
                    val mediaRwCandidate = uuid?.let { File("/mnt/media_rw/$it") }
                    val useMediaRw = mediaRwCandidate != null &&
                        mediaRwCandidate.exists() &&
                        mediaRwCandidate.canRead() &&
                        !file.canRead()
                    val finalPath = if (useMediaRw) mediaRwCandidate!!.absolutePath else path
                    val finalFile = File(finalPath)

                    results.add(
                        StorageVolumeInfo(
                            id = "vol_${uuid ?: path.hashCode()}",
                            label = desc,
                            pathOrUri = finalPath,
                            kind = when {
                                useMediaRw -> VolumeKind.MEDIA_RW
                                isUsb -> VolumeKind.USB_OTG
                                else -> VolumeKind.REMOVABLE_SD
                            },
                            totalBytes = stats.first,
                            freeBytes = stats.second,
                            isReadable = finalFile.canRead(),
                            isWritable = finalFile.canWrite(),
                            mountHint = if (uuid != null) "/mnt/media_rw/$uuid" else finalPath,
                        ),
                    )
                }
            }
        }

        // 3. Direct scan of /mnt/media_rw/xxxx-xxxx/
        val mediaRwRoot = File("/mnt/media_rw")
        runCatching {
            val children = mediaRwRoot.listFiles()
            children?.filter { it.isDirectory }?.forEach { mount ->
                val canonical = runCatching { mount.canonicalPath }.getOrDefault(mount.absolutePath)
                if (!seenPaths.add(canonical)) return@forEach
                val alreadyListedByUuid = results.any {
                    it.mountHint?.equals(mount.absolutePath, ignoreCase = true) == true
                }
                if (alreadyListedByUuid) return@forEach
                val stats = readStatFs(mount.absolutePath)
                results.add(
                    StorageVolumeInfo(
                        id = "media_rw_${mount.name}",
                        label = mount.name,
                        pathOrUri = mount.absolutePath,
                        kind = VolumeKind.MEDIA_RW,
                        totalBytes = stats.first,
                        freeBytes = stats.second,
                        isReadable = mount.canRead(),
                        isWritable = mount.canWrite(),
                        mountHint = mount.absolutePath,
                    ),
                )
            }
        }

        // 4. Direct scan of /storage/ for non-emulated removable volumes (e.g. /storage/XXXX-XXXX)
        val storageRoot = File("/storage")
        runCatching {
            storageRoot.listFiles()?.filter { dir ->
                dir.isDirectory &&
                    dir.name != "emulated" &&
                    dir.name != "self" &&
                    dir.name != "enc_emulated"
            }?.forEach { mount ->
                val canonical = runCatching { mount.canonicalPath }.getOrDefault(mount.absolutePath)
                if (!seenPaths.add(canonical)) return@forEach
                val stats = readStatFs(mount.absolutePath)
                results.add(
                    StorageVolumeInfo(
                        id = "storage_${mount.name}",
                        label = "External ${mount.name}",
                        pathOrUri = mount.absolutePath,
                        kind = VolumeKind.REMOVABLE_SD,
                        totalBytes = stats.first,
                        freeBytes = stats.second,
                        isReadable = mount.canRead(),
                        isWritable = mount.canWrite(),
                        mountHint = "/mnt/media_rw/${mount.name}",
                    ),
                )
            }
        }

        // 5. Persisted SAF linked folders (SD cards, USB OTG drives, /mnt/media_rw granted via picker)
        linkedSafTrees.forEach { (uriStr, label) ->
            results.add(
                StorageVolumeInfo(
                    id = "saf_${uriStr.hashCode()}",
                    label = label,
                    pathOrUri = uriStr,
                    kind = VolumeKind.SAF_TREE,
                    totalBytes = -1L,
                    freeBytes = -1L,
                    isReadable = true,
                    isWritable = true,
                    isSafUri = true,
                    mountHint = "Linked via Storage Access",
                ),
            )
        }

        // 6. Always-accessible Skylem local workspace
        val ws = workspaceDirectory()
        val wsStats = readStatFs(ws.absolutePath)
        results.add(
            StorageVolumeInfo(
                id = "workspace",
                label = "Skylem workspace",
                pathOrUri = ws.absolutePath,
                kind = VolumeKind.APP_WORKSPACE,
                totalBytes = wsStats.first,
                freeBytes = wsStats.second,
                isReadable = true,
                isWritable = true,
                mountHint = "Private app storage",
            ),
        )

        return results
    }

    suspend fun listLocalDirectory(path: String): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.exists()) error("Folder not found: $path")
            val children = dir.listFiles()
                ?: error("Access restricted for $path. Enable All Files Access or link this drive with the folder picker.")
            children.map { f ->
                var fCount = -1
                var fiCount = -1
                var hiddenFCount = 0
                var hiddenFiCount = 0
                if (f.isDirectory && f.canRead()) {
                    val sub = runCatching { f.listFiles() }.getOrNull()
                    if (sub != null) {
                        fCount = 0
                        fiCount = 0
                        for (child in sub) {
                            val hidden = child.name.startsWith(".")
                            if (child.isDirectory) {
                                fCount++
                                if (hidden) hiddenFCount++
                            } else {
                                fiCount++
                                if (hidden) hiddenFiCount++
                            }
                        }
                    }
                }
                FileEntry(
                    id = f.absolutePath,
                    name = f.name,
                    pathOrUri = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) -1L else f.length(),
                    lastModifiedMillis = f.lastModified(),
                    isSafUri = false,
                    mimeType = if (f.isDirectory) "vnd.android.document/directory" else FormatUtils.inferMimeType(f.name),
                    canRead = f.canRead(),
                    canWrite = f.canWrite(),
                    folderCount = fCount,
                    fileCount = fiCount,
                    hiddenFolderCount = hiddenFCount,
                    hiddenFileCount = hiddenFiCount,
                )
            }
        }
    }

    suspend fun listSafDirectory(
        treeUriString: String,
        parentDocUriString: String? = null,
    ): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = if (parentDocUriString != null) {
                DocumentsContract.getDocumentId(Uri.parse(parentDocUriString))
            } else {
                DocumentsContract.getTreeDocumentId(treeUri)
            }
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_FLAGS,
            )
            val entries = mutableListOf<FileEntry>()
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx)
                    val name = cursor.getString(nameIdx) ?: docId
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else -1L
                    val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val flags = if (flagsIdx >= 0 && !cursor.isNull(flagsIdx)) cursor.getInt(flagsIdx) else 0
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val canWrite = (flags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0 ||
                        (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0

                    entries.add(
                        FileEntry(
                            id = docUri.toString(),
                            name = name,
                            pathOrUri = docUri.toString(),
                            isDirectory = isDir,
                            sizeBytes = if (isDir) -1L else size,
                            lastModifiedMillis = mod,
                            isSafUri = true,
                            mimeType = mime,
                            parentTreeUri = treeUriString,
                            documentId = docId,
                            canRead = true,
                            canWrite = canWrite,
                        ),
                    )
                }
            } ?: error("Unable to query linked folder.")
            entries
        }
    }

    fun resolveDocumentMetadata(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0 && !cursor.isNull(nIdx)) name = cursor.getString(nIdx)
                    if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
                }
            }
        }
        return name to size
    }

    fun labelForSafTree(treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            when {
                docId.startsWith("primary:") -> docId.removePrefix("primary:").ifEmpty { "Internal (SAF)" }
                docId.contains(':') -> {
                    val vol = docId.substringBefore(':')
                    val sub = docId.substringAfter(':').trim('/')
                    if (sub.isEmpty()) "Drive $vol" else "$vol / $sub"
                }
                else -> docId.substringAfterLast('/').ifEmpty { "Linked drive" }
            }
        }.getOrDefault("Linked drive")
    }

    suspend fun createFolder(parentPathOrUri: String, isSaf: Boolean, treeUri: String?, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = name.trim()
                require(cleanName.isNotEmpty()) { "Folder name cannot be empty" }
                if (isSaf && treeUri != null) {
                    val parentUri = Uri.parse(parentPathOrUri)
                    DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        cleanName,
                    ) ?: error("Could not create folder in linked drive")
                } else {
                    val target = File(parentPathOrUri, cleanName)
                    if (target.exists()) error("An item named \"$cleanName\" already exists")
                    if (!target.mkdirs()) error("Could not create folder (permission denied)")
                }
                Unit
            }
        }

    suspend fun createFile(parentPathOrUri: String, isSaf: Boolean, treeUri: String?, name: String): Result<FileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = name.trim()
                require(cleanName.isNotEmpty()) { "File name cannot be empty" }
                if (isSaf && treeUri != null) {
                    val parentUri = Uri.parse(parentPathOrUri)
                    val mime = FormatUtils.inferMimeType(cleanName)
                    val created = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        mime,
                        cleanName,
                    ) ?: error("Could not create file")
                    FileEntry(
                        id = created.toString(),
                        name = cleanName,
                        pathOrUri = created.toString(),
                        isDirectory = false,
                        sizeBytes = 0L,
                        lastModifiedMillis = System.currentTimeMillis(),
                        isSafUri = true,
                        mimeType = mime,
                        parentTreeUri = treeUri,
                    )
                } else {
                    val target = File(parentPathOrUri, cleanName)
                    if (target.exists()) error("An item named \"$cleanName\" already exists")
                    if (!target.createNewFile()) error("Could not create file (permission denied)")
                    FileEntry(
                        id = target.absolutePath,
                        name = target.name,
                        pathOrUri = target.absolutePath,
                        isDirectory = false,
                        sizeBytes = 0L,
                        lastModifiedMillis = target.lastModified(),
                        isSafUri = false,
                        mimeType = FormatUtils.inferMimeType(target.name),
                    )
                }
            }
        }

    suspend fun renameEntry(entry: FileEntry, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = newName.trim()
            require(clean.isNotEmpty()) { "Name cannot be empty" }
            if (entry.isSafUri) {
                DocumentsContract.renameDocument(context.contentResolver, Uri.parse(entry.pathOrUri), clean)
                    ?: error("Rename failed on linked drive")
            } else {
                val src = File(entry.pathOrUri)
                val dest = File(src.parentFile, clean)
                if (dest.exists()) error("An item named \"$clean\" already exists")
                if (!src.renameTo(dest)) error("Rename failed")
            }
            Unit
        }
    }

    suspend fun countSafDirectoryChildren(
        treeUriString: String,
        docId: String,
    ): QuadCounts? = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            var folders = 0
            var files = 0
            var hiddenFolders = 0
            var hiddenFiles = 0
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else ""
                    val isDir = cursor.getString(mimeIdx) == DocumentsContract.Document.MIME_TYPE_DIR
                    val hidden = name.startsWith(".")
                    if (isDir) {
                        folders++
                        if (hidden) hiddenFolders++
                    } else {
                        files++
                        if (hidden) hiddenFiles++
                    }
                }
            } ?: return@runCatching null
            QuadCounts(folders, files, hiddenFolders, hiddenFiles)
        }.getOrNull()
    }

    data class QuadCounts(
        val folders: Int,
        val files: Int,
        val hiddenFolders: Int,
        val hiddenFiles: Int,
    )

    /**
     * Fast recursive inventory of a folder (files, nested sub-folders, and total bytes)
     * with canonical-path cycle protection against symlinks.
     */
    suspend fun countFolderContentsForDelete(entry: FileEntry): FolderDeleteStats = withContext(Dispatchers.IO) {
        if (!entry.isDirectory) {
            return@withContext FolderDeleteStats(
                isCalculating = false,
                subFolderCount = 0,
                fileCount = 1,
                totalBytes = entry.sizeBytes.coerceAtLeast(0L),
            )
        }

        if (entry.isSafUri && entry.parentTreeUri != null && entry.documentId != null) {
            var subFolders = 0
            var files = 0
            var totalBytes = 0L
            val stack = ArrayDeque<String>()
            stack.addLast(entry.documentId)
            val treeUri = Uri.parse(entry.parentTreeUri)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            )
            while (stack.isNotEmpty()) {
                val docId = stack.removeLast()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                runCatching {
                    context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                        val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        while (c.moveToNext()) {
                            val cid = c.getString(idIdx)
                            val isDir = c.getString(mimeIdx) == DocumentsContract.Document.MIME_TYPE_DIR
                            if (isDir) {
                                subFolders++
                                stack.addLast(cid)
                            } else {
                                files++
                                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) totalBytes += c.getLong(sizeIdx).coerceAtLeast(0L)
                            }
                        }
                    }
                }
            }
            return@withContext FolderDeleteStats(false, subFolders, files, totalBytes)
        }

        var subFolders = 0
        var files = 0
        var totalBytes = 0L
        val root = File(entry.pathOrUri)
        val visited = HashSet<String>()
        val stack = ArrayDeque<File>()
        runCatching { visited.add(root.canonicalPath) }
        stack.addLast(root)

        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    val canon = runCatching { child.canonicalPath }.getOrNull() ?: child.absolutePath
                    if (visited.add(canon)) {
                        subFolders++
                        stack.addLast(child)
                    }
                } else {
                    files++
                    totalBytes += child.length().coerceAtLeast(0L)
                }
            }
        }
        FolderDeleteStats(false, subFolders, files, totalBytes)
    }

    /**
     * Exact recursive folder inspection with live progress callbacks, hidden item breakdown,
     * direct child counts, and canonical-path cycle protection against symlink loops.
     */
    suspend fun scanFolderInfo(
        entry: FileEntry,
        onProgress: (FolderInfoStats) -> Unit = {},
    ): FolderInfoStats = withContext(Dispatchers.IO) {
        if (!entry.isDirectory) {
            val isHidden = entry.name.startsWith(".")
            val single = FolderInfoStats(
                isCalculating = false,
                totalFiles = 1L,
                totalFolders = 0L,
                hiddenFiles = if (isHidden) 1L else 0L,
                hiddenFolders = 0L,
                directFiles = 1,
                directFolders = 0,
                totalBytes = entry.sizeBytes.coerceAtLeast(0L),
            )
            onProgress(single)
            return@withContext single
        }

        var totalFiles = 0L
        var totalFolders = 0L
        var hiddenFiles = 0L
        var hiddenFolders = 0L
        var directFiles = 0
        var directFolders = 0
        var totalBytes = 0L
        var lastEmit = 0L

        fun emit(calculating: Boolean, force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (force || now - lastEmit >= 65L) {
                lastEmit = now
                onProgress(
                    FolderInfoStats(
                        isCalculating = calculating,
                        totalFiles = totalFiles,
                        totalFolders = totalFolders,
                        hiddenFiles = hiddenFiles,
                        hiddenFolders = hiddenFolders,
                        directFiles = directFiles,
                        directFolders = directFolders,
                        totalBytes = totalBytes,
                    ),
                )
            }
        }

        emit(calculating = true, force = true)

        if (entry.isSafUri && entry.parentTreeUri != null) {
            val treeUri = Uri.parse(entry.parentTreeUri)
            val rootDocId = entry.documentId ?: runCatching {
                DocumentsContract.getTreeDocumentId(treeUri)
            }.getOrNull()
            if (rootDocId != null) {
                val visited = HashSet<String>()
                val stack = ArrayDeque<Pair<String, Boolean>>()
                visited.add(rootDocId)
                stack.addLast(rootDocId to true)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                )
                while (stack.isNotEmpty()) {
                    coroutineContext.ensureActive()
                    val (docId, isRoot) = stack.removeLast()
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                    runCatching {
                        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                            val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                            val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                            while (c.moveToNext()) {
                                coroutineContext.ensureActive()
                                val cid = c.getString(idIdx)
                                val name = if (nameIdx >= 0 && !c.isNull(nameIdx)) c.getString(nameIdx) else ""
                                val hidden = name.startsWith(".")
                                val isDir = c.getString(mimeIdx) == DocumentsContract.Document.MIME_TYPE_DIR
                                if (isDir) {
                                    if (visited.add(cid)) {
                                        totalFolders++
                                        if (hidden) hiddenFolders++
                                        if (isRoot) directFolders++
                                        stack.addLast(cid to false)
                                    }
                                } else {
                                    totalFiles++
                                    if (hidden) hiddenFiles++
                                    if (isRoot) directFiles++
                                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                                        totalBytes += c.getLong(sizeIdx).coerceAtLeast(0L)
                                    }
                                }
                                emit(calculating = true)
                            }
                        }
                    }
                }
            }
            val result = FolderInfoStats(
                isCalculating = false,
                totalFiles = totalFiles,
                totalFolders = totalFolders,
                hiddenFiles = hiddenFiles,
                hiddenFolders = hiddenFolders,
                directFiles = directFiles,
                directFolders = directFolders,
                totalBytes = totalBytes,
            )
            onProgress(result)
            return@withContext result
        }

        val root = File(entry.pathOrUri)
        val visited = HashSet<String>()
        val stack = ArrayDeque<Pair<File, Boolean>>()
        runCatching { visited.add(root.canonicalPath) }.onFailure { visited.add(root.absolutePath) }
        stack.addLast(root to true)

        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (dir, isRoot) = stack.removeLast()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                coroutineContext.ensureActive()
                val hidden = child.name.startsWith(".")
                if (child.isDirectory) {
                    val canon = runCatching { child.canonicalPath }.getOrNull() ?: child.absolutePath
                    if (visited.add(canon)) {
                        totalFolders++
                        if (hidden) hiddenFolders++
                        if (isRoot) directFolders++
                        stack.addLast(child to false)
                    }
                } else {
                    totalFiles++
                    if (hidden) hiddenFiles++
                    if (isRoot) directFiles++
                    totalBytes += child.length().coerceAtLeast(0L)
                }
                emit(calculating = true)
            }
        }

        val finalStats = FolderInfoStats(
            isCalculating = false,
            totalFiles = totalFiles,
            totalFolders = totalFolders,
            hiddenFiles = hiddenFiles,
            hiddenFolders = hiddenFolders,
            directFiles = directFiles,
            directFolders = directFolders,
            totalBytes = totalBytes,
        )
        onProgress(finalStats)
        finalStats
    }

    /**
     * Deletes a file or folder recursively while emitting live deleted folder & file counts.
     */
    suspend fun deleteEntryWithProgress(
        entry: FileEntry,
        stats: FolderDeleteStats,
        onProgress: (DeleteProgress) -> Unit,
    ): Result<DeleteProgress> = withContext(Dispatchers.IO) {
        runCatching {
            val totalFolders = if (entry.isDirectory) stats.totalFoldersIncludingRoot else 0
            val totalFiles = if (entry.isDirectory) stats.fileCount else 1
            var deletedFolders = 0
            var deletedFiles = 0
            var lastEmit = 0L

            fun emit(currentName: String, running: Boolean = true, force: Boolean = false) {
                val now = System.currentTimeMillis()
                if (force || now - lastEmit >= 45L) {
                    lastEmit = now
                    onProgress(
                        DeleteProgress(
                            targetName = entry.name,
                            isDirectory = entry.isDirectory,
                            deletedFolders = deletedFolders,
                            totalFolders = totalFolders,
                            deletedFiles = deletedFiles,
                            totalFiles = totalFiles,
                            currentItemName = currentName,
                            isRunning = running,
                        ),
                    )
                }
            }

            emit(entry.name, running = true, force = true)

            if (entry.isSafUri) {
                val ok = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.pathOrUri))
                if (!ok) error("Delete failed on linked drive")
                if (entry.isDirectory) {
                    deletedFolders = totalFolders
                    deletedFiles = totalFiles
                } else {
                    deletedFiles = 1
                }
                val finalProg = DeleteProgress(
                    targetName = entry.name,
                    isDirectory = entry.isDirectory,
                    deletedFolders = deletedFolders,
                    totalFolders = totalFolders,
                    deletedFiles = deletedFiles,
                    totalFiles = totalFiles,
                    currentItemName = "",
                    isRunning = false,
                )
                onProgress(finalProg)
                return@runCatching finalProg
            }

            val root = File(entry.pathOrUri)
            if (!root.isDirectory) {
                if (!root.delete()) error("Could not delete \"${entry.name}\"")
                deletedFiles = 1
                val finalProg = DeleteProgress(
                    targetName = entry.name,
                    isDirectory = false,
                    deletedFolders = 0,
                    totalFolders = 0,
                    deletedFiles = 1,
                    totalFiles = 1,
                    currentItemName = "",
                    isRunning = false,
                )
                onProgress(finalProg)
                return@runCatching finalProg
            }

            // Iterative post-order traversal for safe bottom-up deletion with exact live counters
            val order = ArrayList<File>()
            val visited = HashSet<String>()
            val stack = ArrayDeque<File>()
            runCatching { visited.add(root.canonicalPath) }
            stack.addLast(root)

            while (stack.isNotEmpty()) {
                val dir = stack.removeLast()
                order.add(dir)
                val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
                for (child in children) {
                    if (child.isDirectory) {
                        val canon = runCatching { child.canonicalPath }.getOrNull() ?: child.absolutePath
                        if (visited.add(canon)) {
                            stack.addLast(child)
                        }
                    } else {
                        val name = child.name
                        if (!child.delete()) error("Could not delete file \"$name\"")
                        deletedFiles++
                        emit(name)
                    }
                }
            }

            // Delete folders from deepest child up to root
            for (i in order.size - 1 downTo 0) {
                val dir = order[i]
                val name = dir.name
                if (!dir.delete()) error("Could not delete folder \"$name\"")
                deletedFolders++
                emit(name)
            }

            val finalProg = DeleteProgress(
                targetName = entry.name,
                isDirectory = true,
                deletedFolders = deletedFolders,
                totalFolders = deletedFolders.coerceAtLeast(totalFolders),
                deletedFiles = deletedFiles,
                totalFiles = deletedFiles.coerceAtLeast(totalFiles),
                currentItemName = "",
                isRunning = false,
            )
            onProgress(finalProg)
            finalProg
        }
    }

    suspend fun deleteEntry(entry: FileEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (entry.isSafUri) {
                val ok = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.pathOrUri))
                if (!ok) error("Delete failed on linked drive")
            } else {
                val target = File(entry.pathOrUri)
                val ok = if (target.isDirectory) target.deleteRecursively() else target.delete()
                if (!ok) error("Could not delete \"${entry.name}\"")
            }
        }
    }

    suspend fun pasteEntry(
        clipboard: ClipboardItem,
        destDirPath: String,
        destIsSaf: Boolean,
        destTreeUri: String?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val srcEntry = clipboard.entry
            if (!srcEntry.isSafUri && !destIsSaf) {
                val src = File(srcEntry.pathOrUri)
                val dest = uniqueFile(File(destDirPath), src.name)
                if (clipboard.mode == ClipboardMode.MOVE) {
                    if (!src.renameTo(dest)) {
                        copyRecursiveLocal(src, dest)
                        if (src.isDirectory) src.deleteRecursively() else src.delete()
                    }
                } else {
                    copyRecursiveLocal(src, dest)
                }
            } else if (!srcEntry.isDirectory) {
                // Cross-provider single-file streaming copy/move
                val outName = srcEntry.name
                val inputStream = if (srcEntry.isSafUri) {
                    context.contentResolver.openInputStream(Uri.parse(srcEntry.pathOrUri))
                } else {
                    FileInputStream(File(srcEntry.pathOrUri))
                } ?: error("Cannot read source file")

                if (destIsSaf && destTreeUri != null) {
                    val mime = FormatUtils.inferMimeType(outName)
                    val targetUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        Uri.parse(destDirPath),
                        mime,
                        outName,
                    ) ?: error("Cannot create destination file")
                    inputStream.use { inp ->
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            inp.copyTo(out, bufferSize = 64 * 1024)
                        } ?: error("Cannot open destination stream")
                    }
                } else {
                    val destFile = uniqueFile(File(destDirPath), outName)
                    inputStream.use { inp ->
                        FileOutputStream(destFile).use { out ->
                            inp.copyTo(out, bufferSize = 64 * 1024)
                        }
                    }
                }

                if (clipboard.mode == ClipboardMode.MOVE) {
                    deleteEntry(srcEntry).getOrThrow()
                }
            } else {
                error("Copying folders across different storage providers isn't supported yet. Open both as local folders to move directories.")
            }
        }
    }

    suspend fun computeSha256(entry: FileEntry): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = if (entry.isSafUri) {
                context.contentResolver.openInputStream(Uri.parse(entry.pathOrUri))
            } else {
                FileInputStream(File(entry.pathOrUri))
            } ?: error("Cannot read file")
            stream.use { FormatUtils.computeSha256(it) }
        }
    }

    /**
     * Generates a REAL ~10.4 MB multi-language source/telemetry file on disk
     * so users can immediately stress-test Skylem's viewport + 500-char reader engine.
     */
    suspend fun createBenchmarkFile(onProgress: (Float) -> Unit): Result<FileEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(workspaceDirectory(), "Benchmarks").apply { mkdirs() }
            val file = File(dir, "skylem_benchmark_10mb.java")
            val targetBytes = 10_485_760L // 10 MB exact
            val blockTemplate = """
                // Skylem Streaming Viewport Benchmark Block #%d
                package com.skylem.benchmark.module_%d;

                import java.util.List;
                import java.util.Map;
                import java.util.concurrent.CompletableFuture;

                @SuppressWarnings("unchecked")
                public final class TelemetryProcessor_%d {
                    private static final int WINDOW_EXTRA_BUFFER_CHARS = 500;
                    private static final long CHECKPOINT_INTERVAL = 65536L;
                    private final String nodeId = "skylem-edge-node-%04d";
                    private final double calibrationFactor = 3.14159265;

                    /* Multi-line block comment verifying syntax highlight fidelity
                     * across arbitrary byte offsets in 10MB+ source files. */
                    public CompletableFuture<Map<String, Object>> processChunk(List<String> frames) {
                        int checksum = 0;
                        boolean active = true;
                        String marker = "SEARCH_NEEDLE_%05d";
                        for (int i = 0; i < frames.size(); i++) {
                            String frame = frames.get(i);
                            if (frame != null && !frame.isEmpty()) {
                                checksum += frame.hashCode() * (i + 1);
                            }
                        }
                        if (active && checksum != 0) {
                            return CompletableFuture.completedFuture(
                                Map.of("node", nodeId, "marker", marker, "buffer", WINDOW_EXTRA_BUFFER_CHARS)
                            );
                        }
                        return CompletableFuture.completedFuture(null);
                    }
                }

            """.trimIndent() + "\n\n"

            var written = 0L
            var block = 1
            file.outputStream().buffered(64 * 1024).use { out ->
                while (written < targetBytes) {
                    val chunk = String.format(Locale.US, blockTemplate, block, block % 97, block, block % 9999, block)
                    val bytes = chunk.toByteArray(Charsets.UTF_8)
                    out.write(bytes)
                    written += bytes.size
                    block++
                    if (block % 250 == 0) {
                        onProgress((written.toFloat() / targetBytes).coerceIn(0f, 1f))
                    }
                }
            }
            onProgress(1f)
            FileEntry(
                id = file.absolutePath,
                name = file.name,
                pathOrUri = file.absolutePath,
                isDirectory = false,
                sizeBytes = file.length(),
                lastModifiedMillis = file.lastModified(),
                isSafUri = false,
                mimeType = "text/x-java-source",
            )
        }
    }

    private fun copyRecursiveLocal(src: File, dest: File) {
        if (src.isDirectory) {
            dest.mkdirs()
            src.listFiles()?.forEach { child ->
                copyRecursiveLocal(child, File(dest, child.name))
            }
        } else {
            FileInputStream(src).use { inp ->
                FileOutputStream(dest).use { out ->
                    inp.copyTo(out, bufferSize = 64 * 1024)
                }
            }
        }
    }

    private fun uniqueFile(parent: File, name: String): File {
        var candidate = File(parent, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(parent, "${base}_copy$counter$ext")
            counter++
        }
        return candidate
    }

    private fun readStatFs(path: String): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(path)
            stat.totalBytes to stat.availableBytes
        }.getOrDefault(-1L to -1L)
    }
}

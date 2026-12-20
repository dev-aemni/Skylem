package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.CodeLanguage
import com.example.core.FormatUtils
import com.example.core.LanguageRegistry
import com.example.data.FileEntry
import com.example.data.VolumeKind
import com.example.ui.theme.CatArchiveTint
import com.example.ui.theme.CatBinaryTint
import com.example.ui.theme.CatCodeTint
import com.example.ui.theme.CatDataTint
import com.example.ui.theme.CatDocTint
import com.example.ui.theme.CatFolderTint
import com.example.ui.theme.CatMediaTint
import com.example.ui.theme.CatWebTint
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryLight
import java.io.File

data class FileIconSpec(val icon: ImageVector, val tint: Color)

fun fileIconSpec(name: String, isDirectory: Boolean): FileIconSpec {
    if (isDirectory) return FileIconSpec(Icons.Rounded.Folder, CatFolderTint)
    val ext = FormatUtils.fileExtension(name)
    val lang = LanguageRegistry.detect(name)
    return when {
        lang == CodeLanguage.HTML || lang == CodeLanguage.XML || lang == CodeLanguage.CSS ->
            FileIconSpec(Icons.Rounded.Html, CatWebTint)
        lang == CodeLanguage.JSON || lang == CodeLanguage.YAML || lang == CodeLanguage.TOML || lang == CodeLanguage.INI ->
            FileIconSpec(Icons.Rounded.DataObject, CatDataTint)
        lang == CodeLanguage.SHELL || lang == CodeLanguage.SQL || lang == CodeLanguage.MAKEFILE ->
            FileIconSpec(Icons.Rounded.Terminal, CatCodeTint)
        lang != CodeLanguage.PLAIN ->
            FileIconSpec(Icons.Rounded.Code, CatCodeTint)
        ext in setOf("txt", "log", "md", "markdown", "csv", "tsv", "pdf", "doc", "docx", "rtf", "nfo") ->
            FileIconSpec(Icons.Rounded.Description, CatDocTint)
        ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg", "heic") ->
            FileIconSpec(Icons.Rounded.Image, CatMediaTint)
        ext in setOf("mp4", "mkv", "mov", "avi", "webm") ->
            FileIconSpec(Icons.Rounded.Movie, CatMediaTint)
        ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac") ->
            FileIconSpec(Icons.Rounded.MusicNote, CatMediaTint)
        ext in setOf("zip", "tar", "gz", "7z", "rar", "xz", "bz2") ->
            FileIconSpec(Icons.Rounded.Archive, CatArchiveTint)
        else -> FileIconSpec(Icons.Rounded.InsertDriveFile, CatBinaryTint)
    }
}

fun volumeIcon(kind: VolumeKind): ImageVector = when (kind) {
    VolumeKind.INTERNAL -> Icons.Rounded.Smartphone
    VolumeKind.REMOVABLE_SD -> Icons.Rounded.SdStorage
    VolumeKind.USB_OTG -> Icons.Rounded.Usb
    VolumeKind.MEDIA_RW -> Icons.Rounded.Usb
    VolumeKind.SAF_TREE -> Icons.Rounded.Folder
    VolumeKind.APP_WORKSPACE -> Icons.Rounded.Workspaces
}

@Composable
fun FileTypeBadge(
    name: String,
    isDirectory: Boolean,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    pathOrUri: String = "",
    isSafUri: Boolean = false,
    enableSmartFolderIcons: Boolean = true,
) {
    val (icon, tint) = if (isDirectory) {
        val folderStyle = FolderIconMapper.resolve(
            name = name,
            pathOrUri = pathOrUri,
            isSafUri = isSafUri,
            enableSmartIcons = enableSmartFolderIcons,
            enableContentSniffing = enableSmartFolderIcons && pathOrUri.isNotEmpty(),
        )
        folderStyle.icon to folderStyle.tint
    } else {
        val spec = fileIconSpec(name, isDirectory = false)
        spec.icon to spec.tint
    }
    val bgBrush = Brush.linearGradient(
        listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.09f)),
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(1.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

fun shareFileEntry(context: Context, entry: FileEntry): Result<Unit> = runCatching {
    val uri = resolveShareableUri(context, entry)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = entry.mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ${entry.name}"))
}

fun openEntryExternally(context: Context, entry: FileEntry): Result<Unit> = runCatching {
    val uri = resolveShareableUri(context, entry)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Open ${entry.name}"))
}

private fun resolveShareableUri(context: Context, entry: FileEntry): Uri {
    return if (entry.isSafUri) {
        Uri.parse(entry.pathOrUri)
    } else {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(entry.pathOrUri),
        )
    }
}

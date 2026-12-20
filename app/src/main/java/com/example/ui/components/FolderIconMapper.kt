package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.FormatUtils
import com.example.core.LanguageRegistry
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class FolderIconStyle(
    val icon: ImageVector,
    val tint: Color,
    val badgeTag: String? = null,
)

/**
 * Samsung My Files / Android-style folder icon resolver:
 * 1) Normalizes name (lowercase, trim, strip spaces/underscores/hyphens/dots)
 * 2) Applies root-only context rules (e.g., "Android" system badge only at storage root)
 * 3) Looks up aliases in a unified Map<String, FolderIconStyle>
 * 4) Falls back to cached content sniffing on local directories
 */
object FolderIconMapper {

    private val defaultFolder = FolderIconStyle(Icons.Rounded.Folder, Color(0xFF2896F0))
    private val hiddenFolder = FolderIconStyle(Icons.Rounded.VisibilityOff, Color(0xFF64748B))
    private val androidSystemFolder = FolderIconStyle(Icons.Rounded.Android, Color(0xFF16A34A))

    private val dcimStyle = FolderIconStyle(Icons.Rounded.CameraAlt, Color(0xFF0EA5E9))
    private val picturesStyle = FolderIconStyle(Icons.Rounded.Image, Color(0xFFDB2777))
    private val screenshotsStyle = FolderIconStyle(Icons.Rounded.Screenshot, Color(0xFFEC4899))
    private val wallpapersStyle = FolderIconStyle(Icons.Rounded.Wallpaper, Color(0xFF9333EA))
    private val gifStyle = FolderIconStyle(Icons.Rounded.Gif, Color(0xFFE11D48))
    private val moviesStyle = FolderIconStyle(Icons.Rounded.Movie, Color(0xFF7C3AED))
    private val videoStyle = FolderIconStyle(Icons.Rounded.VideoLibrary, Color(0xFF6D28D9))
    private val musicStyle = FolderIconStyle(Icons.Rounded.MusicNote, Color(0xFFEF4444))
    private val audioStyle = FolderIconStyle(Icons.Rounded.AudioFile, Color(0xFFF43F5E))
    private val downloadStyle = FolderIconStyle(Icons.Rounded.Download, Color(0xFF0284C7))
    private val docsStyle = FolderIconStyle(Icons.Rounded.Description, Color(0xFF0F8A5F))
    private val audiobooksStyle = FolderIconStyle(Icons.Rounded.Headphones, Color(0xFFEA580C))
    private val podcastsStyle = FolderIconStyle(Icons.Rounded.Podcasts, Color(0xFF9333EA))
    private val ringtonesStyle = FolderIconStyle(Icons.Rounded.Notifications, Color(0xFFF59E0B))
    private val alarmsStyle = FolderIconStyle(Icons.Rounded.Alarm, Color(0xFFD97706))
    private val recordingsStyle = FolderIconStyle(Icons.Rounded.Mic, Color(0xFF0891B2))
    private val booksStyle = FolderIconStyle(Icons.Rounded.Book, Color(0xFFB45309))
    private val pdfStyle = FolderIconStyle(Icons.Rounded.PictureAsPdf, Color(0xFFDC2626))
    private val workStyle = FolderIconStyle(Icons.Rounded.Work, Color(0xFF1D4ED8))
    private val schoolStyle = FolderIconStyle(Icons.Rounded.School, Color(0xFF4338CA))
    private val receiptsStyle = FolderIconStyle(Icons.Rounded.ReceiptLong, Color(0xFF0D9488))
    private val archiveStyle = FolderIconStyle(Icons.Rounded.Archive, Color(0xFF7C3AED))
    private val backupStyle = FolderIconStyle(Icons.Rounded.Backup, Color(0xFF0369A1))
    private val bluetoothStyle = FolderIconStyle(Icons.Rounded.Bluetooth, Color(0xFF2563EB))
    private val shareStyle = FolderIconStyle(Icons.Rounded.Share, Color(0xFF0EA5E9))
    private val usbStyle = FolderIconStyle(Icons.Rounded.Usb, Color(0xFF0284C7))
    private val apkStyle = FolderIconStyle(Icons.Rounded.Android, Color(0xFF10B981))
    private val codeStyle = FolderIconStyle(Icons.Rounded.Code, Color(0xFF5B5CE6))
    private val scriptsStyle = FolderIconStyle(Icons.Rounded.Terminal, Color(0xFF334155))
    private val fontsStyle = FolderIconStyle(Icons.Rounded.FontDownload, Color(0xFF475569))
    private val themesStyle = FolderIconStyle(Icons.Rounded.Palette, Color(0xFFD946EF))
    private val trashStyle = FolderIconStyle(Icons.Rounded.DeleteOutline, Color(0xFF64748B))
    private val cacheStyle = FolderIconStyle(Icons.Rounded.Cached, Color(0xFF64748B))
    private val whatsappStyle = FolderIconStyle(Icons.Rounded.Chat, Color(0xFF16A34A))
    private val telegramStyle = FolderIconStyle(Icons.Rounded.Send, Color(0xFF0284C7))
    private val discordStyle = FolderIconStyle(Icons.Rounded.Forum, Color(0xFF5865F2))
    private val gamesStyle = FolderIconStyle(Icons.Rounded.SportsEsports, Color(0xFF8B5CF6))
    private val benchmarkStyle = FolderIconStyle(Icons.Rounded.AutoAwesome, Color(0xFF0284C7))

    private val lookupMap: Map<String, FolderIconStyle> = buildMap {
        fun register(style: FolderIconStyle, vararg keys: String) {
            keys.forEach { put(it, style) }
        }

        // Standard Android external storage directories
        register(dcimStyle, "dcim", "camera", "raw", "photos", "cam")
        register(picturesStyle, "pictures", "picture", "images", "image", "gallery", "pics", "photos")
        register(screenshotsStyle, "screenshots", "screenshot", "captures", "screencap", "screencaps")
        register(wallpapersStyle, "wallpapers", "wallpaper", "backgrounds", "walls")
        register(gifStyle, "gifs", "gif", "stickers")
        register(moviesStyle, "movies", "movie", "films", "cinema")
        register(videoStyle, "videos", "video", "clips", "reels")
        register(musicStyle, "music", "songs", "song", "tracks", "playlist", "playlists")
        register(audioStyle, "audio", "sound", "sounds", "sfx")
        register(downloadStyle, "download", "downloads", "dl")
        register(docsStyle, "documents", "document", "docs", "doc", "notes", "note", "text", "txt", "office")
        register(audiobooksStyle, "audiobooks", "audiobook")
        register(podcastsStyle, "podcasts", "podcast")
        register(ringtonesStyle, "ringtones", "ringtone", "notifications", "notification", "alerts")
        register(alarmsStyle, "alarms", "alarm", "timers")
        register(recordingsStyle, "recordings", "recording", "voice", "voicerecorder", "callrecordings", "voicenotes")

        // Reading, work & finance
        register(booksStyle, "books", "book", "ebooks", "ebook", "reading", "library", "kindle", "epub")
        register(pdfStyle, "pdf", "pdfs")
        register(workStyle, "work", "projectswork", "business", "clients")
        register(schoolStyle, "school", "study", "college", "university", "homework", "lectures")
        register(receiptsStyle, "taxes", "tax", "receipts", "receipt", "invoices", "invoice", "bills")

        // Archives & transfers
        register(archiveStyle, "archives", "archive", "zip", "zips", "compressed")
        register(backupStyle, "backups", "backup", "bak", "snapshots", "restore")
        register(bluetoothStyle, "bluetooth", "bt")
        register(shareStyle, "shareit", "quickshare", "nearbyshare", "shared", "transfers", "transfer", "airdrop")
        register(usbStyle, "otg", "usb", "drives", "external", "sdcard")

        // Apps & dev
        register(apkStyle, "apk", "apks", "installers", "apps")
        register(codeStyle, "git", "github", "gitlab", "projects", "project", "code", "src", "source", "dev", "coding", "repos", "repo")
        register(scriptsStyle, "scripts", "script", "shell", "bin", "tools", "cli", "automation")
        register(fontsStyle, "fonts", "font", "typefaces")
        register(themesStyle, "themes", "theme", "icons", "iconpack", "styles")
        register(trashStyle, "trash", "recycle", "recyclebin", "deleted")
        register(cacheStyle, "temp", "tmp", "cache", "caches", "logs", "log")
        register(benchmarkStyle, "benchmarks", "benchmark", "skylem")

        // App-specific roots
        register(whatsappStyle, "whatsapp", "whatsappimages", "whatsappvideo", "whatsappaudio", "whatsappdocuments", "whatsappmedia")
        register(telegramStyle, "telegram", "telegramimages", "telegramvideo", "telegramdocuments", "telegramaudio", "signal")
        register(discordStyle, "discord")
        register(picturesStyle, "instagram", "pinterest", "snapchat")
        register(videoStyle, "tiktok", "capcut")
        register(gamesStyle, "steam", "retroarch", "roms", "rom", "emulators", "emulator", "minecraft", "games", "game", "ppsspp", "dolphin")
    }

    private val sniffCache = ConcurrentHashMap<String, FolderIconStyle>()

    fun normalizeFolderName(rawName: String): String {
        return rawName.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\s_\\-.]+"), "")
    }

    fun isStorageRootChild(pathOrUri: String, isSafUri: Boolean): Boolean {
        if (isSafUri) {
            return pathOrUri.count { it == '/' } <= 6
        }
        val parent = File(pathOrUri).parentFile ?: return true
        val parentPath = parent.absolutePath.trimEnd('/')
        return parentPath == "/storage/emulated/0" ||
            parentPath == "/sdcard" ||
            parentPath.matches(Regex("^/storage/[A-Za-z0-9-]+$")) ||
            parentPath.matches(Regex("^/mnt/media_rw/[A-Za-z0-9-]+$"))
    }

    fun resolve(
        name: String,
        pathOrUri: String,
        isSafUri: Boolean,
        enableSmartIcons: Boolean = true,
        enableContentSniffing: Boolean = true,
    ): FolderIconStyle {
        if (!enableSmartIcons) return defaultFolder

        val normalized = normalizeFolderName(name)
        val isRootChild = isStorageRootChild(pathOrUri, isSafUri)

        // Root-only context rule: only show Android system badge at storage root
        if (normalized == "android") {
            return if (isRootChild) androidSystemFolder else codeStyle
        }

        // Exact dictionary match
        lookupMap[normalized]?.let { return it }

        // Handle hidden dot-folders like .cache, .thumbnails, .git
        if (name.startsWith(".")) {
            val withoutDot = normalizeFolderName(name.removePrefix("."))
            if (withoutDot == "git") return codeStyle
            if (withoutDot == "cache" || withoutDot == "thumbnails") return cacheStyle
            if (withoutDot == "trash") return trashStyle
            return hiddenFolder
        }

        // Token fallback for compound folder names like "my_music_2026"
        val tokens = name.trim().lowercase(Locale.ROOT).split(Regex("[\\s_\\-.]+"))
        for (tok in tokens) {
            if (tok.length >= 3 && tok != "android") {
                lookupMap[tok]?.let { return it }
            }
        }

        // Cached content-sniffing fallback for local folders
        if (enableContentSniffing && !isSafUri) {
            sniffCache[pathOrUri]?.let { return it }
            val sniffed = sniffDirectoryContents(File(pathOrUri))
            if (sniffed != null) {
                sniffCache[pathOrUri] = sniffed
                return sniffed
            }
        }

        return defaultFolder
    }

    private fun sniffDirectoryContents(dir: File): FolderIconStyle? {
        return runCatching {
            val files = dir.listFiles { f -> f.isFile }?.take(14) ?: return null
            if (files.isEmpty()) return null
            var music = 0
            var image = 0
            var video = 0
            var code = 0
            var archive = 0
            var apk = 0
            var doc = 0
            for (f in files) {
                val ext = FormatUtils.fileExtension(f.name)
                when {
                    ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac") -> music++
                    ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp") -> image++
                    ext in setOf("mp4", "mkv", "mov", "avi", "webm") -> video++
                    ext == "apk" -> apk++
                    ext in setOf("zip", "tar", "gz", "7z", "rar") -> archive++
                    ext in setOf("pdf", "doc", "docx", "txt", "md", "csv") -> doc++
                    LanguageRegistry.isKnownCodeOrStructuredExt(ext) -> code++
                }
            }
            val counts = listOf(
                music to musicStyle,
                image to picturesStyle,
                video to moviesStyle,
                code to codeStyle,
                archive to archiveStyle,
                apk to apkStyle,
                doc to docsStyle,
            )
            val best = counts.maxByOrNull { it.first } ?: return null
            val threshold = if (files.size <= 2) 1 else (files.size / 2).coerceAtLeast(2)
            if (best.first >= threshold) best.second else null
        }.getOrNull()
    }

    fun clearCache() {
        sniffCache.clear()
    }
}

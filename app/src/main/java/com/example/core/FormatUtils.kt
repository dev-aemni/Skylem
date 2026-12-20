package com.example.core

import android.webkit.MimeTypeMap
import java.io.InputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {

    private val sizeFormat = DecimalFormat("#,##0.#")
    private val countFormat = DecimalFormat("#,###")
    private val dateFormat = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${sizeFormat.format(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024.0) return "${sizeFormat.format(mb)} MB"
        val gb = mb / 1024.0
        if (gb < 1024.0) return "${sizeFormat.format(gb)} GB"
        val tb = gb / 1024.0
        return "${sizeFormat.format(tb)} TB"
    }

    /** Formats a byte count strictly as "X.XX GB" (e.g. "0.00 GB", "4.82 GB"). */
    fun formatGigabytes(bytes: Long): String {
        val gb = bytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatCount(value: Long): String = countFormat.format(value)

    fun formatCount(value: Int): String = countFormat.format(value)

    fun formatDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        return dateFormat.format(Date(epochMillis))
    }

    fun formatDateShort(epochMillis: Long): String {
        if (epochMillis <= 0L) return "—"
        return shortDateFormat.format(Date(epochMillis))
    }

    fun fileExtension(fileName: String): String {
        val lower = fileName.lowercase(Locale.ROOT)
        // Handle special double/suffix cases like CMakeLists.txt, Makefile, Dockerfile
        val base = lower.substringAfterLast('/')
        if (base == "dockerfile" || base == "makefile" || base == "cmakelists.txt") {
            return base
        }
        val dot = base.lastIndexOf('.')
        if (dot <= 0 || dot == base.length - 1) return ""
        return base.substring(dot + 1)
    }

    fun inferMimeType(fileName: String): String {
        val ext = fileExtension(fileName)
        if (ext.isEmpty()) return "application/octet-stream"
        val map = MimeTypeMap.getSingleton()
        map.getMimeTypeFromExtension(ext)?.let { return it }
        return when (ext) {
            "kt", "kts", "java", "py", "pyw", "c", "cpp", "cxx", "cc", "c++", "h", "hpp", "hxx",
            "hh", "cs", "go", "rs", "rb", "php", "swift", "dart", "scala", "sh", "bash", "zsh",
            "sql", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "gradle", "log",
            "md", "csv", "tsv", "json", "jsonc", "jsx", "tsx", "ts", "mjs", "cjs", "scss", "sass",
            "less", "vue", "svelte", "dockerfile", "makefile" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    fun isLikelyTextOrCodeFile(fileName: String, mimeType: String? = null): Boolean {
        val ext = fileExtension(fileName)
        if (LanguageRegistry.isKnownCodeOrStructuredExt(ext)) return true
        val textExts = setOf(
            "txt", "log", "md", "markdown", "rst", "csv", "tsv", "nfo", "readme",
            "license", "gitignore", "env", "editorconfig", "lock", "diff", "patch",
            "srt", "vtt", "sub", "cfg", "conf", "list", "manifest", "lst", "out",
            "err", "trace", "dump", "text", "asc", "tex", "bib",
        )
        if (ext in textExts) return true
        if (ext.isEmpty()) {
            val base = fileName.lowercase(Locale.ROOT)
            if (base in setOf("readme", "license", "notice", "changelog", "makefile", "dockerfile", "procfile", "hosts")) {
                return true
            }
        }
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return mime.startsWith("text/") ||
            mime.contains("json") ||
            mime.contains("xml") ||
            mime.contains("javascript") ||
            mime.contains("yaml") ||
            mime.contains("x-sh")
    }

    fun computeSha256(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var read: Int
        while (stream.read(buffer).also { read = it } != -1) {
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

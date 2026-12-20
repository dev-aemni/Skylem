package com.example.core

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.Charset
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

sealed interface FileSource {
    val displayName: String
    val locationLabel: String
    val key: String

    data class LocalFile(val path: String) : FileSource {
        override val displayName: String get() = File(path).name.ifEmpty { path }
        override val locationLabel: String get() = path
        override val key: String get() = "file://$path"
    }

    data class ContentUri(
        val uriString: String,
        override val displayName: String,
        val sizeHint: Long = -1L,
        val providerPath: String = uriString,
    ) : FileSource {
        override val locationLabel: String get() = providerPath
        override val key: String get() = uriString
    }
}

/**
 * Exact slice rendered on screen: visible viewport capacity + 500 extra buffer characters.
 */
data class ReaderWindow(
    val sourceKey: String,
    val startByteOffset: Long,
    val endByteOffset: Long,
    val fileSizeBytes: Long,
    val startLineNumber: Long,
    val text: String,
    val visibleCharBudget: Int,
    val extraBufferChars: Int,
    val canScrollBack: Boolean,
    val canScrollForward: Boolean,
    val lineNumbers: List<Long>,
) {
    val progressFraction: Float
        get() = if (fileSizeBytes <= 0L) 0f else (startByteOffset.toDouble() / fileSizeBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

data class SearchHit(
    val index: Int,
    val byteOffset: Long,
    val byteLength: Int,
    val lineNumber: Long,
    val snippet: String,
)

data class SearchProgress(
    val query: String,
    val isSearching: Boolean,
    val scannedBytes: Long,
    val totalBytes: Long,
    val totalMatchCount: Int,
    val hits: List<SearchHit>,
    val activeHitIndex: Int = -1,
    val truncatedHitsList: Boolean = false,
) {
    val fraction: Float
        get() = if (totalBytes <= 0L) 0f else (scannedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

data class IndexProgress(
    val isIndexing: Boolean,
    val indexedBytes: Long,
    val totalBytes: Long,
    val totalLines: Long,
)

/**
 * Sparse newline checkpoint table.
 * Every 64 KB records the byte offset & cumulative line count -> ~8 KB RAM per 64 MB file!
 */
class SparseLineIndex {
    private val offsets = ArrayList<Long>(256).apply { add(0L) }
    private val lineCounts = ArrayList<Long>(256).apply { add(1L) }

    @Synchronized
    fun addCheckpoint(byteOffset: Long, lineNumber: Long) {
        if (offsets.isNotEmpty() && byteOffset <= offsets.last()) return
        offsets.add(byteOffset)
        lineCounts.add(lineNumber)
    }

    @Synchronized
    fun reset() {
        offsets.clear()
        lineCounts.clear()
        offsets.add(0L)
        lineCounts.add(1L)
    }

    @Synchronized
    fun lastIndexedOffset(): Long = offsets.lastOrNull() ?: 0L

    @Synchronized
    fun totalLinesSoFar(): Long = lineCounts.lastOrNull() ?: 1L

    /**
     * Returns nearest checkpoint (byteOffset, lineNumber) <= targetOffset.
     */
    @Synchronized
    fun checkpointBefore(targetOffset: Long): Pair<Long, Long> {
        var lo = 0
        var hi = offsets.size - 1
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (offsets[mid] <= targetOffset) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return offsets[best] to lineCounts[best]
    }

    /**
     * Returns nearest checkpoint (byteOffset, lineNumber) <= targetLine.
     */
    @Synchronized
    fun checkpointForLine(targetLine: Long): Pair<Long, Long> {
        val clamped = targetLine.coerceAtLeast(1L)
        var lo = 0
        var hi = lineCounts.size - 1
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lineCounts[mid] <= clamped) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return offsets[best] to lineCounts[best]
    }
}

/**
 * Abstraction over random-access files and seekable SAF content URIs.
 * Falls back to streaming temp cache only when a virtual content provider is non-seekable.
 */
private class SeekableSourceHandle(
    val channel: FileChannel,
    val totalSize: Long,
    private val closeables: List<Closeable>,
) : Closeable {

    fun readBytes(offset: Long, maxLength: Int): ByteArray {
        if (maxLength <= 0 || offset >= totalSize) return ByteArray(0)
        val clampedOffset = offset.coerceAtLeast(0L)
        val toRead = min(maxLength.toLong(), totalSize - clampedOffset).toInt()
        val buf = ByteBuffer.allocate(toRead)
        var pos = clampedOffset
        var totalRead = 0
        while (totalRead < toRead) {
            val n = channel.read(buf, pos)
            if (n <= 0) break
            pos += n
            totalRead += n
        }
        return if (totalRead == toRead) buf.array() else buf.array().copyOf(totalRead)
    }

    override fun close() {
        closeables.forEach { runCatching { it.close() } }
    }
}

class LargeFileReaderEngine(private val context: Context) : Closeable {

    companion object {
        const val EXTRA_BUFFER_CHARS = 500
        private const val CHECKPOINT_STEP_BYTES = 64L * 1024L
        private const val SCAN_CHUNK_BYTES = 128 * 1024
        private const val MAX_STORED_HITS = 500
        private const val AVG_MAX_BYTES_PER_CHAR = 3
    }

    private var activeSource: FileSource? = null
    private var handle: SeekableSourceHandle? = null
    private val lineIndex = SparseLineIndex()
    private val lock = Any()
    private val utf8: Charset = Charsets.UTF_8

    @Volatile
    var fileSizeBytes: Long = 0L
        private set

    fun currentSource(): FileSource? = activeSource

    suspend fun open(source: FileSource): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            close()
            val opened = openHandle(source)
            synchronized(lock) {
                activeSource = source
                handle = opened
                fileSizeBytes = opened.totalSize
                lineIndex.reset()
            }
            opened.totalSize
        }
    }

    private fun openHandle(source: FileSource): SeekableSourceHandle {
        return when (source) {
            is FileSource.LocalFile -> {
                val file = File(source.path)
                val raf = RandomAccessFile(file, "r")
                SeekableSourceHandle(
                    channel = raf.channel,
                    totalSize = raf.length(),
                    closeables = listOf(raf),
                )
            }
            is FileSource.ContentUri -> {
                val uri = Uri.parse(source.uriString)
                val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(uri, "r")
                if (pfd != null) {
                    val fis = ParcelFileDescriptor.AutoCloseInputStream(pfd)
                    val ch = fis.channel
                    val size = try {
                        ch.size()
                    } catch (_: Exception) {
                        source.sizeHint.coerceAtLeast(0L)
                    }
                    // Verify seekability with a 0-byte read probe
                    val seekable = try {
                        val probe = ByteBuffer.allocate(min(1, size.toInt().coerceAtLeast(0)))
                        if (size > 0) ch.read(probe, 0L)
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (seekable) {
                        return SeekableSourceHandle(ch, size, listOf(fis, pfd))
                    } else {
                        runCatching { fis.close() }
                        runCatching { pfd.close() }
                    }
                }
                // Fallback for non-seekable virtual providers (streams into temp file so viewport stays O(1))
                val temp = File.createTempFile("skylem_stream_", ".tmp", context.cacheDir)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
                } ?: error("Cannot open stream for ${source.displayName}")
                val raf = RandomAccessFile(temp, "r")
                val cleanup = Closeable {
                    runCatching { raf.close() }
                    runCatching { temp.delete() }
                }
                SeekableSourceHandle(raf.channel, raf.length(), listOf(cleanup))
            }
        }
    }

    /**
     * Reads ONLY the visible viewport character budget + EXTRA_BUFFER_CHARS (500).
     * Never allocates or decodes the rest of the file.
     */
    suspend fun readWindow(
        requestedByteOffset: Long,
        visibleCharBudget: Int,
        alignToLineStart: Boolean = true,
    ): ReaderWindow = withContext(Dispatchers.IO) {
        val src = synchronized(lock) { activeSource } ?: error("No file opened")
        val h = synchronized(lock) { handle } ?: error("Reader closed")
        val size = h.totalSize

        if (size <= 0L) {
            return@withContext ReaderWindow(
                sourceKey = src.key,
                startByteOffset = 0L,
                endByteOffset = 0L,
                fileSizeBytes = 0L,
                startLineNumber = 1L,
                text = "",
                visibleCharBudget = visibleCharBudget,
                extraBufferChars = EXTRA_BUFFER_CHARS,
                canScrollBack = false,
                canScrollForward = false,
                lineNumbers = listOf(1L),
            )
        }

        val clampedOffset = requestedByteOffset.coerceIn(0L, max(0L, size - 1L))
        var startByte = clampedOffset

        // Align slightly backward to a clean line boundary so line numbers & code stay legible
        if (alignToLineStart && startByte > 0L) {
            val lookback = min(startByte, 512L).toInt()
            val prevBytes = h.readBytes(startByte - lookback, lookback)
            var foundNl = -1
            for (i in prevBytes.size - 1 downTo 0) {
                if (prevBytes[i] == '\n'.code.toByte()) {
                    foundNl = i
                    break
                }
            }
            if (foundNl >= 0) {
                startByte = (startByte - lookback) + foundNl + 1
            } else {
                startByte = skipUtf8ContinuationForward(h, startByte)
            }
        } else if (startByte > 0L) {
            startByte = skipUtf8ContinuationForward(h, startByte)
        }

        // Strict target: visible viewport characters + 500 extra buffer characters
        val totalTargetChars = visibleCharBudget.coerceIn(400, 6000) + EXTRA_BUFFER_CHARS
        // Read enough bytes to cover multi-byte UTF-8 without overshooting wildly
        val maxBytesToFetch = (totalTargetChars * AVG_MAX_BYTES_PER_CHAR).coerceAtLeast(2048)
        val raw = h.readBytes(startByte, maxBytesToFetch)
        val decodedInfo = decodeUtf8Prefix(raw, totalTargetChars)

        // Normalize CRLF -> LF visually while preserving accurate line count tracking
        val rawText = decodedInfo.text.replace("\r\n", "\n").replace("\r", "\n")
        val endByte = (startByte + decodedInfo.bytesConsumed).coerceAtMost(size)
        val startLine = computeLineNumber(h, startByte)

        val lineCount = rawText.count { it == '\n' } + 1
        val lines = List(lineCount) { idx -> startLine + idx }

        ReaderWindow(
            sourceKey = src.key,
            startByteOffset = startByte,
            endByteOffset = endByte,
            fileSizeBytes = size,
            startLineNumber = startLine,
            text = rawText,
            visibleCharBudget = visibleCharBudget,
            extraBufferChars = EXTRA_BUFFER_CHARS,
            canScrollBack = startByte > 0L,
            canScrollForward = endByte < size,
            lineNumbers = lines,
        )
    }

    /**
     * Scrolls backward smoothly by roughly a viewport chunk while honoring line boundaries.
     */
    suspend fun previousWindowOffset(currentStartByte: Long, visibleCharBudget: Int): Long =
        withContext(Dispatchers.IO) {
            val h = synchronized(lock) { handle } ?: return@withContext 0L
            if (currentStartByte <= 0L) return@withContext 0L
            val stepBytes = max(512L, (visibleCharBudget * 0.72).toLong())
            val probeStart = max(0L, currentStartByte - stepBytes - 256L)
            val probeLen = (currentStartByte - probeStart).toInt()
            val bytes = h.readBytes(probeStart, probeLen)
            val approxTarget = max(0, bytes.size - stepBytes.toInt())
            for (i in approxTarget until bytes.size) {
                if (bytes[i] == '\n'.code.toByte()) {
                    return@withContext probeStart + i + 1
                }
            }
            probeStart
        }

    /**
     * Scrolls forward smoothly by ~72% of visible window so overlap feels continuous.
     */
    suspend fun nextWindowOffset(currentWindow: ReaderWindow): Long =
        withContext(Dispatchers.IO) {
            val h = synchronized(lock) { handle } ?: return@withContext currentWindow.startByteOffset
            if (!currentWindow.canScrollForward) return@withContext currentWindow.startByteOffset
            val stepChars = (currentWindow.visibleCharBudget * 0.72).toInt().coerceAtLeast(250)
            val slice = if (stepChars < currentWindow.text.length) {
                currentWindow.text.substring(0, stepChars)
            } else {
                currentWindow.text
            }
            val lastNl = slice.lastIndexOf('\n')
            val cutText = if (lastNl > stepChars / 3) slice.substring(0, lastNl + 1) else slice
            val byteDelta = cutText.toByteArray(utf8).size.toLong().coerceAtLeast(1L)
            (currentWindow.startByteOffset + byteDelta).coerceAtMost(max(0L, h.totalSize - 1L))
        }

    /**
     * Incrementally builds the sparse newline index in the background.
     */
    suspend fun buildLineIndex(onProgress: (IndexProgress) -> Unit) = withContext(Dispatchers.IO) {
        val h = synchronized(lock) { handle } ?: return@withContext
        val total = h.totalSize
        if (total <= 0L) {
            onProgress(IndexProgress(isIndexing = false, indexedBytes = 0L, totalBytes = 0L, totalLines = 1L))
            return@withContext
        }

        val buffer = ByteArray(SCAN_CHUNK_BYTES)
        var offset = 0L
        var lines = 1L
        var nextCheckpoint = CHECKPOINT_STEP_BYTES
        var lastEmit = 0L

        while (offset < total) {
            currentCoroutineContext().ensureActive()
            val toRead = min(buffer.size.toLong(), total - offset).toInt()
            val bb = ByteBuffer.wrap(buffer, 0, toRead)
            val n = h.channel.read(bb, offset)
            if (n <= 0) break

            for (i in 0 until n) {
                if (buffer[i] == '\n'.code.toByte()) {
                    lines++
                }
                val absPos = offset + i + 1
                if (absPos >= nextCheckpoint) {
                    lineIndex.addCheckpoint(absPos, lines)
                    nextCheckpoint = absPos + CHECKPOINT_STEP_BYTES
                }
            }
            offset += n

            val now = System.currentTimeMillis()
            if (now - lastEmit > 120L || offset >= total) {
                lastEmit = now
                onProgress(
                    IndexProgress(
                        isIndexing = offset < total,
                        indexedBytes = offset,
                        totalBytes = total,
                        totalLines = lines,
                    ),
                )
            }
        }
        lineIndex.addCheckpoint(total, lines)
        onProgress(IndexProgress(isIndexing = false, indexedBytes = total, totalBytes = total, totalLines = lines))
    }

    /**
     * Finds exact byte offset for any 1-based line number using sparse checkpoint binary search.
     */
    suspend fun findOffsetForLine(targetLine: Long): Long = withContext(Dispatchers.IO) {
        val h = synchronized(lock) { handle } ?: return@withContext 0L
        if (targetLine <= 1L) return@withContext 0L
        val (cpOffset, cpLine) = lineIndex.checkpointForLine(targetLine)
        if (cpLine == targetLine) return@withContext cpOffset

        var currentLine = cpLine
        var offset = cpOffset
        val total = h.totalSize
        val buf = ByteArray(64 * 1024)

        while (offset < total && currentLine < targetLine) {
            currentCoroutineContext().ensureActive()
            val toRead = min(buf.size.toLong(), total - offset).toInt()
            val bb = ByteBuffer.wrap(buf, 0, toRead)
            val n = h.channel.read(bb, offset)
            if (n <= 0) break
            for (i in 0 until n) {
                if (buf[i] == '\n'.code.toByte()) {
                    currentLine++
                    if (currentLine >= targetLine) {
                        return@withContext (offset + i + 1).coerceAtMost(max(0L, total - 1L))
                    }
                }
            }
            offset += n
        }
        max(0L, total - 1L)
    }

    /**
     * Full-file streaming search with sliding overlap so matches crossing chunk borders are always caught.
     */
    suspend fun searchFile(
        query: String,
        caseSensitive: Boolean,
        onProgress: (SearchProgress) -> Unit,
    ): SearchProgress = withContext(Dispatchers.IO) {
        val h = synchronized(lock) { handle }
            ?: return@withContext SearchProgress(query, false, 0L, 0L, 0, emptyList())
        val total = h.totalSize
        if (query.isEmpty() || total <= 0L) {
            return@withContext SearchProgress(query, false, total, total, 0, emptyList())
        }

        val needleStr = if (caseSensitive) query else query.lowercase(Locale.ROOT)
        val needleBytes = needleStr.toByteArray(utf8)
        val overlap = max(needleBytes.size * 3 + 32, 128)
        val hits = ArrayList<SearchHit>(64)
        var totalMatches = 0
        var offset = 0L
        var lineAtOffset = 1L
        var lastEmit = 0L

        while (offset < total) {
            currentCoroutineContext().ensureActive()
            val chunkSize = min(SCAN_CHUNK_BYTES.toLong() + overlap, total - offset).toInt()
            val chunkBytes = h.readBytes(offset, chunkSize)
            if (chunkBytes.isEmpty()) break

            val primaryLen = min(SCAN_CHUNK_BYTES, chunkBytes.size)
            val chunkStr = String(chunkBytes, utf8)
            val haystack = if (caseSensitive) chunkStr else chunkStr.lowercase(Locale.ROOT)

            var searchFrom = 0
            while (searchFrom < haystack.length) {
                val foundIdx = haystack.indexOf(needleStr, startIndex = searchFrom)
                if (foundIdx < 0) break

                val prefixBytes = chunkStr.substring(0, foundIdx).toByteArray(utf8).size
                // Only count matches whose start falls inside the primary (non-overlap) region
                if (prefixBytes >= primaryLen && offset + primaryLen < total) {
                    break
                }

                val matchByteOffset = offset + prefixBytes
                val matchByteLen = chunkStr.substring(
                    foundIdx,
                    min(foundIdx + query.length, chunkStr.length),
                ).toByteArray(utf8).size

                totalMatches++
                if (hits.size < MAX_STORED_HITS) {
                    val newlinesBefore = countNewlines(chunkBytes, 0, prefixBytes.coerceAtMost(chunkBytes.size))
                    val lineNo = lineAtOffset + newlinesBefore
                    val snipStart = (foundIdx - 28).coerceAtLeast(0)
                    val snipEnd = (foundIdx + query.length + 44).coerceAtMost(chunkStr.length)
                    val snippet = chunkStr.substring(snipStart, snipEnd)
                        .replace('\n', ' ')
                        .replace('\r', ' ')
                        .trim()
                    hits.add(
                        SearchHit(
                            index = hits.size,
                            byteOffset = matchByteOffset,
                            byteLength = matchByteLen,
                            lineNumber = lineNo,
                            snippet = snippet,
                        ),
                    )
                }
                searchFrom = foundIdx + query.length.coerceAtLeast(1)
            }

            // Advance running line counter strictly across primary region
            lineAtOffset += countNewlines(chunkBytes, 0, primaryLen)
            offset += primaryLen

            val now = System.currentTimeMillis()
            if (now - lastEmit > 110L || offset >= total) {
                lastEmit = now
                onProgress(
                    SearchProgress(
                        query = query,
                        isSearching = offset < total,
                        scannedBytes = offset.coerceAtMost(total),
                        totalBytes = total,
                        totalMatchCount = totalMatches,
                        hits = hits.toList(),
                        activeHitIndex = if (hits.isNotEmpty()) 0 else -1,
                        truncatedHitsList = totalMatches > MAX_STORED_HITS,
                    ),
                )
            }
        }

        val finalResult = SearchProgress(
            query = query,
            isSearching = false,
            scannedBytes = total,
            totalBytes = total,
            totalMatchCount = totalMatches,
            hits = hits.toList(),
            activeHitIndex = if (hits.isNotEmpty()) 0 else -1,
            truncatedHitsList = totalMatches > MAX_STORED_HITS,
        )
        onProgress(finalResult)
        finalResult
    }

    private fun computeLineNumber(h: SeekableSourceHandle, targetOffset: Long): Long {
        if (targetOffset <= 0L) return 1L
        val (cpOffset, cpLine) = lineIndex.checkpointBefore(targetOffset)
        var lines = cpLine
        var pos = cpOffset
        val maxScan = min(targetOffset - cpOffset, 1024L * 1024L)
        if (targetOffset - cpOffset > maxScan) {
            // If file isn't indexed past this jump yet, approximate cleanly until background indexer finishes
            val lastOffset = lineIndex.lastIndexedOffset().coerceAtLeast(1L)
            val ratio = targetOffset.toDouble() / lastOffset.toDouble()
            return (lineIndex.totalLinesSoFar() * ratio).toLong().coerceAtLeast(1L)
        }
        val buf = ByteArray(32 * 1024)
        while (pos < targetOffset) {
            val step = min(buf.size.toLong(), targetOffset - pos).toInt()
            val bb = ByteBuffer.wrap(buf, 0, step)
            val n = h.channel.read(bb, pos)
            if (n <= 0) break
            lines += countNewlines(buf, 0, n)
            pos += n
        }
        return lines
    }

    private fun countNewlines(bytes: ByteArray, from: Int, to: Int): Long {
        var count = 0L
        val nl = '\n'.code.toByte()
        for (i in from until to) {
            if (bytes[i] == nl) count++
        }
        return count
    }

    private fun skipUtf8ContinuationForward(h: SeekableSourceHandle, offset: Long): Long {
        val probe = h.readBytes(offset, 4)
        var skip = 0
        while (skip < probe.size && (probe[skip].toInt() and 0xC0) == 0x80) {
            skip++
        }
        return (offset + skip).coerceAtMost(h.totalSize)
    }

    private data class DecodedSlice(val text: String, val bytesConsumed: Int)

    private fun decodeUtf8Prefix(raw: ByteArray, maxChars: Int): DecodedSlice {
        if (raw.isEmpty()) return DecodedSlice("", 0)
        // Trim incomplete trailing UTF-8 sequence if buffer stopped mid-codepoint
        var safeEnd = raw.size
        var back = 0
        while (back < 3 && safeEnd > 0 && (raw[safeEnd - 1].toInt() and 0xC0) == 0x80) {
            safeEnd--
            back++
        }
        if (safeEnd > 0 && back > 0) {
            val lead = raw[safeEnd - 1].toInt() and 0xFF
            val expectedLen = when {
                lead and 0xE0 == 0xC0 -> 2
                lead and 0xF0 == 0xE0 -> 3
                lead and 0xF8 == 0xF0 -> 4
                else -> 1
            }
            if (back + 1 < expectedLen) {
                safeEnd--
            }
        }
        val safeBytes = if (safeEnd == raw.size) raw else raw.copyOf(safeEnd)
        val fullString = String(safeBytes, utf8)
        if (fullString.length <= maxChars) {
            return DecodedSlice(fullString, safeBytes.size)
        }
        // Cut cleanly without splitting surrogate pair
        var cut = maxChars
        if (cut > 0 && Character.isHighSurrogate(fullString[cut - 1])) {
            cut--
        }
        val clipped = fullString.substring(0, cut)
        val consumed = clipped.toByteArray(utf8).size
        return DecodedSlice(clipped, consumed)
    }

    override fun close() {
        synchronized(lock) {
            runCatching { handle?.close() }
            handle = null
            activeSource = null
            fileSizeBytes = 0L
            lineIndex.reset()
        }
    }
}

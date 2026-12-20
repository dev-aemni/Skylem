package com.example

import com.example.core.CodeLanguage
import com.example.core.FileSource
import com.example.core.LanguageRegistry
import com.example.core.LargeFileReaderEngine
import com.example.core.SyntaxHighlighter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SkylemCoreTest {

    @Test
    fun `line numbers auto-on for coding languages and off for non-listed files`() {
        val codeFiles = listOf(
            "Main.java", "index.html", "style.css", "app.js", "script.py",
            "engine.cpp", "math.cxx", "core.c++", "main.c", "types.h", "vec.hpp",
            "config.json", "App.kt", "data.xml", "schema.sql", "run.sh",
        )
        codeFiles.forEach { file ->
            assertTrue("Expected line numbers ON for $file", LanguageRegistry.defaultLineNumbersForFile(file))
        }

        val plainFiles = listOf("notes.txt", "server.log", "export.csv", "README", "archive.dat")
        plainFiles.forEach { file ->
            assertFalse("Expected line numbers OFF for $file", LanguageRegistry.defaultLineNumbersForFile(file))
        }
    }

    @Test
    fun `syntax highlighter adds spans for keywords strings comments and search hits`() {
        val snippet = """
            // Sample comment
            public class Demo {
                private final String msg = "hello skylem";
                int count = 42;
            }
        """.trimIndent()
        val highlighted = SyntaxHighlighter.highlight(
            text = snippet,
            language = CodeLanguage.JAVA,
            searchQuery = "skylem",
            searchCaseSensitive = false,
            activeMatchRange = null,
        )
        assertTrue("Expected rich syntax spans", highlighted.spanStyles.size >= 8)
    }

    @Test
    fun `large file engine reads strictly visible budget plus 500 chars on 6MB file`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val tempFile = File.createTempFile("skylem_test_6mb_", ".cpp", context.cacheDir)
        try {
            val line = "int computeValue(int idx) { return idx * 42; } // SKYLEM_NEEDLE_OK\n"
            val repeatCount = (6_300_000 / line.length) + 1
            tempFile.bufferedWriter().use { out ->
                repeat(repeatCount) { i ->
                    if (i == repeatCount / 2) {
                        out.write("int uniqueMarker() { return 99999; } // MID_FILE_MATCH_XYZ\n")
                    } else {
                        out.write(line)
                    }
                }
            }
            assertTrue("Expected > 6MB file", tempFile.length() > 6_000_000L)

            val engine = LargeFileReaderEngine(context)
            engine.open(FileSource.LocalFile(tempFile.absolutePath)).getOrThrow()

            val visibleBudget = 1800
            val window = engine.readWindow(requestedByteOffset = 0L, visibleCharBudget = visibleBudget)
            assertEquals(LargeFileReaderEngine.EXTRA_BUFFER_CHARS, window.extraBufferChars)
            assertEquals(visibleBudget + 500, window.text.length)
            assertTrue(window.canScrollForward)
            assertFalse(window.canScrollBack)

            // Index & search full 6MB file
            var indexedLines = 0L
            engine.buildLineIndex { indexedLines = it.totalLines }
            assertTrue("Expected tens of thousands of lines indexed", indexedLines > 50_000L)

            val searchResult = engine.searchFile("MID_FILE_MATCH_XYZ", caseSensitive = true) {}
            assertEquals(1, searchResult.totalMatchCount)
            val hit = searchResult.hits.first()
            val jumpedWindow = engine.readWindow(hit.byteOffset, visibleBudget)
            assertTrue("Expected jumped viewport to contain match", jumpedWindow.text.contains("MID_FILE_MATCH_XYZ"))

            engine.close()
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `folder icon mapper normalizes names enforces root Android rule and defaults hidden files on`() {
        assertTrue("Expected hidden files ON by default", com.example.data.BrowserSettings().showHiddenFiles)

        val rootAndroid = com.example.ui.components.FolderIconMapper.resolve(
            name = "Android",
            pathOrUri = "/storage/emulated/0/Android",
            isSafUri = false,
            enableContentSniffing = false,
        )
        val nestedAndroid = com.example.ui.components.FolderIconMapper.resolve(
            name = "Android",
            pathOrUri = "/storage/emulated/0/Projects/Android",
            isSafUri = false,
            enableContentSniffing = false,
        )
        assertTrue("Root Android folder should differ from nested Projects/Android", rootAndroid.icon != nestedAndroid.icon)

        val musicFolder = com.example.ui.components.FolderIconMapper.resolve(
            name = "Music",
            pathOrUri = "/storage/emulated/0/Music",
            isSafUri = false,
            enableContentSniffing = false,
        )
        val myMusicFolder = com.example.ui.components.FolderIconMapper.resolve(
            name = "my_music",
            pathOrUri = "/storage/emulated/0/my_music",
            isSafUri = false,
            enableContentSniffing = false,
        )
        assertEquals("my_music should map to same icon as Music", musicFolder.icon, myMusicFolder.icon)
    }

    @Test
    fun `folder item counts empty file size and recursive delete progress work accurately`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val helper = com.example.data.StorageManagerHelper(context)
        val root = File.createTempFile("skylem_del_root_", "", context.cacheDir).apply {
            delete()
            mkdirs()
        }
        try {
            val subA = File(root, "subA").apply { mkdirs() }
            val subB = File(subA, "subB").apply { mkdirs() }
            val hiddenDir = File(root, ".hidden").apply { mkdirs() }
            File(root, "empty.txt").createNewFile()
            File(root, "data.txt").writeText("hello")
            File(subA, "a.kt").writeText("fun main() {}")
            File(subB, "b.json").writeText("{}")
            File(hiddenDir, ".secret").writeText("s")

            val entries = helper.listLocalDirectory(root.parentFile!!.absolutePath).getOrThrow()
            val rootEntry = entries.first { it.name == root.name }
            assertEquals(2, rootEntry.displayFolderCount(includeHidden = true))
            assertEquals(1, rootEntry.displayFolderCount(includeHidden = false))
            assertEquals(2, rootEntry.displayFileCount(includeHidden = true))

            val rootChildren = helper.listLocalDirectory(root.absolutePath).getOrThrow()
            val emptyFile = rootChildren.first { it.name == "empty.txt" }
            assertEquals(0L, emptyFile.sizeBytes)

            val stats = helper.countFolderContentsForDelete(rootEntry)
            assertEquals(3, stats.subFolderCount) // subA, subB, .hidden
            assertEquals(5, stats.fileCount)      // empty.txt, data.txt, a.kt, b.json, .secret
            assertEquals(4, stats.totalFoldersIncludingRoot)

            var lastProgress: com.example.data.DeleteProgress? = null
            val result = helper.deleteEntryWithProgress(rootEntry, stats) { lastProgress = it }.getOrThrow()
            assertEquals(4, result.deletedFolders)
            assertEquals(3, result.subFoldersDeleted)
            assertEquals(5, result.deletedFiles)
            assertFalse("Expected root folder deleted", root.exists())
            assertFalse("Expected final progress not running", lastProgress?.isRunning ?: true)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `folder get info reports exact recursive counts hidden breakdown and GB_00 size`() = runBlocking {
        assertEquals("0.00 GB", com.example.core.FormatUtils.formatGigabytes(0L))
        assertEquals("0.00 GB", com.example.core.FormatUtils.formatGigabytes(1024L * 1024L))
        assertEquals("1.50 GB", com.example.core.FormatUtils.formatGigabytes((1.5 * 1024.0 * 1024.0 * 1024.0).toLong()))

        val context = RuntimeEnvironment.getApplication()
        val helper = com.example.data.StorageManagerHelper(context)
        val root = File.createTempFile("skylem_info_root_", "", context.cacheDir).apply {
            delete()
            mkdirs()
        }
        try {
            val docs = File(root, "Docs").apply { mkdirs() }
            val deep = File(docs, "Deep").apply { mkdirs() }
            val hiddenDir = File(root, ".cache").apply { mkdirs() }

            File(root, "one.txt").writeText("1234567890")       // 10 B
            File(root, ".env").writeText("12345")             // 5 B (hidden)
            File(docs, "two.kt").writeText("12345678")        // 8 B
            File(deep, "three.json").writeText("1234")        // 4 B
            File(hiddenDir, "four.bin").writeText("123")      // 3 B

            val parentEntries = helper.listLocalDirectory(root.parentFile!!.absolutePath).getOrThrow()
            val rootEntry = parentEntries.first { it.name == root.name }

            var sawProgress = false
            val info = helper.scanFolderInfo(rootEntry) { sawProgress = true }
            assertTrue("Expected progress emission", sawProgress)
            assertFalse("Expected finished scanning", info.isCalculating)
            assertEquals(5L, info.totalFiles)
            assertEquals(3L, info.totalFolders) // Docs, Deep, .cache
            assertEquals(2, info.directFiles)   // one.txt, .env
            assertEquals(2, info.directFolders) // Docs, .cache
            assertEquals(1L, info.hiddenFiles)  // .env
            assertEquals(1L, info.hiddenFolders)// .cache
            assertEquals(30L, info.totalBytes)
            assertEquals(8L, info.totalItems)
            assertEquals("0.00 GB", com.example.core.FormatUtils.formatGigabytes(info.totalBytes))
        } finally {
            root.deleteRecursively()
        }
    }
}

package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PreferencesRepository(context: Context) {

    private val prefs = context.getSharedPreferences("skylem_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_RECENTS = "recents_json"
        private const val KEY_SAF_TREES = "saf_trees_json"
        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_WORD_WRAP = "reader_word_wrap"
        private const val KEY_SHOW_TELEMETRY = "reader_show_telemetry"
        private const val KEY_TAB_WIDTH = "reader_tab_width"
        private const val KEY_SHOW_HIDDEN = "browser_show_hidden"
        private const val KEY_SMART_ICONS = "browser_smart_icons"
        private const val KEY_COMPACT_ROWS = "browser_compact_rows"
        private const val KEY_EXT_BADGES = "browser_ext_badges"
        private const val KEY_ACCENT_PRESET = "ui_accent_preset"
        private const val KEY_GRID_VIEW = "browser_grid_view"
        private const val KEY_SORT_FIELD = "browser_sort_field"
        private const val KEY_SORT_ASC = "browser_sort_asc"
        private const val MAX_RECENTS = 25
    }

    fun loadReaderSettings(): ReaderSettings {
        return ReaderSettings(
            fontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 13f).coerceIn(10f, 22f),
            wordWrap = prefs.getBoolean(KEY_WORD_WRAP, false),
            showWindowTelemetry = prefs.getBoolean(KEY_SHOW_TELEMETRY, true),
            tabWidth = prefs.getInt(KEY_TAB_WIDTH, 4).coerceIn(2, 8),
        )
    }

    fun saveReaderSettings(settings: ReaderSettings) {
        prefs.edit()
            .putFloat(KEY_FONT_SIZE, settings.fontSizeSp.coerceIn(10f, 22f))
            .putBoolean(KEY_WORD_WRAP, settings.wordWrap)
            .putBoolean(KEY_SHOW_TELEMETRY, settings.showWindowTelemetry)
            .putInt(KEY_TAB_WIDTH, settings.tabWidth.coerceIn(2, 8))
            .apply()
    }

    fun loadBrowserSettings(): BrowserSettings {
        return BrowserSettings(
            showHiddenFiles = prefs.getBoolean(KEY_SHOW_HIDDEN, true),
            smartFolderIcons = prefs.getBoolean(KEY_SMART_ICONS, true),
            compactRows = prefs.getBoolean(KEY_COMPACT_ROWS, false),
            showExtensionBadges = prefs.getBoolean(KEY_EXT_BADGES, true),
        )
    }

    fun saveBrowserSettings(settings: BrowserSettings) {
        prefs.edit()
            .putBoolean(KEY_SHOW_HIDDEN, settings.showHiddenFiles)
            .putBoolean(KEY_SMART_ICONS, settings.smartFolderIcons)
            .putBoolean(KEY_COMPACT_ROWS, settings.compactRows)
            .putBoolean(KEY_EXT_BADGES, settings.showExtensionBadges)
            .apply()
    }

    fun loadAccentPreset(): UiAccentPreset {
        val raw = prefs.getString(KEY_ACCENT_PRESET, UiAccentPreset.SKY.name)
        return UiAccentPreset.entries.firstOrNull { it.name == raw } ?: UiAccentPreset.SKY
    }

    fun saveAccentPreset(preset: UiAccentPreset) {
        prefs.edit().putString(KEY_ACCENT_PRESET, preset.name).apply()
    }

    fun loadGridView(): Boolean = prefs.getBoolean(KEY_GRID_VIEW, false)

    fun saveGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_GRID_VIEW, isGrid).apply()
    }

    fun loadSortConfig(): SortConfig {
        val fieldName = prefs.getString(KEY_SORT_FIELD, SortField.NAME.name)
        val field = SortField.entries.firstOrNull { it.name == fieldName } ?: SortField.NAME
        val asc = prefs.getBoolean(KEY_SORT_ASC, true)
        return SortConfig(field = field, ascending = asc)
    }

    fun saveSortConfig(config: SortConfig) {
        prefs.edit()
            .putString(KEY_SORT_FIELD, config.field.name)
            .putBoolean(KEY_SORT_ASC, config.ascending)
            .apply()
    }

    fun loadBookmarks(): List<BookmarkEntry> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                BookmarkEntry(
                    key = obj.getString("key"),
                    name = obj.getString("name"),
                    pathOrUri = obj.getString("pathOrUri"),
                    isDirectory = obj.optBoolean("isDirectory", false),
                    isSafUri = obj.optBoolean("isSafUri", false),
                    sizeBytes = obj.optLong("sizeBytes", -1L),
                    rootTreeUri = obj.optString("rootTreeUri", "").ifEmpty { null },
                    addedAtMillis = obj.optLong("addedAtMillis", System.currentTimeMillis()),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveBookmarks(items: List<BookmarkEntry>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("key", item.key)
                    put("name", item.name)
                    put("pathOrUri", item.pathOrUri)
                    put("isDirectory", item.isDirectory)
                    put("isSafUri", item.isSafUri)
                    put("sizeBytes", item.sizeBytes)
                    put("rootTreeUri", item.rootTreeUri.orEmpty())
                    put("addedAtMillis", item.addedAtMillis)
                },
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
    }

    fun loadRecents(): List<RecentFileEntry> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                RecentFileEntry(
                    key = obj.getString("key"),
                    name = obj.getString("name"),
                    pathOrUri = obj.getString("pathOrUri"),
                    isSafUri = obj.optBoolean("isSafUri", false),
                    sizeBytes = obj.optLong("sizeBytes", -1L),
                    lastOffsetBytes = obj.optLong("lastOffsetBytes", 0L),
                    lastLineNumber = obj.optLong("lastLineNumber", 1L),
                    openedAtMillis = obj.optLong("openedAtMillis", System.currentTimeMillis()),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveRecents(items: List<RecentFileEntry>) {
        val arr = JSONArray()
        items.take(MAX_RECENTS).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("key", item.key)
                    put("name", item.name)
                    put("pathOrUri", item.pathOrUri)
                    put("isSafUri", item.isSafUri)
                    put("sizeBytes", item.sizeBytes)
                    put("lastOffsetBytes", item.lastOffsetBytes)
                    put("lastLineNumber", item.lastLineNumber)
                    put("openedAtMillis", item.openedAtMillis)
                },
            )
        }
        prefs.edit().putString(KEY_RECENTS, arr.toString()).apply()
    }

    fun loadLinkedSafTrees(): List<Pair<String, String>> {
        val raw = prefs.getString(KEY_SAF_TREES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                obj.getString("uri") to obj.optString("label", "Linked folder")
            }
        }.getOrDefault(emptyList())
    }

    fun saveLinkedSafTrees(trees: List<Pair<String, String>>) {
        val arr = JSONArray()
        trees.forEach { (uri, label) ->
            arr.put(JSONObject().apply {
                put("uri", uri)
                put("label", label)
            })
        }
        prefs.edit().putString(KEY_SAF_TREES, arr.toString()).apply()
    }
}

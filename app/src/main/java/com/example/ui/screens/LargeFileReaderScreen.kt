package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.FormatUtils
import com.example.core.LargeFileReaderEngine
import com.example.core.SyntaxHighlighter
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuInsetWell
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.SkylemBackdrop
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeuBorderSoft
import com.example.ui.theme.SkyCodePaper
import com.example.ui.theme.SkyGutter
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkyPrimarySoft
import com.example.ui.theme.SkySurfaceInset
import com.example.ui.theme.SyntaxColors
import com.example.viewmodel.ReaderUiState
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun LargeFileReaderScreen(
    reader: ReaderUiState,
    onClose: () -> Unit,
    onViewportBudgetChanged: (Int) -> Unit,
    onNextWindow: () -> Unit,
    onPrevWindow: () -> Unit,
    onScrubToFraction: (Float) -> Unit,
    onJumpToLine: (Long) -> Unit,
    onToggleLineNumbers: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleSearchBar: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearchCase: () -> Unit,
    onRunSearch: () -> Unit,
    onCancelSearch: () -> Unit,
    onNextMatch: () -> Unit,
    onPrevMatch: () -> Unit,
    onJumpToHit: (com.example.core.SearchHit) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var showJumpDialog by remember { mutableStateOf(false) }
    var showHitsSheet by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    BackHandler(onBack = onClose)

    val window = reader.window
    val fileName = reader.source?.displayName ?: "Document"
    val fontSize = reader.settings.fontSizeSp
    val lineHeight = fontSize * 1.5f

    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()

    LaunchedEffect(reader.scrollJumpCounter) {
        vScroll.scrollTo(0)
        hScroll.scrollTo(0)
    }

    LaunchedEffect(window?.progressFraction, isScrubbing) {
        if (!isScrubbing && window != null) {
            scrubValue = window.progressFraction
        }
    }

    val displayWindowText = remember(window?.text, reader.settings.tabWidth) {
        val raw = window?.text ?: return@remember ""
        if (raw.indexOf('\t') < 0) raw else raw.replace("\t", " ".repeat(reader.settings.tabWidth.coerceIn(2, 8)))
    }

    // Highlight ONLY the visible window (+ 500 buffer chars) — always < 2 ms!
    val activeLocalRange = remember(
        window?.startByteOffset,
        displayWindowText,
        reader.activeMatchByteOffset,
        reader.searchQuery,
        reader.searchCaseSensitive,
    ) {
        val w = window ?: return@remember null
        val targetByte = reader.activeMatchByteOffset ?: return@remember null
        if (targetByte < w.startByteOffset || targetByte > w.endByteOffset || reader.searchQuery.isEmpty()) {
            return@remember null
        }
        val approxByteDelta = (targetByte - w.startByteOffset).toInt()
        val haystack = if (reader.searchCaseSensitive) displayWindowText else displayWindowText.lowercase(Locale.ROOT)
        val needle = if (reader.searchCaseSensitive) reader.searchQuery else reader.searchQuery.lowercase(Locale.ROOT)
        var bestIdx = -1
        var bestDist = Int.MAX_VALUE
        var scan = 0
        while (scan <= haystack.length - needle.length) {
            val found = haystack.indexOf(needle, scan)
            if (found < 0) break
            val dist = kotlin.math.abs(found - approxByteDelta)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = found
            }
            scan = found + needle.length.coerceAtLeast(1)
        }
        if (bestIdx >= 0) bestIdx until (bestIdx + needle.length) else null
    }

    val highlightedText = remember(
        displayWindowText,
        reader.language,
        reader.isSearchBarVisible,
        reader.searchQuery,
        reader.searchCaseSensitive,
        activeLocalRange,
    ) {
        if (displayWindowText.isEmpty()) return@remember AnnotatedString("")
        SyntaxHighlighter.highlight(
            text = displayWindowText,
            language = reader.language,
            searchQuery = if (reader.isSearchBarVisible) reader.searchQuery else "",
            searchCaseSensitive = reader.searchCaseSensitive,
            activeMatchRange = if (reader.isSearchBarVisible) activeLocalRange else null,
        )
    }

    SkylemBackdrop(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Reader Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeuIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onClose,
                    visualSize = 38.dp,
                    modifier = Modifier.testTag("reader_back_button"),
                )
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (window != null) FormatUtils.formatBytes(window.fileSizeBytes) else "Opening…",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                        NeuPillBadge(text = reader.language.displayName)
                    }
                }
                NeuIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    onClick = { onToggleSearchBar(!reader.isSearchBarVisible) },
                    active = reader.isSearchBarVisible,
                    tint = SkyPrimaryDeep,
                    visualSize = 38.dp,
                    modifier = Modifier.testTag("reader_search_toggle"),
                )
                NeuIconButton(
                    icon = Icons.Rounded.FormatListNumbered,
                    contentDescription = stringResource(R.string.line_numbers),
                    onClick = onToggleLineNumbers,
                    active = reader.showLineNumbers,
                    tint = SkyPrimaryDeep,
                    visualSize = 38.dp,
                    modifier = Modifier.testTag("reader_line_numbers_toggle"),
                )
            }

            // Collapsible Full-File Streaming Search Bar
            AnimatedVisibility(visible = reader.isSearchBarVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    NeuCard(
                        cornerRadius = 18.dp,
                        elevation = 5.dp,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NeuInsetWell(
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Search, contentDescription = null, tint = InkMuted, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Box(modifier = Modifier.weight(1f)) {
                                            if (reader.searchQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.search_content_hint),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = InkMuted,
                                                )
                                            }
                                            BasicTextField(
                                                value = reader.searchQuery,
                                                onValueChange = onSearchQueryChange,
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                                    color = InkPrimary,
                                                    fontFamily = JetBrainsMonoFamily,
                                                ),
                                                cursorBrush = SolidColor(SkyPrimary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(onSearch = { onRunSearch() }),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("reader_search_input"),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                // Case-sensitive pill
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (reader.searchCaseSensitive) SkyPrimary else SkySurfaceInset)
                                        .clickable { onToggleSearchCase(); if (reader.searchQuery.isNotEmpty()) onRunSearch() }
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Aa",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (reader.searchCaseSensitive) Color.White else InkSecondary,
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SkyPrimary)
                                        .clickable {
                                            if (reader.searchProgress?.isSearching == true) onCancelSearch() else onRunSearch()
                                        }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (reader.searchProgress?.isSearching == true) "Stop" else "Find",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                    )
                                }
                            }

                            val prog = reader.searchProgress
                            if (prog != null) {
                                if (prog.isSearching) {
                                    NeuProgressBar(progress = prog.fraction, height = 5.dp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = when {
                                            prog.isSearching -> "Scanning ${(prog.fraction * 100).toInt()}% · ${prog.totalMatchCount} found"
                                            prog.totalMatchCount == 0 -> stringResource(R.string.no_matches)
                                            else -> {
                                                val suffix = if (prog.truncatedHitsList) "+" else ""
                                                "${(prog.activeHitIndex + 1).coerceAtLeast(1)} / ${prog.hits.size}$suffix (${FormatUtils.formatCount(prog.totalMatchCount)} total)"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary,
                                    )
                                    if (prog.hits.isNotEmpty()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            NeuIconButton(
                                                icon = Icons.Rounded.List,
                                                contentDescription = "View match list",
                                                onClick = { showHitsSheet = true },
                                                visualSize = 32.dp,
                                                tint = SkyPrimaryDeep,
                                            )
                                            NeuIconButton(
                                                icon = Icons.Rounded.KeyboardArrowUp,
                                                contentDescription = "Previous match",
                                                onClick = onPrevMatch,
                                                visualSize = 32.dp,
                                                tint = SkyPrimaryDeep,
                                            )
                                            NeuIconButton(
                                                icon = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Next match",
                                                onClick = onNextMatch,
                                                visualSize = 32.dp,
                                                tint = SkyPrimaryDeep,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Secondary Quick Tools Strip + Live Viewport Telemetry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (reader.settings.showWindowTelemetry && window != null) {
                    NeuPillBadge(
                        text = "${FormatUtils.formatCount(window.text.length)} chars (+${LargeFileReaderEngine.EXTRA_BUFFER_CHARS} buf)",
                        icon = Icons.Rounded.Bolt,
                        tint = SkyPrimaryDeep,
                        containerColor = SkyPrimarySoft,
                    )
                    NeuPillBadge(
                        text = "L${FormatUtils.formatCount(window.startLineNumber)} · ${FormatUtils.formatBytes(window.startByteOffset)}",
                        tint = InkSecondary,
                        containerColor = Color.White.copy(alpha = 0.75f),
                    )
                    if (reader.indexProgress.isIndexing) {
                        NeuPillBadge(
                            text = "Indexing ${FormatUtils.formatCount(reader.indexProgress.totalLines)}L…",
                            tint = SkyPrimaryDeep,
                            containerColor = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
                ToolMiniChip(
                    icon = Icons.AutoMirrored.Rounded.WrapText,
                    label = if (reader.settings.wordWrap) "Wrap ON" else "Wrap OFF",
                    active = reader.settings.wordWrap,
                    onClick = onToggleWordWrap,
                )
                ToolMiniChip(
                    icon = Icons.Rounded.MyLocation,
                    label = "Jump",
                    active = false,
                    onClick = { showJumpDialog = true },
                )
                ToolMiniChip(
                    icon = Icons.Rounded.Remove,
                    label = "A−",
                    active = false,
                    onClick = { onFontSizeChange(fontSize - 1f) },
                )
                ToolMiniChip(
                    icon = Icons.Rounded.Add,
                    label = "A+",
                    active = false,
                    onClick = { onFontSizeChange(fontSize + 1f) },
                )
                ToolMiniChip(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    active = false,
                    onClick = {
                        window?.let {
                            clipboard.setText(AnnotatedString(it.text))
                            onMessage("Copied visible window (${it.text.length} chars)")
                        }
                    },
                )
            }

            // Sculpted Viewport Code Paper Well
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                // Dynamically calculate visible character capacity from actual screen size & font size
                val charWidthDp = fontSize * 0.61f
                val lineHeightDp = lineHeight * 1.02f
                val gutterReserveDp = if (reader.showLineNumbers) 56f else 12f
                val usableWidthDp = max(120f, maxWidth.value - gutterReserveDp - 24f)
                val usableHeightDp = max(180f, maxHeight.value - 24f)
                val cols = (usableWidthDp / charWidthDp).toInt().coerceIn(28, 180)
                val rows = (usableHeightDp / lineHeightDp).toInt().coerceIn(12, 90)
                val estimatedVisibleChars = (cols * rows).coerceIn(700, 4000)

                LaunchedEffect(estimatedVisibleChars) {
                    onViewportBudgetChanged(estimatedVisibleChars)
                }

                NeuInsetWell(
                    cornerRadius = 22.dp,
                    surfaceColor = SkyCodePaper,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        reader.isLoading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = SkyPrimary, strokeWidth = 3.dp)
                                    Spacer(Modifier.height(10.dp))
                                    Text("Opening viewport slice…", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                            }
                        }
                        reader.errorMessage != null -> {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(reader.errorMessage, style = MaterialTheme.typography.bodyMedium, color = InkSecondary, textAlign = TextAlign.Center)
                            }
                        }
                        window != null -> {
                            val codeTextStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = fontSize.sp,
                                lineHeight = lineHeight.sp,
                                color = SyntaxColors.Plain,
                            )
                            val gutterTextStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = (fontSize * 0.9f).sp,
                                lineHeight = lineHeight.sp,
                                color = InkMuted,
                                textAlign = TextAlign.End,
                            )
                            val maxLineDigits = max(3, (window.lineNumbers.lastOrNull() ?: 1L).toString().length)
                            val gutterWidth = (maxLineDigits * fontSize * 0.62f + 16f).dp
                            val lineNumberBlock = remember(window.lineNumbers) {
                                window.lineNumbers.joinToString("\n")
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(vScroll),
                                ) {
                                    if (reader.showLineNumbers) {
                                        Box(
                                            modifier = Modifier
                                                .width(gutterWidth)
                                                .fillMaxHeight()
                                                .background(SkyGutter)
                                                .border(0.5.dp, NeuBorderSoft)
                                                .padding(vertical = 12.dp, horizontal = 8.dp),
                                        ) {
                                            Text(
                                                text = lineNumberBlock,
                                                style = gutterTextStyle,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }

                                    val codeModifier = if (reader.settings.wordWrap) {
                                        Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp, vertical = 12.dp)
                                    } else {
                                        Modifier
                                            .weight(1f)
                                            .horizontalScroll(hScroll)
                                            .padding(horizontal = 12.dp, vertical = 12.dp)
                                    }

                                    SelectionContainer(modifier = codeModifier) {
                                        Text(
                                            text = highlightedText,
                                            style = codeTextStyle,
                                            softWrap = reader.settings.wordWrap,
                                            modifier = Modifier.testTag("reader_code_text"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Smooth Window Pager + Instant Byte Scrubber
            if (window != null) {
                NeuCard(
                    cornerRadius = 22.dp,
                    elevation = 7.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NeuSoftButton(
                                text = "Prev",
                                onClick = onPrevWindow,
                                tint = if (window.canScrollBack) SkyPrimaryDeep else InkMuted,
                                modifier = Modifier.testTag("reader_prev_window"),
                            )
                            Slider(
                                value = scrubValue,
                                onValueChange = {
                                    isScrubbing = true
                                    scrubValue = it
                                },
                                onValueChangeFinished = {
                                    isScrubbing = false
                                    onScrubToFraction(scrubValue)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = SkyPrimary,
                                    activeTrackColor = SkyPrimary,
                                    inactiveTrackColor = SkySurfaceInset,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reader_scrubber"),
                            )
                            NeuSoftButton(
                                text = "Next",
                                onClick = onNextWindow,
                                tint = if (window.canScrollForward) SkyPrimaryDeep else InkMuted,
                                modifier = Modifier.testTag("reader_next_window"),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${(scrubValue * 100f).roundToInt()}% · ${FormatUtils.formatBytes((window.fileSizeBytes * scrubValue).toLong())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyPrimaryDeep,
                            )
                            Text(
                                text = if (reader.indexProgress.isIndexing) {
                                    "Total: ${FormatUtils.formatBytes(window.fileSizeBytes)}"
                                } else {
                                    "${FormatUtils.formatCount(reader.indexProgress.totalLines)} lines · ${FormatUtils.formatBytes(window.fileSizeBytes)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog && window != null) {
        JumpToDialog(
            totalBytes = window.fileSizeBytes,
            totalLines = reader.indexProgress.totalLines,
            isIndexing = reader.indexProgress.isIndexing,
            onJumpPercent = onScrubToFraction,
            onJumpLine = onJumpToLine,
            onDismiss = { showJumpDialog = false },
        )
    }

    val sp = reader.searchProgress
    if (showHitsSheet && sp != null) {
        SearchHitsSheet(
            query = sp.query,
            hits = sp.hits,
            activeIndex = sp.activeHitIndex,
            truncated = sp.truncatedHitsList,
            onSelect = { onJumpToHit(it) },
            onDismiss = { showHitsSheet = false },
        )
    }
}

@Composable
private fun ToolMiniChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) SkyPrimary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.78f))
            .border(1.dp, if (active) SkyPrimary else Color.White, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) SkyPrimaryDeep else InkSecondary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) SkyPrimaryDeep else InkSecondary,
        )
    }
}

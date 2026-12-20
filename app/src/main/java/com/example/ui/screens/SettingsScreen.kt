package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LanguageRegistry
import com.example.data.BrowserSettings
import com.example.data.ReaderSettings
import com.example.data.UiAccentPreset
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SkySurfaceInset
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    browserSettings: BrowserSettings,
    accentPreset: UiAccentPreset,
    hasAllFilesAccess: Boolean,
    linkedSafTrees: List<Pair<String, String>>,
    onFontSizeChange: (Float) -> Unit,
    onToggleWordWrap: () -> Unit,
    onToggleTelemetry: () -> Unit,
    onTabWidthChange: (Int) -> Unit,
    onUpdateBrowserSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onAccentPresetChange: (UiAccentPreset) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onLinkFolder: () -> Unit,
    onRemoveLinkedTree: (String) -> Unit,
    onOpenSystemInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val languages = LanguageRegistry.supportedLanguagesList()
    val accentPrimary = MaterialTheme.colorScheme.primary
    val accentDeep = MaterialTheme.colorScheme.onPrimaryContainer

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_settings),
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Hidden files, UI theme, reader defaults & system info",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }

            // System Info Entry Card
            item {
                NeuCard(
                    cornerRadius = 22.dp,
                    elevation = 6.dp,
                    onClick = onOpenSystemInfo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_system_info_card"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentPrimary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = accentDeep)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("System Info", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            Text(
                                "RAM, storage, Android version, CPU & Skylem runtime",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                    }
                }
            }

            // File Browser & Hidden Files Settings (Default ON for hidden files)
            item {
                SectionHeader(title = "File browser")
                Spacer(Modifier.height(10.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingSwitchRow(
                            title = "Show hidden files",
                            subtitle = "Display files and folders starting with \".\" (on by default)",
                            checked = browserSettings.showHiddenFiles,
                            onCheckedChange = { checked ->
                                onUpdateBrowserSettings { it.copy(showHiddenFiles = checked) }
                            },
                            testTag = "toggle_show_hidden_files",
                        )
                        SettingSwitchRow(
                            title = "Smart folder icons",
                            subtitle = "Match Android/app folders & sniff contents for icons",
                            checked = browserSettings.smartFolderIcons,
                            onCheckedChange = { checked ->
                                onUpdateBrowserSettings { it.copy(smartFolderIcons = checked) }
                            },
                        )
                        SettingSwitchRow(
                            title = "Compact list rows",
                            subtitle = "Fit more files on screen with tighter padding",
                            checked = browserSettings.compactRows,
                            onCheckedChange = { checked ->
                                onUpdateBrowserSettings { it.copy(compactRows = checked) }
                            },
                        )
                        SettingSwitchRow(
                            title = "Show extension badges",
                            subtitle = "Display language pills like JAVA, CPP, JSON on rows",
                            checked = browserSettings.showExtensionBadges,
                            onCheckedChange = { checked ->
                                onUpdateBrowserSettings { it.copy(showExtensionBadges = checked) }
                            },
                        )
                    }
                }
            }

            // UI Theme Accent Selector
            item {
                SectionHeader(title = "Appearance & accent")
                Spacer(Modifier.height(10.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme accent", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            UiAccentPreset.entries.forEach { preset ->
                                val selected = preset == accentPreset
                                val swatch = Color(preset.primaryHex)
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) swatch.copy(alpha = 0.16f) else SkySurfaceInset.copy(alpha = 0.7f))
                                        .border(
                                            1.dp,
                                            if (selected) swatch else Color.White.copy(alpha = 0.7f),
                                            RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onAccentPresetChange(preset) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatch),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color(preset.deepHex) else InkSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reader Preferences Card
            item {
                SectionHeader(title = "Reader defaults")
                Spacer(Modifier.height(10.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Code font size", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                NeuPillBadge(text = "${settings.fontSizeSp.toInt()} sp", tint = accentDeep, containerColor = accentPrimary.copy(alpha = 0.12f))
                            }
                            Slider(
                                value = settings.fontSizeSp,
                                onValueChange = onFontSizeChange,
                                valueRange = 10f..22f,
                                steps = 11,
                                colors = SliderDefaults.colors(
                                    thumbColor = accentPrimary,
                                    activeTrackColor = accentPrimary,
                                    inactiveTrackColor = SkySurfaceInset,
                                ),
                            )
                        }

                        Column {
                            Text("Tab width", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 4, 8).forEach { w ->
                                    val selected = settings.tabWidth == w
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) accentPrimary.copy(alpha = 0.16f) else SkySurfaceInset)
                                            .border(1.dp, if (selected) accentPrimary else Color.White.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                            .clickable { onTabWidthChange(w) }
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "$w spaces",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accentDeep else InkSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        SettingSwitchRow(
                            title = "Soft word wrap",
                            subtitle = "Wrap long lines inside the viewport",
                            checked = settings.wordWrap,
                            onCheckedChange = { onToggleWordWrap() },
                        )

                        SettingSwitchRow(
                            title = "Viewport telemetry bar",
                            subtitle = "Show rendered character budget (+500 buf)",
                            checked = settings.showWindowTelemetry,
                            onCheckedChange = { onToggleTelemetry() },
                        )
                    }
                }
            }

            // Storage Permissions & Linked Folders
            item {
                SectionHeader(title = "Storage access")
                Spacer(Modifier.height(10.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (hasAllFilesAccess) StatusSuccess else accentDeep,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("All files access", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                Text(
                                    text = if (hasAllFilesAccess) "Enabled for local storage & /mnt/media_rw"
                                    else "Tap to grant full direct file access",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            if (hasAllFilesAccess) {
                                NeuPillBadge(text = "ON", tint = StatusSuccess, containerColor = StatusSuccessSoft)
                            } else {
                                NeuSoftButton(text = "Enable", onClick = onRequestAllFilesAccess, tint = accentDeep)
                            }
                        }
                        NeuSoftButton(
                            text = "Link external drive or folder (SAF)",
                            icon = Icons.Rounded.AddLink,
                            onClick = onLinkFolder,
                            tint = accentDeep,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (linkedSafTrees.isNotEmpty()) {
                item {
                    SectionHeader(title = stringResource(R.string.linked_drives))
                }
                items(linkedSafTrees, key = { it.first }) { (uri, label) ->
                    NeuCard(
                        cornerRadius = 18.dp,
                        elevation = 5.dp,
                        contentPadding = PaddingValues(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = accentDeep)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.titleSmall, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(uri, style = MaterialTheme.typography.labelSmall, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            NeuIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Unlink folder",
                                onClick = { onRemoveLinkedTree(uri) },
                                tint = InkMuted,
                                visualSize = 34.dp,
                            )
                        }
                    }
                }
            }

            // Supported Syntax Highlighting & Auto Line-Number Rules
            item {
                SectionHeader(
                    title = "Syntax highlighting languages",
                    subtitle = "Line numbers auto-ON for listed languages; OFF for plain/other files",
                )
                Spacer(Modifier.height(10.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        languages.forEach { lang ->
                            val extLabel = lang.extensions.take(3).joinToString("/") { ".$it" }
                            NeuPillBadge(
                                text = "${lang.displayName} ($extLabel)",
                                tint = accentDeep,
                                containerColor = accentPrimary.copy(alpha = 0.12f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

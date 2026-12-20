package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FormatUtils
import com.example.data.BookmarkEntry
import com.example.data.RecentFileEntry
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep

@Composable
fun StarredScreen(
    bookmarks: List<BookmarkEntry>,
    recents: List<RecentFileEntry>,
    onOpenBookmark: (BookmarkEntry) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onOpenRecent: (RecentFileEntry) -> Unit,
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_starred),
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary,
                )
                Text(
                    text = "Pinned files, drives, and reading history",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }

            if (bookmarks.isEmpty() && recents.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_empty_vault),
                            contentDescription = stringResource(R.string.cd_empty_illustration),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(190.dp)
                                .clip(RoundedCornerShape(24.dp)),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.empty_starred_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.empty_starred_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (bookmarks.isNotEmpty()) {
                item {
                    SectionHeader(title = "Pinned items")
                }
                items(bookmarks, key = { it.key }) { item ->
                    NeuCard(
                        cornerRadius = 20.dp,
                        elevation = 5.dp,
                        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        onClick = { onOpenBookmark(item) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileTypeBadge(name = item.name, isDirectory = item.isDirectory, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (item.isDirectory) "Folder" else FormatUtils.formatBytes(item.sizeBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            NeuIconButton(
                                icon = Icons.Rounded.Star,
                                contentDescription = stringResource(R.string.cd_star),
                                onClick = { onRemoveBookmark(item.key) },
                                tint = SkyPrimary,
                                visualSize = 36.dp,
                            )
                        }
                    }
                }
            }

            if (recents.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(
                        title = stringResource(R.string.recent_files),
                        trailing = {
                            NeuIconButton(
                                icon = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear recent history",
                                onClick = onClearRecents,
                                tint = InkMuted,
                                visualSize = 36.dp,
                            )
                        },
                    )
                }
                items(recents, key = { it.key }) { recent ->
                    NeuCard(
                        cornerRadius = 18.dp,
                        elevation = 5.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenRecent(recent) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileTypeBadge(name = recent.name, isDirectory = false, size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = recent.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${FormatUtils.formatBytes(recent.sizeBytes)} · L${FormatUtils.formatCount(recent.lastLineNumber)} · ${FormatUtils.formatDateShort(recent.openedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            NeuPillBadge(text = "Open", tint = SkyPrimaryDeep)
                        }
                    }
                }
            }
        }
    }
}

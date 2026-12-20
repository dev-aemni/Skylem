package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.FormatUtils
import com.example.data.RecentFileEntry
import com.example.data.StorageVolumeInfo
import com.example.data.VolumeKind
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.NeuSkyButton
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.volumeIcon
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SkyPrimary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.SkyPrimaryLight
import com.example.ui.theme.SkyPrimarySoft
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningSoft

@Composable
fun DrivesDashboardScreen(
    volumes: List<StorageVolumeInfo>,
    recents: List<RecentFileEntry>,
    hasAllFilesAccess: Boolean,
    benchmarkProgress: Float?,
    onOpenVolume: (StorageVolumeInfo) -> Unit,
    onOpenRecent: (RecentFileEntry) -> Unit,
    onPickAnyFile: () -> Unit,
    onLinkFolder: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRefreshVolumes: () -> Unit,
    onGenerateBenchmark: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryVolumes = volumes.filter { it.kind == VolumeKind.INTERNAL || it.kind == VolumeKind.APP_WORKSPACE }
    val connectedDevices = volumes.filter {
        it.kind == VolumeKind.REMOVABLE_SD ||
            it.kind == VolumeKind.USB_OTG ||
            it.kind == VolumeKind.MEDIA_RW ||
            it.kind == VolumeKind.SAF_TREE
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = stringResource(R.string.hero_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    NeuIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        onClick = onRefreshVolumes,
                        tint = SkyPrimaryDeep,
                        modifier = Modifier.testTag("refresh_drives_button"),
                    )
                }
            }

            // Sculpted Hero Banner with generated frosted glass art
            item {
                NeuCard(
                    cornerRadius = 26.dp,
                    elevation = 9.dp,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_skylem_hero),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFEAF4FF).copy(alpha = 0.90f),
                                            Color(0xFFEAF4FF).copy(alpha = 0.62f),
                                            Color(0xFFEAF4FF).copy(alpha = 0.18f),
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth(0.78f)) {
                                NeuPillBadge(
                                    text = "VIEWPORT + 500 BUF",
                                    icon = Icons.Rounded.Bolt,
                                    tint = SkyPrimaryDeep,
                                    containerColor = Color.White.copy(alpha = 0.86f),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Open 10 MB+ files smoothly",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = InkPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Only visible characters render on screen with instant search & syntax color.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NeuSkyButton(
                                    text = stringResource(R.string.open_any_file),
                                    icon = Icons.Rounded.Description,
                                    onClick = onPickAnyFile,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hero_open_file_button"),
                                )
                                NeuSoftButton(
                                    text = stringResource(R.string.link_drive),
                                    icon = Icons.Rounded.AddLink,
                                    onClick = onLinkFolder,
                                    tint = SkyPrimaryDeep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hero_link_drive_button"),
                                )
                            }
                        }
                    }
                }
            }

            // All Files Access Permission Banner
            item {
                AnimatedVisibility(visible = !hasAllFilesAccess) {
                    NeuCard(
                        cornerRadius = 22.dp,
                        elevation = 6.dp,
                        onClick = onRequestAllFilesAccess,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("all_files_access_card"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StatusWarningSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = StatusWarning)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.all_files_access_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = stringResource(R.string.all_files_access_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            NeuPillBadge(
                                text = stringResource(R.string.grant_access),
                                tint = SkyPrimaryDeep,
                                containerColor = SkyPrimarySoft,
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = hasAllFilesAccess) {
                    NeuCard(
                        cornerRadius = 18.dp,
                        elevation = 4.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.all_files_access_granted),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            NeuPillBadge(
                                text = "ACTIVE",
                                tint = StatusSuccess,
                                containerColor = StatusSuccessSoft,
                            )
                        }
                    }
                }
            }

            // Local & Workspace Storage
            item {
                SectionHeader(title = stringResource(R.string.internal_storage))
            }
            items(primaryVolumes, key = { it.id }) { vol ->
                VolumeCard(
                    volume = vol,
                    onClick = { onOpenVolume(vol) },
                    onLinkFallback = onLinkFolder,
                )
            }

            // Connected Devices (/mnt/media_rw/xxxx-xxxx/, USB OTG, SD, Linked SAF)
            item {
                SectionHeader(
                    title = stringResource(R.string.connected_devices),
                    subtitle = "/mnt/media_rw · SD cards · USB OTG · Linked folders",
                    trailing = {
                        NeuSoftButton(
                            text = "Add",
                            icon = Icons.Rounded.AddLink,
                            onClick = onLinkFolder,
                            tint = SkyPrimaryDeep,
                        )
                    },
                )
            }
            if (connectedDevices.isEmpty()) {
                item {
                    NeuCard(
                        cornerRadius = 20.dp,
                        elevation = 5.dp,
                        onClick = onLinkFolder,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SkyPrimarySoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Usb, contentDescription = null, tint = SkyPrimaryDeep)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No external drives detected",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "Insert a USB/SD device or tap to pin any folder or /mnt/media_rw volume.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                        }
                    }
                }
            } else {
                items(connectedDevices, key = { it.id }) { vol ->
                    VolumeCard(
                        volume = vol,
                        onClick = { onOpenVolume(vol) },
                        onLinkFallback = onLinkFolder,
                    )
                }
            }

            // 10 MB Stress-Test Generator (real file on disk)
            item {
                SectionHeader(title = stringResource(R.string.quick_tools))
                Spacer(Modifier.height(10.dp))
                NeuCard(
                    cornerRadius = 22.dp,
                    elevation = 6.dp,
                    onClick = { if (benchmarkProgress == null) onGenerateBenchmark() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_benchmark_card"),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Brush.linearGradient(listOf(SkyPrimaryLight, SkyPrimary))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.create_benchmark),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = stringResource(R.string.benchmark_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                        }
                        if (benchmarkProgress != null) {
                            Spacer(Modifier.height(12.dp))
                            NeuProgressBar(progress = benchmarkProgress, height = 8.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Writing 10 MB file… ${(benchmarkProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyPrimaryDeep,
                            )
                        }
                    }
                }
            }

            // Recent Files
            if (recents.isNotEmpty()) {
                item {
                    SectionHeader(title = stringResource(R.string.recent_files))
                }
                items(recents.take(6), key = { it.key }) { recent ->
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
                                    text = "${FormatUtils.formatBytes(recent.sizeBytes)} · Line ${FormatUtils.formatCount(recent.lastLineNumber)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            NeuPillBadge(text = "Resume")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeCard(
    volume: StorageVolumeInfo,
    onClick: () -> Unit,
    onLinkFallback: () -> Unit,
) {
    val isRestricted = !volume.isReadable && !volume.isSafUri
    NeuCard(
        cornerRadius = 22.dp,
        elevation = 6.dp,
        onClick = { if (isRestricted) onLinkFallback() else onClick() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("volume_card_${volume.id}"),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(SkyPrimaryLight.copy(alpha = 0.25f), SkyPrimary.copy(alpha = 0.14f)),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = volumeIcon(volume.kind),
                        contentDescription = null,
                        tint = SkyPrimaryDeep,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = volume.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = volume.mountHint ?: volume.pathOrUri,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (isRestricted) {
                    NeuPillBadge(
                        text = "Grant via picker",
                        tint = StatusWarning,
                        containerColor = StatusWarningSoft,
                    )
                } else if (volume.isSafUri) {
                    NeuPillBadge(text = "SAF")
                } else if (volume.kind == VolumeKind.MEDIA_RW) {
                    NeuPillBadge(text = "media_rw", tint = StatusSuccess, containerColor = StatusSuccessSoft)
                } else {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                }
            }

            if (volume.totalBytes > 0L && volume.freeBytes >= 0L) {
                Spacer(Modifier.height(14.dp))
                NeuProgressBar(progress = volume.usedFraction, height = 9.dp)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${FormatUtils.formatBytes(volume.usedBytes)} used",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = InkSecondary,
                    )
                    Text(
                        text = "${FormatUtils.formatBytes(volume.freeBytes)} free of ${FormatUtils.formatBytes(volume.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }
            }
        }
    }
}

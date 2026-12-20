package com.example.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.FormatUtils
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuIconButton
import com.example.ui.components.NeuInsetWell
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuProgressBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.SkylemBackdrop
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SkyPrimaryDeep
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft

@Composable
fun SystemInfoScreen(
    hasAllFilesAccess: Boolean,
    mountedVolumesCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onBack)

    val memoryInfo = remember(refreshTick) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        mi
    }
    val storageStats = remember(refreshTick) {
        runCatching {
            val s = StatFs(Environment.getExternalStorageDirectory().absolutePath)
            s.totalBytes to s.availableBytes
        }.getOrDefault(0L to 0L)
    }
    val displayMetrics = remember { context.resources.displayMetrics }
    val runtimeHeapUsed = remember(refreshTick) {
        val rt = Runtime.getRuntime()
        (rt.totalMemory() - rt.freeMemory()) to rt.maxMemory()
    }

    val ramTotal = memoryInfo.totalMem
    val ramAvail = memoryInfo.availMem
    val ramUsed = (ramTotal - ramAvail).coerceAtLeast(0L)
    val ramFrac = if (ramTotal > 0L) (ramUsed.toDouble() / ramTotal.toDouble()).toFloat() else 0f

    val storTotal = storageStats.first
    val storFree = storageStats.second
    val storUsed = (storTotal - storFree).coerceAtLeast(0L)
    val storFrac = if (storTotal > 0L) (storUsed.toDouble() / storTotal.toDouble()).toFloat() else 0f

    SkylemBackdrop(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeuIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            onClick = onBack,
                            visualSize = 38.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "System Info",
                                style = MaterialTheme.typography.headlineMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "Live device hardware, OS & Skylem telemetry",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                        NeuIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                            onClick = { refreshTick++ },
                            tint = SkyPrimaryDeep,
                            visualSize = 38.dp,
                        )
                    }
                }

                // RAM Meter Card
                item {
                    NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = SkyPrimaryDeep)
                                Spacer(Modifier.width(10.dp))
                                Text("Memory (RAM)", style = MaterialTheme.typography.titleMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                                NeuPillBadge(text = "${(ramFrac * 100).toInt()}% used")
                            }
                            Spacer(Modifier.height(12.dp))
                            NeuProgressBar(progress = ramFrac, height = 10.dp)
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${FormatUtils.formatBytes(ramUsed)} used", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text("${FormatUtils.formatBytes(ramAvail)} free / ${FormatUtils.formatBytes(ramTotal)}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                            if (memoryInfo.lowMemory) {
                                Spacer(Modifier.height(6.dp))
                                Text("System reports low memory pressure", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            }
                        }
                    }
                }

                // Internal Storage Meter Card
                item {
                    NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, tint = SkyPrimaryDeep)
                                Spacer(Modifier.width(10.dp))
                                Text("Internal Storage", style = MaterialTheme.typography.titleMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                                NeuPillBadge(text = "${(storFrac * 100).toInt()}% used")
                            }
                            Spacer(Modifier.height(12.dp))
                            NeuProgressBar(progress = storFrac, height = 10.dp)
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${FormatUtils.formatBytes(storUsed)} used", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Text("${FormatUtils.formatBytes(storFree)} free / ${FormatUtils.formatBytes(storTotal)}", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                            }
                        }
                    }
                }

                // Device & OS
                item {
                    SectionHeader(title = "Device & Android")
                    Spacer(Modifier.height(8.dp))
                    NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = SkyPrimaryDeep)
                                Spacer(Modifier.width(8.dp))
                                Text("${Build.MANUFACTURER} ${Build.MODEL}", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            }
                            NeuInsetWell(contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SysInfoRow("Brand", Build.BRAND)
                                    SysInfoRow("Device", Build.DEVICE)
                                    SysInfoRow("Hardware", Build.HARDWARE)
                                    SysInfoRow("Board", Build.BOARD)
                                    SysInfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                                    SysInfoRow("Security patch", Build.VERSION.SECURITY_PATCH.ifBlank { "—" })
                                    SysInfoRow("Build ID", Build.DISPLAY)
                                    SysInfoRow("Kernel", System.getProperty("os.version") ?: "—")
                                }
                            }
                        }
                    }
                }

                // CPU & Display
                item {
                    SectionHeader(title = "Processor & Display")
                    Spacer(Modifier.height(8.dp))
                    NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.DeveloperBoard, contentDescription = null, tint = SkyPrimaryDeep)
                                Spacer(Modifier.width(8.dp))
                                Text("Architecture & Screen", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                            }
                            NeuInsetWell(contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SysInfoRow("CPU Cores", "${Runtime.getRuntime().availableProcessors()} cores")
                                    SysInfoRow("ABIs", Build.SUPPORTED_ABIS.joinToString(", "))
                                    SysInfoRow("Resolution", "${displayMetrics.widthPixels} × ${displayMetrics.heightPixels} px")
                                    SysInfoRow("Density", "${displayMetrics.densityDpi} dpi (${String.format("%.2f", displayMetrics.density)}x)")
                                }
                            }
                        }
                    }
                }

                // Skylem App Runtime
                item {
                    SectionHeader(title = "Skylem App")
                    Spacer(Modifier.height(8.dp))
                    NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        NeuInsetWell(contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SysInfoRow("Version", "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
                                SysInfoRow("Package", context.packageName)
                                SysInfoRow("App Heap", "${FormatUtils.formatBytes(runtimeHeapUsed.first)} / ${FormatUtils.formatBytes(runtimeHeapUsed.second)}")
                                SysInfoRow("Volumes", "$mountedVolumesCount detected")
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("All Files", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.width(106.dp))
                                    NeuPillBadge(
                                        text = if (hasAllFilesAccess) "ENABLED" else "LIMITED",
                                        tint = if (hasAllFilesAccess) StatusSuccess else SkyPrimaryDeep,
                                        containerColor = if (hasAllFilesAccess) StatusSuccessSoft else MaterialTheme.colorScheme.primaryContainer,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SysInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkMuted,
            modifier = Modifier.width(106.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

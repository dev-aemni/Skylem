package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.NeuCard
import com.example.ui.components.NeuInsetWell
import com.example.ui.components.NeuPillBadge
import com.example.ui.components.NeuSkyButton
import com.example.ui.components.NeuSoftButton
import com.example.ui.components.SkylemBackdrop
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

/**
 * First-launch onboarding gate prompting users to grant All Files Access
 * so Skylem can seamlessly browse local storage and /mnt/media_rw volumes.
 */
@Composable
fun AllFilesPermissionScreen(
    onGrantClick: () -> Unit,
    onContinueLimited: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SkylemBackdrop(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NeuPillBadge(
                    text = "STORAGE SETUP",
                    icon = Icons.Rounded.LockOpen,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color.White.copy(alpha = 0.6f))
                        .border(1.dp, Color.White, RoundedCornerShape(36.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_empty_vault),
                        contentDescription = stringResource(R.string.cd_empty_illustration),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Allow All Files Access",
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "To browse internal storage, open heavy 10 MB+ files directly, and read connected /mnt/media_rw drives without interruptions, Skylem needs All Files Access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                NeuCard(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    NeuInsetWell(contentPadding = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PermissionBenefitRow(Icons.Rounded.FolderOpen, "Seamless local storage browsing & editing")
                            PermissionBenefitRow(Icons.Rounded.Usb, "Direct access to SD cards & /mnt/media_rw")
                            PermissionBenefitRow(Icons.Rounded.Bolt, "Instant seeking inside 10 MB+ code & log files")
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
                NeuSkyButton(
                    text = "Enable All Files Access",
                    icon = Icons.Rounded.LockOpen,
                    onClick = onGrantClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_grant_all_files"),
                )
                Spacer(Modifier.height(12.dp))
                NeuSoftButton(
                    text = "Continue with limited access",
                    onClick = onContinueLimited,
                    tint = InkSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_skip_all_files"),
                )
            }
        }
    }
}

@Composable
private fun PermissionBenefitRow(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
        )
    }
}

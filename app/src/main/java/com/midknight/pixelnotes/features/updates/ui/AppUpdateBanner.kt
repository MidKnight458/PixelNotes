package com.midknight.pixelnotes.features.updates.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.midknight.pixelnotes.domain.HapticManager
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateState
import com.midknight.pixelnotes.ui.components.ExpressiveWavyProgressIndicator

@Composable
fun AppUpdateBanner(
    state: AppUpdateState,
    onOpenDialog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val update = state.availableUpdate ?: return
    if (state.dismissedBanner && !state.isDownloading) return

    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }

    val containerColor = if (state.isReadyToInstall) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (state.isReadyToInstall) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    val title = when {
        state.isDownloading -> "Downloading ${update.version.display} (${state.downloadPercent}%)"
        state.isReadyToInstall -> "Update ${update.version.display} ready to install"
        else -> "Update ${update.version.display} available"
    }

    val subtitle = when {
        state.isDownloading -> "Tap to view progress"
        state.isReadyToInstall -> "Tap to install now"
        else -> "Tap to view release notes"
    }

    val icon = when {
        state.isDownloading -> Icons.Rounded.Downloading
        state.isReadyToInstall -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.SystemUpdate
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable {
                haptic.click()
                onOpenDialog()
            },
        shape = RoundedCornerShape(24.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                if (!state.isDownloading) {
                    IconButton(
                        onClick = {
                            haptic.click()
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss update banner",
                            tint = contentColor
                        )
                    }
                }
            }
            if (state.isDownloading) {
                ExpressiveWavyProgressIndicator(
                    progress = if (state.totalBytes > 0L) state.downloadProgress.coerceIn(0f, 1f) else null,
                    modifier = Modifier.fillMaxWidth(),
                    color = contentColor,
                    trackColor = contentColor.copy(alpha = 0.24f)
                )
            }
        }
    }
}

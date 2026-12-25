package com.midknight.pixelnotes.features.updates.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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

@Composable
fun AppUpdateSettingsCard(
    state: AppUpdateState,
    onToggleAutoDownload: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = remember { HapticManager(context) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Installed Version",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = state.installedVersion?.display ?: "Unknown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Automatic updates (background download)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Downloads new releases silently and asks before installing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
                Switch(
                    checked = state.autoDownloadEnabled,
                    onCheckedChange = {
                        haptic.tick()
                        onToggleAutoDownload(it)
                    },
                    thumbContent = {
                        Icon(
                            imageVector = if (state.autoDownloadEnabled) {
                                Icons.Rounded.Check
                            } else {
                                Icons.Rounded.Close
                            },
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                )
            }

            val statusText = when {
                state.isChecking -> "Checking GitHub Releases..."
                state.isDownloading -> "Downloading ${state.availableUpdate?.version?.display ?: "update"} (${state.downloadPercent}%)"
                state.isReadyToInstall -> "Update ${state.availableUpdate?.version?.display ?: ""} is ready to install."
                state.needsInstallPermission -> "Install permission required in Android Settings."
                state.hasUpdate -> "Update ${state.availableUpdate?.version?.display ?: ""} is available."
                state.checkedUpToDate -> "You are up to date."
                !state.errorMessage.isNullOrBlank() -> state.errorMessage
                else -> "Check GitHub Releases for newer versions."
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (!state.errorMessage.isNullOrBlank() && !state.isChecking && !state.hasUpdate) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            if (state.isDownloading) {
                LinearProgressIndicator(
                    progress = { state.downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        haptic.click()
                        onCheckForUpdates()
                    },
                    enabled = !state.isChecking && !state.isDownloading
                ) {
                    if (state.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (state.isChecking) "Checking..." else "Check for Updates")
                }

                if (state.hasUpdate) {
                    OutlinedButton(
                        onClick = {
                            haptic.click()
                            onOpenUpdateDialog()
                        }
                    ) {
                        Text(
                            when {
                                state.isReadyToInstall -> "Install Now"
                                state.needsInstallPermission -> "Open Settings"
                                else -> "View Update"
                            }
                        )
                    }
                }
            }
        }
    }
}

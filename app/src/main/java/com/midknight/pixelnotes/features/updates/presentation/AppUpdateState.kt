package com.midknight.pixelnotes.features.updates.presentation

import com.midknight.pixelnotes.features.updates.domain.AppUpdateInfo
import com.midknight.pixelnotes.features.updates.domain.AppVersion

data class AppUpdateState(
    val installedVersion: AppVersion? = null,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val isBackgroundDownload: Boolean = false,
    val downloadProgress: Float = 0f,
    val receivedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val availableUpdate: AppUpdateInfo? = null,
    val downloadedApkPath: String? = null,
    val needsInstallPermission: Boolean = false,
    val dismissedBanner: Boolean = false,
    val checkedUpToDate: Boolean = false,
    val autoDownloadEnabled: Boolean = false,
    val pendingInstallPromptTag: String? = null,
    val errorMessage: String? = null
) {
    val hasUpdate: Boolean
        get() = availableUpdate != null

    val isReadyToInstall: Boolean
        get() = availableUpdate != null && !downloadedApkPath.isNullOrBlank() && !isDownloading

    val downloadPercent: Int
        get() = (downloadProgress.coerceIn(0f, 1f) * 100f).toInt()
}

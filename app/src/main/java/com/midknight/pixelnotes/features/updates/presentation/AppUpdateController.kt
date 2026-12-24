package com.midknight.pixelnotes.features.updates.presentation

import com.midknight.pixelnotes.features.updates.data.GitHubUpdateService
import com.midknight.pixelnotes.features.updates.domain.ApkInstallLaunchResult
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelToken
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelledException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class AppUpdateController(
    private val service: GitHubUpdateService,
    private val preferencesStore: AppUpdatePreferencesStore,
    private val scope: CoroutineScope,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    autoInitialize: Boolean = true
) {
    private val mutableState = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = mutableState.asStateFlow()

    private var initialized = false
    private var silentCheckExecuted = false
    private var downloadEpoch = 0L
    private var activeCancelToken: UpdateDownloadCancelToken? = null
    private var activeDownloadBackgrounded = false
    private var lastProgressEmitMs = 0L
    private val promptedTags = mutableSetOf<String>()

    init {
        if (autoInitialize) {
            initialize()
        }
    }

    fun initialize() {
        if (initialized) return
        initialized = true
        val installed = service.readInstalledVersion()
        val autoDownload = preferencesStore.readAutoDownloadEnabled()
        val cleanupResult = service.cleanupStaleApks(installedVersion = installed, deleteAll = false)
        mutableState.update { current ->
            current.copy(
                installedVersion = installed,
                autoDownloadEnabled = autoDownload,
                downloadedApkPath = cleanupResult.preservedApkFile?.absolutePath
            )
        }
    }

    fun setAutoDownloadEnabled(enabled: Boolean) {
        initialize()
        preferencesStore.writeAutoDownloadEnabled(enabled)
        mutableState.update { it.copy(autoDownloadEnabled = enabled) }
        if (!enabled) return

        val snapshot = mutableState.value
        val available = snapshot.availableUpdate
        when {
            available != null && !snapshot.downloadedApkPath.isNullOrBlank() -> {
                emitInstallPromptIfNeeded(available.tagName)
            }
            available != null && !snapshot.isDownloading -> {
                startDownload(autoTriggered = true, launchInstallerDirectly = false)
            }
            available == null && !snapshot.isChecking && !snapshot.checkedUpToDate -> {
                checkForUpdate(silent = true)
            }
        }
    }

    fun checkOnceSilently() {
        initialize()
        if (!service.isAndroidPlatform || silentCheckExecuted) return
        silentCheckExecuted = true
        checkForUpdate(silent = true)
    }

    fun checkForUpdate(silent: Boolean = false) {
        initialize()
        if (!service.isAndroidPlatform) return
        if (mutableState.value.isChecking) return

        mutableState.update { current ->
            current.copy(
                isChecking = true,
                checkedUpToDate = false,
                errorMessage = if (silent) current.errorMessage else null
            )
        }

        scope.launch {
            try {
                val installed = service.readInstalledVersion()
                val latest = service.fetchLatestRelease()
                if (latest == null || !latest.version.isNewerThan(installed)) {
                    service.cleanupStaleApks(installedVersion = installed, deleteAll = true)
                    mutableState.update { current ->
                        current.copy(
                            installedVersion = installed,
                            isChecking = false,
                            availableUpdate = null,
                            downloadedApkPath = null,
                            needsInstallPermission = false,
                            checkedUpToDate = true,
                            pendingInstallPromptTag = null,
                            errorMessage = null
                        )
                    }
                    return@launch
                }

                val cachedApk = service.findVerifiedCachedApk(
                    installedVersion = installed,
                    expectedUpdate = latest
                )
                val autoDownload = mutableState.value.autoDownloadEnabled
                mutableState.update { current ->
                    current.copy(
                        installedVersion = installed,
                        isChecking = false,
                        availableUpdate = latest,
                        downloadedApkPath = cachedApk?.absolutePath,
                        needsInstallPermission = false,
                        dismissedBanner = false,
                        checkedUpToDate = false,
                        errorMessage = null
                    )
                }

                if (cachedApk != null && autoDownload) {
                    emitInstallPromptIfNeeded(latest.tagName)
                } else if (cachedApk == null && autoDownload && !mutableState.value.isDownloading) {
                    startDownload(autoTriggered = true, launchInstallerDirectly = false)
                }
            } catch (e: Exception) {
                mutableState.update { current ->
                    current.copy(
                        isChecking = false,
                        errorMessage = if (silent) null else (e.message ?: "Unable to check for updates")
                    )
                }
            }
        }
    }

    fun downloadAndInstall() {
        startDownload(autoTriggered = false, launchInstallerDirectly = true)
    }

    fun startDownload(
        autoTriggered: Boolean,
        launchInstallerDirectly: Boolean
    ) {
        initialize()
        val update = mutableState.value.availableUpdate ?: return
        if (mutableState.value.isDownloading) return

        val existingPath = mutableState.value.downloadedApkPath
        if (!existingPath.isNullOrBlank()) {
            val existingFile = File(existingPath)
            val installed = service.readInstalledVersion()
            if (existingFile.exists() && service.findVerifiedCachedApk(installed, update) != null) {
                if (launchInstallerDirectly) {
                    handleInstallResult(service.installApk(existingFile))
                } else {
                    emitInstallPromptIfNeeded(update.tagName)
                }
                return
            }
        }

        val currentEpoch = ++downloadEpoch
        val cancelToken = UpdateDownloadCancelToken()
        activeCancelToken = cancelToken
        activeDownloadBackgrounded = autoTriggered || !launchInstallerDirectly
        lastProgressEmitMs = 0L

        mutableState.update { current ->
            current.copy(
                isDownloading = true,
                isBackgroundDownload = activeDownloadBackgrounded,
                downloadProgress = 0f,
                receivedBytes = 0L,
                totalBytes = update.apkSizeBytes,
                downloadedApkPath = null,
                needsInstallPermission = false,
                dismissedBanner = false,
                errorMessage = null
            )
        }

        scope.launch {
            try {
                val apkFile = service.downloadApk(
                    updateInfo = update,
                    cancelToken = cancelToken
                ) { received, total ->
                    if (currentEpoch != downloadEpoch) return@downloadApk
                    val now = clockMs()
                    val isComplete = total > 0L && received >= total
                    if (!isComplete && (now - lastProgressEmitMs) < PROGRESS_THROTTLE_MS) {
                        return@downloadApk
                    }
                    lastProgressEmitMs = now
                    val progress = if (total > 0L) {
                        (received.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    mutableState.update { current ->
                        current.copy(
                            downloadProgress = progress,
                            receivedBytes = received,
                            totalBytes = if (total > 0L) total else current.totalBytes
                        )
                    }
                }

                if (currentEpoch != downloadEpoch) return@launch
                val wasBackgrounded = activeDownloadBackgrounded
                activeCancelToken = null
                mutableState.update { current ->
                    current.copy(
                        isDownloading = false,
                        isBackgroundDownload = false,
                        downloadProgress = 1f,
                        receivedBytes = apkFile.length(),
                        totalBytes = if (current.totalBytes > 0L) current.totalBytes else apkFile.length(),
                        downloadedApkPath = apkFile.absolutePath,
                        errorMessage = null
                    )
                }

                if (launchInstallerDirectly && !wasBackgrounded) {
                    handleInstallResult(service.installApk(apkFile))
                } else {
                    emitInstallPromptIfNeeded(update.tagName)
                }
            } catch (_: UpdateDownloadCancelledException) {
                if (currentEpoch != downloadEpoch) return@launch
                activeCancelToken = null
                mutableState.update { current ->
                    current.copy(
                        isDownloading = false,
                        isBackgroundDownload = false,
                        downloadProgress = 0f,
                        receivedBytes = 0L,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                if (currentEpoch != downloadEpoch) return@launch
                activeCancelToken = null
                mutableState.update { current ->
                    current.copy(
                        isDownloading = false,
                        isBackgroundDownload = false,
                        downloadProgress = 0f,
                        receivedBytes = 0L,
                        errorMessage = e.message ?: "Failed to download update"
                    )
                }
            }
        }
    }

    fun continueDownloadInBackground() {
        if (!mutableState.value.isDownloading) return
        activeDownloadBackgrounded = true
        mutableState.update { current ->
            current.copy(
                isBackgroundDownload = true,
                dismissedBanner = false
            )
        }
    }

    fun cancelDownload() {
        downloadEpoch += 1
        val token = activeCancelToken
        activeCancelToken = null
        activeDownloadBackgrounded = false
        token?.cancel()
        mutableState.update { current ->
            current.copy(
                isDownloading = false,
                isBackgroundDownload = false,
                downloadProgress = 0f,
                receivedBytes = 0L,
                errorMessage = null
            )
        }
    }

    fun consumeInstallPrompt(): String? {
        val tag = mutableState.value.pendingInstallPromptTag ?: return null
        promptedTags.add(tag)
        mutableState.update { it.copy(pendingInstallPromptTag = null) }
        return tag
    }

    fun retryInstallDownloadedApk() {
        val path = mutableState.value.downloadedApkPath ?: return
        val apkFile = File(path)
        if (!apkFile.exists()) {
            mutableState.update { current ->
                current.copy(
                    downloadedApkPath = null,
                    errorMessage = "Downloaded update file is missing. Please download again."
                )
            }
            return
        }
        handleInstallResult(service.installApk(apkFile))
    }

    fun openInstallPermissionSettings() {
        service.openInstallUnknownAppsSettings()
    }

    fun refreshInstallPermissionState() {
        if (!mutableState.value.needsInstallPermission) return
        if (service.canRequestPackageInstalls()) {
            mutableState.update { it.copy(needsInstallPermission = false, errorMessage = null) }
        }
    }

    fun openReleaseInBrowser() {
        val url = mutableState.value.availableUpdate?.htmlUrl ?: return
        service.openReleaseUrl(url)
    }

    fun dismissBanner() {
        mutableState.update { it.copy(dismissedBanner = true) }
    }

    fun dispose() {
        cancelDownload()
    }

    private fun emitInstallPromptIfNeeded(tagName: String) {
        if (tagName in promptedTags) return
        if (mutableState.value.pendingInstallPromptTag == tagName) return
        mutableState.update { it.copy(pendingInstallPromptTag = tagName) }
    }

    private fun handleInstallResult(result: ApkInstallLaunchResult) {
        when (result) {
            ApkInstallLaunchResult.LAUNCHED -> {
                mutableState.update { current ->
                    current.copy(
                        needsInstallPermission = false,
                        errorMessage = null
                    )
                }
            }
            ApkInstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> {
                mutableState.update { current ->
                    current.copy(
                        needsInstallPermission = true,
                        errorMessage = null
                    )
                }
            }
            ApkInstallLaunchResult.FAILED -> {
                mutableState.update { current ->
                    current.copy(
                        needsInstallPermission = false,
                        errorMessage = "Unable to launch the Android installer."
                    )
                }
            }
        }
    }

    companion object {
        const val PROGRESS_THROTTLE_MS = 100L
    }
}

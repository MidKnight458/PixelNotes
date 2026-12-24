package com.midknight.pixelnotes.features.updates

import com.midknight.pixelnotes.features.updates.data.GitHubUpdateService
import com.midknight.pixelnotes.features.updates.data.UpdateHttpClient
import com.midknight.pixelnotes.features.updates.data.UpdateHttpResponse
import com.midknight.pixelnotes.features.updates.presentation.AppUpdateController
import com.midknight.pixelnotes.features.updates.presentation.AppUpdatePreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.URI
import java.time.Instant

class AppUpdateControllerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun autoDownloadEmitsSingleInstallPromptWithoutDirectInstallerLaunch() {
        val apkBytes = ByteArray(1024) { 2 }
        var installerLaunchCount = 0
        val releaseJson = latestReleaseJson(apkBytes.size.toLong())
        val prefs = InMemoryPreferencesStore(initialAutoDownload = true)
        val service = createService(
            installedVersion = "1.4.2",
            releaseJson = releaseJson,
            apkBytes = apkBytes,
            onLaunchInstaller = { installerLaunchCount += 1; true }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = AppUpdateController(
                service = service,
                preferencesStore = prefs,
                scope = scope,
                clockMs = { 1_000L }
            )

            controller.checkOnceSilently()
            val state = controller.state.value
            assertTrue(state.isReadyToInstall)
            assertEquals("v1.5.0", state.pendingInstallPromptTag)
            assertEquals(0, installerLaunchCount)

            val firstConsumed = controller.consumeInstallPrompt()
            assertEquals("v1.5.0", firstConsumed)
            assertNull(controller.state.value.pendingInstallPromptTag)

            controller.checkForUpdate(silent = true)
            assertNull(controller.state.value.pendingInstallPromptTag)
            assertNull(controller.consumeInstallPrompt())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun enablingAutoDownloadPersistsAndDownloadsExistingUpdateInBackground() {
        val apkBytes = ByteArray(512) { 4 }
        var installerLaunchCount = 0
        val prefs = InMemoryPreferencesStore(initialAutoDownload = false)
        val service = createService(
            installedVersion = "1.4.2",
            releaseJson = latestReleaseJson(apkBytes.size.toLong()),
            apkBytes = apkBytes,
            onLaunchInstaller = { installerLaunchCount += 1; true }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = AppUpdateController(
                service = service,
                preferencesStore = prefs,
                scope = scope,
                clockMs = { 1_000L }
            )

            controller.checkForUpdate(silent = false)
            assertTrue(controller.state.value.hasUpdate)
            assertFalse(controller.state.value.isReadyToInstall)

            controller.setAutoDownloadEnabled(true)
            assertTrue(prefs.stored)
            assertTrue(controller.state.value.isReadyToInstall)
            assertEquals("v1.5.0", controller.state.value.pendingInstallPromptTag)
            assertEquals(0, installerLaunchCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun upToDateCheckDeletesStaleCachedApk() {
        val apkBytes = ByteArray(512) { 1 }
        val updatesDir = File(tempFolder.root, GitHubUpdateService.UPDATES_DIR_NAME).apply { mkdirs() }
        val staleFile = File(updatesDir, "old.apk").apply { writeBytes(apkBytes) }

        val prefs = InMemoryPreferencesStore(initialAutoDownload = false)
        val service = createService(
            installedVersion = "1.5.0",
            releaseJson = latestReleaseJson(apkBytes.size.toLong()),
            apkBytes = apkBytes,
            onLaunchInstaller = { true }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = AppUpdateController(
                service = service,
                preferencesStore = prefs,
                scope = scope
            )
            controller.checkForUpdate(silent = false)

            assertTrue(controller.state.value.checkedUpToDate)
            assertNull(controller.state.value.availableUpdate)
            assertFalse(staleFile.exists())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun manualDownloadLaunchesInstallerDirectlyWhenPermissionGranted() {
        val apkBytes = ByteArray(512) { 3 }
        var installerLaunchCount = 0
        val prefs = InMemoryPreferencesStore(initialAutoDownload = false)
        val service = createService(
            installedVersion = "1.4.2",
            releaseJson = latestReleaseJson(apkBytes.size.toLong()),
            apkBytes = apkBytes,
            canRequestPackageInstalls = { true },
            onLaunchInstaller = { installerLaunchCount += 1; true }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = AppUpdateController(
                service = service,
                preferencesStore = prefs,
                scope = scope
            )
            controller.checkForUpdate(silent = false)
            controller.downloadAndInstall()

            assertTrue(controller.state.value.isReadyToInstall)
            assertEquals(1, installerLaunchCount)
            assertNull(controller.state.value.pendingInstallPromptTag)
            assertNotNull(controller.state.value.downloadedApkPath)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cancelAndContinueInBackgroundBehaveAsExpected() {
        val apkBytes = ByteArray(64 * 1024) { 6 }
        val prefs = InMemoryPreferencesStore(initialAutoDownload = false)
        val service = createService(
            installedVersion = "1.4.2",
            releaseJson = latestReleaseJson(apkBytes.size.toLong()),
            apkBytes = apkBytes,
            onLaunchInstaller = { true }
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = AppUpdateController(
                service = service,
                preferencesStore = prefs,
                scope = scope
            )
            controller.checkForUpdate(silent = false)
            controller.cancelDownload()
            assertFalse(controller.state.value.isDownloading)
            controller.dispose()
            assertFalse(controller.state.value.isDownloading)
        } finally {
            scope.cancel()
        }
    }

    private fun latestReleaseJson(size: Long): String {
        return """
            {
              "tag_name": "v1.5.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/MidKnight458/PixelNotes/releases/tag/v1.5.0",
              "body": "Initial auto-updater",
              "published_at": "2026-12-24T12:00:00Z",
              "assets": [
                {
                  "name": "PixelNotes-v1.5.0.apk",
                  "browser_download_url": "https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes-v1.5.0.apk",
                  "size": $size
                }
              ]
            }
        """.trimIndent()
    }

    private fun createService(
        installedVersion: String,
        releaseJson: String,
        apkBytes: ByteArray,
        canRequestPackageInstalls: () -> Boolean = { true },
        onLaunchInstaller: (File) -> Boolean
    ): GitHubUpdateService {
        return GitHubUpdateService(
            httpClientFactory = {
                object : UpdateHttpClient {
                    override fun get(
                        url: URI,
                        headers: Map<String, String>,
                        connectTimeoutMs: Int,
                        readTimeoutMs: Int
                    ): UpdateHttpResponse {
                        val payload = if (url.host == "api.github.com") {
                            releaseJson.toByteArray()
                        } else {
                            apkBytes
                        }
                        val stream = ByteArrayInputStream(payload)
                        return object : UpdateHttpResponse {
                            override val statusCode: Int = 200
                            override val contentLength: Long = payload.size.toLong()
                            override val headers: Map<String, List<String>> = emptyMap()
                            override val bodyStream: InputStream = stream
                            override fun close() = stream.close()
                        }
                    }

                    override fun forceClose() {}
                    override fun close() {}
                }
            },
            tempDirectoryProvider = { tempFolder.root },
            isOnline = { true },
            installedVersionReader = { installedVersion },
            canRequestPackageInstallsReader = canRequestPackageInstalls,
            openInstallUnknownAppsSettingsLauncher = { true },
            apkInstallerLauncher = onLaunchInstaller,
            externalUrlLauncher = { true },
            isAndroidOverride = true,
            nowProvider = { Instant.parse("2026-12-24T12:00:00Z") },
            dispatcher = Dispatchers.Unconfined
        )
    }

    private class InMemoryPreferencesStore(initialAutoDownload: Boolean) : AppUpdatePreferencesStore {
        var stored: Boolean = initialAutoDownload
        override fun readAutoDownloadEnabled(): Boolean = stored
        override fun writeAutoDownloadEnabled(enabled: Boolean) {
            stored = enabled
        }
    }
}

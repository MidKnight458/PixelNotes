package com.midknight.pixelnotes.features.updates

import com.midknight.pixelnotes.features.updates.data.GitHubUpdateService
import com.midknight.pixelnotes.features.updates.data.UpdateHttpClient
import com.midknight.pixelnotes.features.updates.data.UpdateHttpResponse
import com.midknight.pixelnotes.features.updates.domain.ApkInstallLaunchResult
import com.midknight.pixelnotes.features.updates.domain.AppUpdateInfo
import com.midknight.pixelnotes.features.updates.domain.AppVersion
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelToken
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelledException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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

class GitHubUpdateServiceTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun trustedUrlAllowlistEnforcesHttpsAndGitHubHosts() {
        assertTrue(GitHubUpdateService.isTrustedGitHubUrl("https://github.com/MidKnight458/PixelNotes"))
        assertTrue(GitHubUpdateService.isTrustedGitHubUrl("https://api.github.com/repos/MidKnight458/PixelNotes/releases/latest"))
        assertTrue(GitHubUpdateService.isTrustedGitHubUrl("https://objects.githubusercontent.com/assets/app.apk"))
        assertTrue(GitHubUpdateService.isTrustedGitHubUrl("https://release-assets.githubusercontent.com/file.apk"))

        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("http://github.com/MidKnight458/PixelNotes"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://user:pass@github.com/MidKnight458/PixelNotes"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://user@api.github.com/repos"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://evilgithub.com/app.apk"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://githubusercontent.com/app.apk"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://github.com.evil.example/app.apk"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("https://github.com:8443/app.apk"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl("ftp://github.com/app.apk"))
        assertFalse(GitHubUpdateService.isTrustedGitHubUrl(""))
    }

    @Test
    fun parseLatestReleaseRejectsDraftPrereleaseAndMissingApk() {
        val draftJson = """
            {"tag_name":"v1.5.0","draft":true,"prerelease":false,"assets":[{"name":"PixelNotes.apk","browser_download_url":"https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes.apk","size":100}]}
        """.trimIndent()
        val preJson = """
            {"tag_name":"v1.5.0","draft":false,"prerelease":true,"assets":[{"name":"PixelNotes.apk","browser_download_url":"https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes.apk","size":100}]}
        """.trimIndent()
        val noApkJson = """
            {"tag_name":"v1.5.0","draft":false,"prerelease":false,"assets":[{"name":"notes.txt","browser_download_url":"https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/notes.txt","size":100}]}
        """.trimIndent()
        val untrustedAssetJson = """
            {"tag_name":"v1.5.0","draft":false,"prerelease":false,"assets":[{"name":"PixelNotes.apk","browser_download_url":"https://evil.example/PixelNotes.apk","size":100}]}
        """.trimIndent()

        assertNull(GitHubUpdateService.parseLatestReleaseJson(draftJson))
        assertNull(GitHubUpdateService.parseLatestReleaseJson(preJson))
        assertNull(GitHubUpdateService.parseLatestReleaseJson(noApkJson))
        assertNull(GitHubUpdateService.parseLatestReleaseJson(untrustedAssetJson))
    }

    @Test
    fun parseLatestReleaseUsesFallbackHtmlUrlWhenUntrusted() {
        val json = """
            {
              "tag_name": "v1.5.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://evil.example/release",
              "body": "Notes here",
              "published_at": "2026-12-24T12:00:00Z",
              "assets": [
                {
                  "name": "PixelNotes-v1.5.0.apk",
                  "browser_download_url": "https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes-v1.5.0.apk",
                  "size": 1024
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubUpdateService.parseLatestReleaseJson(json)
        assertNotNull(parsed)
        assertEquals(AppVersion(1, 5, 0), parsed!!.version)
        assertEquals(
            "https://github.com/MidKnight458/PixelNotes/releases/tag/v1.5.0",
            parsed.htmlUrl.toString()
        )
        assertEquals(1024L, parsed.apkSizeBytes)
        assertEquals("Notes here", parsed.releaseNotes)
    }

    @Test
    fun redirectsAreValidatedAtEveryHop() = runBlocking {
        val untrustedRedirectClient = FakeHttpClient { url ->
            when (url.host) {
                "api.github.com" -> fakeRedirect("https://evil.example/payload.json")
                else -> fakeOk("{}".toByteArray())
            }
        }
        val service1 = createService(httpClientFactory = { untrustedRedirectClient })
        var blocked = false
        try {
            service1.fetchLatestRelease()
        } catch (_: SecurityException) {
            blocked = true
        }
        assertTrue(blocked)

        val downgradeRedirectClient = FakeHttpClient { url ->
            when (url.scheme) {
                "https" -> fakeRedirect("http://github.com/MidKnight458/PixelNotes/releases/latest")
                else -> fakeOk("{}".toByteArray())
            }
        }
        val service2 = createService(httpClientFactory = { downgradeRedirectClient })
        var downgradeBlocked = false
        try {
            service2.fetchLatestRelease()
        } catch (_: SecurityException) {
            downgradeBlocked = true
        }
        assertTrue(downgradeBlocked)

        val trustedJson = """
            {"tag_name":"v1.5.0","draft":false,"prerelease":false,"assets":[{"name":"PixelNotes-v1.5.0.apk","browser_download_url":"https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes-v1.5.0.apk","size":16}]}
        """.trimIndent()
        val validRedirectClient = FakeHttpClient { url ->
            if (url.host == "api.github.com") {
                fakeRedirect("https://objects.githubusercontent.com/releases/latest.json")
            } else {
                fakeOk(trustedJson.toByteArray())
            }
        }
        val service3 = createService(httpClientFactory = { validRedirectClient })
        val release = service3.fetchLatestRelease()
        assertNotNull(release)
        assertEquals("v1.5.0", release!!.tagName)
    }

    @Test
    fun downloadRejectsSizeMismatchAndCleansUpTempFiles() = runBlocking {
        val update = sampleUpdate(sizeBytes = 100L)
        val service = createService(
            httpClientFactory = {
                FakeHttpClient { fakeOk(ByteArray(40) { 1 }) }
            }
        )
        var failed = false
        try {
            service.downloadApk(update)
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)
        val updatesDir = File(tempFolder.root, GitHubUpdateService.UPDATES_DIR_NAME)
        assertFalse(updatesDir.exists())
    }

    @Test
    fun downloadRejectsOversizedContentLength() = runBlocking {
        val update = sampleUpdate(sizeBytes = 100L)
        val service = createService(
            httpClientFactory = {
                FakeHttpClient {
                    fakeOk(
                        bytes = ByteArray(10),
                        contentLengthOverride = GitHubUpdateService.MAX_APK_SIZE_BYTES + 1L
                    )
                }
            }
        )
        var failed = false
        try {
            service.downloadApk(update)
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)
        val updatesDir = File(tempFolder.root, GitHubUpdateService.UPDATES_DIR_NAME)
        assertFalse(updatesDir.exists())
    }

    @Test
    fun downloadCancellationLeavesNoPartOrMetadataFiles() = runBlocking {
        val payload = ByteArray(128 * 1024) { 7 }
        val update = sampleUpdate(sizeBytes = payload.size.toLong())
        val cancelToken = UpdateDownloadCancelToken()
        var closedByCancel = false
        val service = createService(
            httpClientFactory = {
                FakeHttpClient(
                    onForceClose = { closedByCancel = true },
                    handler = { fakeOk(payload) }
                )
            }
        )
        var cancelled = false
        try {
            service.downloadApk(update, cancelToken = cancelToken) { received, _ ->
                if (received > 0L) {
                    cancelToken.cancel()
                }
            }
        } catch (_: UpdateDownloadCancelledException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertTrue(closedByCancel)
        val updatesDir = File(tempFolder.root, GitHubUpdateService.UPDATES_DIR_NAME)
        assertFalse(updatesDir.exists())
    }

    @Test
    fun sanitizeFileNameStripsTraversalAndSpecialChars() {
        val sanitized = GitHubUpdateService.sanitizeApkFileName("../../evil name/app@1.5!.bin")
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))
        assertFalse(sanitized.contains(".."))
        assertTrue(sanitized.endsWith(".apk"))
        assertTrue(sanitized.length <= 80)
    }

    @Test
    fun cleanupDeletesStaleAndPreservesOnlyValidNewerApk() = runBlocking {
        val now = Instant.parse("2026-12-24T12:00:00Z")
        val payload = ByteArray(1024) { 3 }
        val update = sampleUpdate(sizeBytes = payload.size.toLong())
        val service = createService(
            installedVersion = "1.4.2",
            nowProvider = { now },
            httpClientFactory = { FakeHttpClient { fakeOk(payload) } }
        )

        val downloaded = service.downloadApk(update)
        assertTrue(downloaded.exists())

        val updatesDir = downloaded.parentFile!!
        val partFile = File(updatesDir, "old.apk.part").apply { writeBytes(ByteArray(50)) }
        val oldApk = File(updatesDir, "old_release.apk").apply { writeBytes(ByteArray(200)) }
        val tmpMeta = File(updatesDir, "update_meta.json.tmp").apply { writeText("{}") }

        val partialCleanup = service.cleanupStaleApks(AppVersion(1, 4, 2), deleteAll = false)
        assertEquals(downloaded.canonicalPath, partialCleanup.preservedApkFile?.canonicalPath)
        assertTrue(downloaded.exists())
        assertFalse(partFile.exists())
        assertFalse(oldApk.exists())
        assertFalse(tmpMeta.exists())

        val installedCleanup = service.cleanupStaleApks(AppVersion(1, 5, 0), deleteAll = false)
        assertNull(installedCleanup.preservedApkFile)
        assertFalse(downloaded.exists())
        assertFalse(updatesDir.exists())
    }

    @Test
    fun cleanupDeletesExpiredApkAfterSevenDays() = runBlocking {
        var now = Instant.parse("2026-12-01T12:00:00Z")
        val payload = ByteArray(512) { 5 }
        val update = sampleUpdate(sizeBytes = payload.size.toLong())
        val service = createService(
            installedVersion = "1.4.2",
            nowProvider = { now },
            httpClientFactory = { FakeHttpClient { fakeOk(payload) } }
        )
        val downloaded = service.downloadApk(update)
        assertTrue(downloaded.exists())

        now = Instant.parse("2026-12-10T12:00:00Z")
        val cleanup = service.cleanupStaleApks(AppVersion(1, 4, 2), deleteAll = false)
        assertNull(cleanup.preservedApkFile)
        assertFalse(downloaded.exists())
        assertFalse(downloaded.parentFile!!.exists())
    }

    @Test
    fun installApkChecksPermissionAndLaunchesInstaller() = runBlocking {
        var canInstall = false
        var launchedFile: File? = null
        val payload = ByteArray(256) { 9 }
        val update = sampleUpdate(sizeBytes = payload.size.toLong())
        val service = createService(
            canRequestPackageInstalls = { canInstall },
            apkInstallerLauncher = { file ->
                launchedFile = file
                true
            },
            httpClientFactory = { FakeHttpClient { fakeOk(payload) } }
        )

        val apk = service.downloadApk(update)
        assertEquals(ApkInstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION, service.installApk(apk))
        assertNull(launchedFile)

        canInstall = true
        assertEquals(ApkInstallLaunchResult.LAUNCHED, service.installApk(apk))
        assertEquals(apk.canonicalPath, launchedFile?.canonicalPath)
    }

    private fun sampleUpdate(sizeBytes: Long): AppUpdateInfo {
        return AppUpdateInfo(
            tagName = "v1.5.0",
            version = AppVersion(1, 5, 0),
            releaseNotes = "Auto-updater release",
            apkDownloadUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/download/v1.5.0/PixelNotes-v1.5.0.apk"),
            apkFileName = "PixelNotes-v1.5.0.apk",
            apkSizeBytes = sizeBytes,
            htmlUrl = URI("https://github.com/MidKnight458/PixelNotes/releases/tag/v1.5.0"),
            publishedAt = Instant.parse("2026-12-24T12:00:00Z")
        )
    }

    private fun createService(
        installedVersion: String = "1.4.2",
        canRequestPackageInstalls: () -> Boolean = { true },
        apkInstallerLauncher: (File) -> Boolean = { true },
        nowProvider: () -> Instant = { Instant.parse("2026-12-24T12:00:00Z") },
        httpClientFactory: () -> UpdateHttpClient
    ): GitHubUpdateService {
        return GitHubUpdateService(
            httpClientFactory = httpClientFactory,
            tempDirectoryProvider = { tempFolder.root },
            isOnline = { true },
            installedVersionReader = { installedVersion },
            canRequestPackageInstallsReader = canRequestPackageInstalls,
            openInstallUnknownAppsSettingsLauncher = { true },
            apkInstallerLauncher = apkInstallerLauncher,
            externalUrlLauncher = { true },
            isAndroidOverride = true,
            nowProvider = nowProvider,
            dispatcher = Dispatchers.Unconfined
        )
    }

    private fun fakeOk(
        bytes: ByteArray,
        contentLengthOverride: Long? = null
    ): UpdateHttpResponse {
        val stream = ByteArrayInputStream(bytes)
        return object : UpdateHttpResponse {
            override val statusCode: Int = 200
            override val contentLength: Long = contentLengthOverride ?: bytes.size.toLong()
            override val headers: Map<String, List<String>> = emptyMap()
            override val bodyStream: InputStream = stream
            override fun close() = stream.close()
        }
    }

    private fun fakeRedirect(location: String): UpdateHttpResponse {
        val stream = ByteArrayInputStream(ByteArray(0))
        return object : UpdateHttpResponse {
            override val statusCode: Int = 302
            override val contentLength: Long = 0L
            override val headers: Map<String, List<String>> = mapOf("Location" to listOf(location))
            override val bodyStream: InputStream = stream
            override fun close() = stream.close()
        }
    }

    private class FakeHttpClient(
        private val onForceClose: () -> Unit = {},
        private val handler: (URI) -> UpdateHttpResponse
    ) : UpdateHttpClient {
        override fun get(
            url: URI,
            headers: Map<String, String>,
            connectTimeoutMs: Int,
            readTimeoutMs: Int
        ): UpdateHttpResponse = handler(url)

        override fun forceClose() {
            onForceClose()
        }

        override fun close() {
            onForceClose()
        }
    }
}

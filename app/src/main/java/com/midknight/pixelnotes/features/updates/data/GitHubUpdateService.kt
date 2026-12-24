package com.midknight.pixelnotes.features.updates.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.midknight.pixelnotes.BuildConfig
import com.midknight.pixelnotes.features.updates.domain.ApkInstallLaunchResult
import com.midknight.pixelnotes.features.updates.domain.AppUpdateInfo
import com.midknight.pixelnotes.features.updates.domain.AppVersion
import com.midknight.pixelnotes.features.updates.domain.UpdateCacheCleanupResult
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelToken
import com.midknight.pixelnotes.features.updates.domain.UpdateDownloadCancelledException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant

private data class CachedUpdateMetadata(
    val tagName: String = "",
    val version: String = "",
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val downloadedAtUtc: String = ""
)

class GitHubUpdateService(
    private val httpClientFactory: () -> UpdateHttpClient = { JavaNetUpdateHttpClient() },
    private val tempDirectoryProvider: () -> File,
    private val isOnline: () -> Boolean = { true },
    private val installedVersionReader: () -> String = { FALLBACK_VERSION },
    private val canRequestPackageInstallsReader: () -> Boolean = { false },
    private val openInstallUnknownAppsSettingsLauncher: () -> Boolean = { false },
    private val apkInstallerLauncher: (File) -> Boolean = { false },
    private val externalUrlLauncher: (String) -> Boolean = { false },
    private val isAndroidOverride: Boolean? = null,
    private val latestReleaseApiUrl: URI = URI(DEFAULT_LATEST_RELEASE_API_URL),
    private val nowProvider: () -> Instant = { Instant.now() },
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val gson = Gson()

    val isAndroidPlatform: Boolean
        get() = isAndroidOverride ?: true

    fun readInstalledVersion(): AppVersion {
        val raw = try {
            installedVersionReader()
        } catch (_: Exception) {
            FALLBACK_VERSION
        }
        return AppVersion.tryParse(raw)
            ?: AppVersion.tryParse(FALLBACK_VERSION)
            ?: AppVersion(0, 0, 0)
    }

    fun canRequestPackageInstalls(): Boolean {
        if (!isAndroidPlatform) return false
        return try {
            canRequestPackageInstallsReader()
        } catch (_: Exception) {
            false
        }
    }

    fun openInstallUnknownAppsSettings(): Boolean {
        if (!isAndroidPlatform) return false
        return try {
            openInstallUnknownAppsSettingsLauncher()
        } catch (_: Exception) {
            false
        }
    }

    fun openReleaseUrl(url: URI): Boolean {
        if (!isTrustedGitHubUrl(url)) return false
        return try {
            externalUrlLauncher(url.toString())
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchLatestRelease(): AppUpdateInfo? = withContext(dispatcher) {
        if (!isAndroidPlatform) return@withContext null
        if (!isOnline()) throw IOException("No internet connection available")
        val installed = readInstalledVersion()
        val headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "User-Agent" to "$APP_NAME-App/${installed.rawNumeric}"
        )
        val client = httpClientFactory()
        try {
            client.use { activeClient ->
                getFollowingTrustedRedirects(
                    client = activeClient,
                    initialUrl = latestReleaseApiUrl,
                    headers = headers,
                    cancelToken = null
                ).use { response ->
                    if (response.statusCode == 404) return@withContext null
                    if (response.statusCode !in 200..299) {
                        throw IOException("GitHub API returned HTTP ${response.statusCode}")
                    }
                    val body = readUtf8WithLimit(response, MAX_RELEASE_JSON_BYTES)
                    parseLatestReleaseJson(body)
                }
            }
        } catch (e: UpdateDownloadCancelledException) {
            throw e
        }
    }

    suspend fun downloadApk(
        updateInfo: AppUpdateInfo,
        cancelToken: UpdateDownloadCancelToken? = null,
        onProgress: (receivedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): File = withContext(dispatcher) {
        if (!isTrustedGitHubUrl(updateInfo.apkDownloadUrl)) {
            throw SecurityException("Untrusted APK download URL")
        }
        if (updateInfo.apkSizeBytes > MAX_APK_SIZE_BYTES) {
            throw IOException("APK size exceeds 250 MB safety limit")
        }
        if (!isOnline()) throw IOException("No internet connection available")
        if (cancelToken?.isCancelled == true) {
            throw UpdateDownloadCancelledException()
        }

        val updatesDir = getUpdatesDirectory()
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            throw IOException("Unable to create update cache directory")
        }
        val safeName = sanitizeApkFileName(updateInfo.apkFileName)
        val finalFile = resolveConfinedFile(updatesDir, safeName)
        val partFile = resolveConfinedFile(updatesDir, "$safeName.part")
        val metadataFile = resolveConfinedFile(updatesDir, METADATA_FILE_NAME)
        val metadataTempFile = resolveConfinedFile(updatesDir, "$METADATA_FILE_NAME.tmp")

        deleteQuietly(partFile)
        deleteQuietly(metadataTempFile)

        val installed = readInstalledVersion()
        val headers = mapOf(
            "Accept" to "application/octet-stream",
            "User-Agent" to "$APP_NAME-App/${installed.rawNumeric}"
        )

        val client = httpClientFactory()
        val cancelListener: () -> Unit = { client.forceClose() }
        cancelToken?.addListener(cancelListener)

        var downloadSucceeded = false
        try {
            if (cancelToken?.isCancelled == true) {
                throw UpdateDownloadCancelledException()
            }
            client.use { activeClient ->
                getFollowingTrustedRedirects(
                    client = activeClient,
                    initialUrl = updateInfo.apkDownloadUrl,
                    headers = headers,
                    cancelToken = cancelToken
                ).use { response ->
                    if (response.statusCode !in 200..299) {
                        throw IOException("Download failed with HTTP ${response.statusCode}")
                    }
                    val contentLength = response.contentLength
                    if (contentLength > MAX_APK_SIZE_BYTES) {
                        throw IOException("APK content length exceeds 250 MB safety limit")
                    }
                    val expectedTotal = when {
                        contentLength > 0L -> contentLength
                        updateInfo.apkSizeBytes > 0L -> updateInfo.apkSizeBytes
                        else -> -1L
                    }

                    var receivedBytes = 0L
                    val buffer = ByteArray(DOWNLOAD_BUFFER_SIZE)
                    FileOutputStream(partFile).use { output ->
                        val input = response.bodyStream
                        while (true) {
                            if (cancelToken?.isCancelled == true) {
                                throw UpdateDownloadCancelledException()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (cancelToken?.isCancelled == true) {
                                throw UpdateDownloadCancelledException()
                            }
                            receivedBytes += read
                            if (receivedBytes > MAX_APK_SIZE_BYTES) {
                                throw IOException("Downloaded APK exceeds 250 MB safety limit")
                            }
                            output.write(buffer, 0, read)
                            onProgress(receivedBytes, expectedTotal)
                        }
                        output.flush()
                    }

                    if (cancelToken?.isCancelled == true) {
                        throw UpdateDownloadCancelledException()
                    }
                    if (receivedBytes <= 0L) {
                        throw IOException("Downloaded APK file is empty")
                    }
                    if (updateInfo.apkSizeBytes > 0L && receivedBytes != updateInfo.apkSizeBytes) {
                        throw IOException("Downloaded APK size mismatch")
                    }

                    atomicReplace(partFile, finalFile)
                    val metadata = CachedUpdateMetadata(
                        tagName = updateInfo.tagName,
                        version = updateInfo.version.rawNumeric,
                        fileName = safeName,
                        sizeBytes = receivedBytes,
                        downloadedAtUtc = nowProvider().toString()
                    )
                    writeMetadataAtomic(metadataTempFile, metadataFile, metadata)
                    deleteOtherCachedApks(updatesDir, keepFileName = safeName)
                    downloadSucceeded = true
                    finalFile
                }
            }
        } catch (e: UpdateDownloadCancelledException) {
            throw e
        } catch (e: Exception) {
            if (cancelToken?.isCancelled == true) {
                throw UpdateDownloadCancelledException()
            }
            throw e
        } finally {
            cancelToken?.removeListener(cancelListener)
            if (!downloadSucceeded) {
                deleteQuietly(partFile)
                deleteQuietly(metadataTempFile)
                if (!finalFile.exists()) {
                    deleteQuietly(metadataFile)
                }
                removeDirectoryIfEmpty(updatesDir)
            }
        }
    }

    fun findVerifiedCachedApk(
        installedVersion: AppVersion,
        expectedUpdate: AppUpdateInfo? = null
    ): File? {
        val updatesDir = getUpdatesDirectory()
        if (!updatesDir.exists() || !updatesDir.isDirectory) return null
        val metadataFile = resolveConfinedFile(updatesDir, METADATA_FILE_NAME)
        val metadata = readMetadata(metadataFile) ?: return null
        val parsedVersion = AppVersion.tryParse(metadata.version)
            ?: AppVersion.tryParse(metadata.tagName)
            ?: return null
        if (!parsedVersion.isNewerThan(installedVersion)) return null
        if (expectedUpdate != null) {
            if (metadata.tagName != expectedUpdate.tagName &&
                parsedVersion != expectedUpdate.version
            ) {
                return null
            }
        }
        val downloadedAt = parseInstantSafely(metadata.downloadedAtUtc) ?: return null
        val ageMs = nowProvider().toEpochMilli() - downloadedAt.toEpochMilli()
        if (ageMs < 0L || ageMs > MAX_CACHED_APK_AGE_MS) return null
        if (metadata.sizeBytes <= 0L || metadata.sizeBytes > MAX_APK_SIZE_BYTES) return null

        val safeName = sanitizeApkFileName(metadata.fileName)
        if (safeName != metadata.fileName) return null
        val apkFile = try {
            resolveConfinedFile(updatesDir, safeName)
        } catch (_: SecurityException) {
            return null
        }
        if (!apkFile.exists() || !apkFile.isFile) return null
        val actualSize = apkFile.length()
        if (actualSize <= 0L || actualSize != metadata.sizeBytes) return null
        if (expectedUpdate != null && expectedUpdate.apkSizeBytes > 0L && actualSize != expectedUpdate.apkSizeBytes) {
            return null
        }
        return apkFile
    }

    fun cleanupStaleApks(
        installedVersion: AppVersion,
        deleteAll: Boolean = false
    ): UpdateCacheCleanupResult {
        val updatesDir = getUpdatesDirectory()
        if (!updatesDir.exists() || !updatesDir.isDirectory) {
            return UpdateCacheCleanupResult(deletedFiles = 0, freedBytes = 0L, preservedApkFile = null)
        }
        val preservedApk = if (deleteAll) null else findVerifiedCachedApk(installedVersion)
        val keepNames = if (preservedApk != null) {
            setOf(preservedApk.name, METADATA_FILE_NAME)
        } else {
            emptySet()
        }

        var deletedFiles = 0
        var freedBytes = 0L
        val entries = updatesDir.listFiles() ?: emptyArray()
        for (entry in entries) {
            if (entry.name in keepNames) continue
            val size = calculateSize(entry)
            val deleted = if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
            if (deleted) {
                deletedFiles += 1
                freedBytes += size
            }
        }
        removeDirectoryIfEmpty(updatesDir)
        return UpdateCacheCleanupResult(
            deletedFiles = deletedFiles,
            freedBytes = freedBytes,
            preservedApkFile = preservedApk
        )
    }

    fun installApk(apkFile: File): ApkInstallLaunchResult {
        if (!isAndroidPlatform) return ApkInstallLaunchResult.FAILED
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return ApkInstallLaunchResult.FAILED
        }
        val updatesDir = getUpdatesDirectory()
        val isConfined = try {
            val canonicalDir = updatesDir.canonicalFile
            val canonicalFile = apkFile.canonicalFile
            canonicalFile.path.startsWith(canonicalDir.path + File.separator)
        } catch (_: IOException) {
            false
        }
        if (!isConfined) return ApkInstallLaunchResult.FAILED
        if (!canRequestPackageInstalls()) {
            return ApkInstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
        }
        val launched = try {
            apkInstallerLauncher(apkFile)
        } catch (_: Exception) {
            false
        }
        return if (launched) ApkInstallLaunchResult.LAUNCHED else ApkInstallLaunchResult.FAILED
    }

    private fun getFollowingTrustedRedirects(
        client: UpdateHttpClient,
        initialUrl: URI,
        headers: Map<String, String>,
        cancelToken: UpdateDownloadCancelToken?
    ): UpdateHttpResponse {
        var currentUrl = initialUrl
        var redirectsFollowed = 0
        while (true) {
            if (cancelToken?.isCancelled == true) {
                throw UpdateDownloadCancelledException()
            }
            if (!isTrustedGitHubUrl(currentUrl)) {
                throw SecurityException("Blocked redirect or request to untrusted URL")
            }
            val response = client.get(
                url = currentUrl,
                headers = headers,
                connectTimeoutMs = CONNECT_TIMEOUT_MS,
                readTimeoutMs = READ_TIMEOUT_MS
            )
            if (response.statusCode in REDIRECT_STATUS_CODES) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response missing Location header")
                }
                if (redirectsFollowed >= MAX_REDIRECTS) {
                    throw IOException("Exceeded maximum redirect limit")
                }
                val nextUrl = try {
                    currentUrl.resolve(location.trim())
                } catch (_: IllegalArgumentException) {
                    throw SecurityException("Invalid redirect URL")
                }
                if (!isTrustedGitHubUrl(nextUrl)) {
                    throw SecurityException("Blocked redirect to untrusted host")
                }
                currentUrl = nextUrl
                redirectsFollowed += 1
                continue
            }
            return response
        }
    }

    private fun readUtf8WithLimit(response: UpdateHttpResponse, maxBytes: Long): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = response.bodyStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IOException("Response body exceeds size limit")
            }
            output.write(buffer, 0, read)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    private fun getUpdatesDirectory(): File = File(tempDirectoryProvider(), UPDATES_DIR_NAME)

    private fun resolveConfinedFile(updatesDir: File, fileName: String): File {
        val canonicalDir = updatesDir.canonicalFile
        val target = File(canonicalDir, fileName).canonicalFile
        if (!target.path.startsWith(canonicalDir.path + File.separator)) {
            throw SecurityException("Path escapes update cache directory")
        }
        return target
    }

    private fun atomicReplace(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            try {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: Exception) {
                if (destination.exists()) destination.delete()
                if (!source.renameTo(destination)) {
                    throw IOException("Failed to move downloaded file atomically")
                }
            }
        }
    }

    private fun writeMetadataAtomic(tempFile: File, finalFile: File, metadata: CachedUpdateMetadata) {
        val json = gson.toJson(metadata)
        FileOutputStream(tempFile).use { output ->
            output.write(json.toByteArray(StandardCharsets.UTF_8))
            output.flush()
        }
        atomicReplace(tempFile, finalFile)
    }

    private fun readMetadata(metadataFile: File): CachedUpdateMetadata? {
        if (!metadataFile.exists() || !metadataFile.isFile) return null
        return try {
            val content = metadataFile.readText(StandardCharsets.UTF_8)
            gson.fromJson(content, CachedUpdateMetadata::class.java)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseInstantSafely(raw: String): Instant? {
        return try {
            Instant.parse(raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun deleteOtherCachedApks(updatesDir: File, keepFileName: String) {
        val entries = updatesDir.listFiles() ?: return
        for (entry in entries) {
            if (entry.name == keepFileName || entry.name == METADATA_FILE_NAME) continue
            if (entry.isFile && (entry.name.endsWith(".apk", ignoreCase = true) || entry.name.endsWith(".part", ignoreCase = true))) {
                deleteQuietly(entry)
            }
        }
    }

    private fun calculateSize(file: File): Long {
        if (file.isFile) return file.length()
        return file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun deleteQuietly(file: File) {
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    private fun removeDirectoryIfEmpty(directory: File) {
        try {
            if (directory.exists() && directory.isDirectory && directory.list().isNullOrEmpty()) {
                directory.delete()
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val REPO_OWNER = "MidKnight458"
        const val REPO_NAME = "PixelNotes"
        const val APP_NAME = "PixelNotes"
        const val FALLBACK_VERSION = BuildConfig.VERSION_NAME
        const val UPDATES_DIR_NAME = "pixelnotes_updates"
        const val METADATA_FILE_NAME = "update_meta.json"
        const val MAX_APK_SIZE_BYTES = 250L * 1024L * 1024L
        const val MAX_RELEASE_JSON_BYTES = 2L * 1024L * 1024L
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val MAX_CACHED_APK_AGE_MS = 7L * 24L * 60L * 60L * 1000L
        const val DOWNLOAD_BUFFER_SIZE = 32 * 1024
        const val DEFAULT_LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
        private val UNSAFE_FILE_CHARS_REGEX = Regex("[^A-Za-z0-9._-]")
        private const val MAX_FILE_NAME_LENGTH = 80

        fun createDefault(context: Context): GitHubUpdateService {
            val appContext = context.applicationContext
            val bridge = AndroidAppUpdatePlatformBridge(appContext, FALLBACK_VERSION)
            return GitHubUpdateService(
                httpClientFactory = { JavaNetUpdateHttpClient() },
                tempDirectoryProvider = { appContext.cacheDir },
                isOnline = { bridge.isOnline() },
                installedVersionReader = { bridge.getInstalledVersion() },
                canRequestPackageInstallsReader = { bridge.canRequestPackageInstalls() },
                openInstallUnknownAppsSettingsLauncher = { bridge.openInstallUnknownAppsSettings() },
                apkInstallerLauncher = { file -> bridge.launchApkInstaller(file) },
                externalUrlLauncher = { url -> bridge.openExternalUrl(url) }
            )
        }

        fun isTrustedGitHubUrl(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            val uri = try {
                URI(rawUrl.trim())
            } catch (_: IllegalArgumentException) {
                return false
            }
            return isTrustedGitHubUrl(uri)
        }

        fun isTrustedGitHubUrl(uri: URI?): Boolean {
            if (uri == null) return false
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "https") return false
            if (!uri.rawUserInfo.isNullOrEmpty()) return false
            val rawAuthority = uri.rawAuthority ?: return false
            if (rawAuthority.contains('@')) return false
            val port = uri.port
            if (port != -1 && port != 443) return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            if (host.isEmpty()) return false
            if (host == "github.com" || host == "api.github.com") return true
            return host.endsWith(".githubusercontent.com") &&
                host.length > ".githubusercontent.com".length &&
                !host.startsWith('.')
        }

        fun sanitizeApkFileName(rawName: String): String {
            val baseName = rawName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .trim()
            var cleaned = UNSAFE_FILE_CHARS_REGEX.replace(baseName, "_")
                .trimStart('.')
            if (cleaned.isEmpty()) {
                cleaned = "update.apk"
            }
            if (!cleaned.endsWith(".apk", ignoreCase = true)) {
                cleaned = "$cleaned.apk"
            }
            if (cleaned.length > MAX_FILE_NAME_LENGTH) {
                val suffix = ".apk"
                val stem = cleaned.substring(0, cleaned.length - suffix.length)
                cleaned = stem.take(MAX_FILE_NAME_LENGTH - suffix.length) + suffix
            }
            return cleaned
        }

        fun parseLatestReleaseJson(rawJson: String): AppUpdateInfo? {
            val root = try {
                JsonParser.parseString(rawJson).asJsonObject
            } catch (_: Exception) {
                return null
            }
            if (root.booleanOrFalse("draft") || root.booleanOrFalse("prerelease")) {
                return null
            }
            val tagName = root.stringOrNull("tag_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val version = AppVersion.tryParse(tagName) ?: return null
            val assets = root.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null

            var selectedAssetUrl: URI? = null
            var selectedAssetName: String? = null
            var selectedAssetSize = 0L

            for (element in assets) {
                if (!element.isJsonObject) continue
                val asset = element.asJsonObject
                val assetName = asset.stringOrNull("name")?.trim() ?: continue
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                val downloadUrlRaw = asset.stringOrNull("browser_download_url")?.trim() ?: continue
                val downloadUri = try {
                    URI(downloadUrlRaw)
                } catch (_: IllegalArgumentException) {
                    continue
                }
                if (!isTrustedGitHubUrl(downloadUri)) continue
                val assetSize = asset.longOrZero("size")
                if (assetSize < 0L || assetSize > MAX_APK_SIZE_BYTES) continue
                selectedAssetUrl = downloadUri
                selectedAssetName = assetName
                selectedAssetSize = assetSize
                break
            }

            if (selectedAssetUrl == null || selectedAssetName == null) return null

            val encodedTag = URLEncoder.encode(tagName, StandardCharsets.UTF_8.name())
            val fallbackHtmlUri = URI("https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$encodedTag")
            val rawHtmlUrl = root.stringOrNull("html_url")?.trim()
            val htmlUri = rawHtmlUrl?.let {
                try {
                    val candidate = URI(it)
                    if (isTrustedGitHubUrl(candidate)) candidate else fallbackHtmlUri
                } catch (_: IllegalArgumentException) {
                    fallbackHtmlUri
                }
            } ?: fallbackHtmlUri

            val releaseNotes = root.stringOrNull("body")?.trim() ?: ""
            val publishedAt = root.stringOrNull("published_at")?.trim()?.let {
                try {
                    Instant.parse(it)
                } catch (_: Exception) {
                    null
                }
            }

            return AppUpdateInfo(
                tagName = tagName,
                version = version,
                releaseNotes = releaseNotes,
                apkDownloadUrl = selectedAssetUrl,
                apkFileName = selectedAssetName,
                apkSizeBytes = selectedAssetSize,
                htmlUrl = htmlUri,
                publishedAt = publishedAt
            )
        }

        private fun JsonObject.stringOrNull(key: String): String? {
            val element = get(key) ?: return null
            return if (element.isJsonNull || !element.isJsonPrimitive) null else element.asString
        }

        private fun JsonObject.booleanOrFalse(key: String): Boolean {
            val element = get(key) ?: return false
            return if (element.isJsonNull || !element.isJsonPrimitive) false else element.asBoolean
        }

        private fun JsonObject.longOrZero(key: String): Long {
            val element = get(key) ?: return 0L
            return try {
                if (element.isJsonNull || !element.isJsonPrimitive) 0L else element.asLong
            } catch (_: Exception) {
                0L
            }
        }
    }
}

package com.midknight.pixelnotes.features.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.midknight.pixelnotes.domain.ZipSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed class DriveAssetUploadOutcome {
    data class Success(val ref: SyncAssetRef) : DriveAssetUploadOutcome()
    data class NeedsConsent(val intent: Intent) : DriveAssetUploadOutcome()
    data class RetryableError(val message: String) : DriveAssetUploadOutcome()
    data object MissingLocalFile : DriveAssetUploadOutcome()
}

class DriveAssetRepository(
    private val context: Context,
    private val onAuthRequired: (Intent) -> Unit = {},
    private val onDriveConnected: () -> Unit = {}
) {
    private val tag = "DriveAssetRepository"

    fun hasLocalAsset(fileName: String, kind: String): Boolean {
        if (fileName.isBlank()) return false
        return try {
            val targetDir = File(context.filesDir, folderForKind(kind))
            val safeName = ZipSecurity.sanitizeFileName(fileName, "asset.bin")
            val targetFile = ZipSecurity.resolveSafeZipEntry(targetDir, safeName)
            targetFile.exists() && targetFile.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    private fun buildDrive(email: String): Drive {
        val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
        credential.selectedAccount = Account(email, "com.google")
        return Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
            .setApplicationName("Pixel Notes")
            .build()
    }

    private fun folderForKind(kind: String): String = when (kind) {
        "image" -> "inserted_images"
        "audio" -> "audio_notes"
        "pdf" -> "imported_pdfs"
        "font" -> "custom_fonts"
        else -> "inserted_images"
    }

    private fun mimeTypeFor(fileName: String, kind: String): String = when {
        fileName.endsWith(".png", true) -> "image/png"
        fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
        fileName.endsWith(".m4a", true) -> "audio/mp4"
        fileName.endsWith(".pdf", true) -> "application/pdf"
        fileName.endsWith(".otf", true) -> "font/otf"
        fileName.endsWith(".ttf", true) -> "font/ttf"
        kind == "audio" -> "audio/mp4"
        kind == "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }

    suspend fun verifyHiddenStorageAccess(email: String): Boolean = withContext(Dispatchers.IO) {
        if (email.isBlank()) return@withContext false
        try {
            val drive = buildDrive(email)
            drive.files().list()
                .setSpaces("appDataFolder")
                .setPageSize(1)
                .setFields("files(id)")
                .execute()
            onDriveConnected()
            true
        } catch (e: UserRecoverableAuthIOException) {
            onAuthRequired(e.intent)
            false
        } catch (e: Exception) {
            Log.w(tag, "Drive hidden storage check failed", e)
            false
        }
    }

    suspend fun uploadAssetIfMissingWithOutcome(
        email: String,
        localFile: File,
        kind: String
    ): DriveAssetUploadOutcome = withContext(Dispatchers.IO) {
        if (email.isBlank()) return@withContext DriveAssetUploadOutcome.RetryableError("Account email is empty")
        if (!localFile.exists() || !localFile.isFile) return@withContext DriveAssetUploadOutcome.MissingLocalFile
        try {
            val sha256 = SyncPayloadCodec.computeFileSha256(localFile)
            val safeName = ZipSecurity.sanitizeFileName(localFile.name, "asset.bin")
            val driveName = "pxasset_${sha256}_$safeName"
            val mimeType = mimeTypeFor(safeName, kind)
            val drive = buildDrive(email)

            val query = "name = '$driveName' and 'appDataFolder' in parents and trashed = false"
            val existing = drive.files().list()
                .setSpaces("appDataFolder")
                .setQ(query)
                .setFields("files(id, name)")
                .setPageSize(1)
                .execute()
                .files

            if (existing.isNullOrEmpty()) {
                val metadata = com.google.api.services.drive.model.File().apply {
                    name = driveName
                    parents = listOf("appDataFolder")
                }
                val content = FileContent(mimeType, localFile)
                drive.files().create(metadata, content).setFields("id").execute()
            }
            onDriveConnected()

            DriveAssetUploadOutcome.Success(
                SyncAssetRef(
                    sha256 = sha256,
                    fileName = safeName,
                    kind = kind,
                    mimeType = mimeType,
                    sizeBytes = localFile.length()
                )
            )
        } catch (e: UserRecoverableAuthIOException) {
            onAuthRequired(e.intent)
            DriveAssetUploadOutcome.NeedsConsent(e.intent)
        } catch (e: Exception) {
            Log.w(tag, "Asset upload failed for ${localFile.name}", e)
            DriveAssetUploadOutcome.RetryableError(e.message ?: "Drive upload failed")
        }
    }

    suspend fun uploadAssetIfMissing(
        email: String,
        localFile: File,
        kind: String
    ): SyncAssetRef? = (uploadAssetIfMissingWithOutcome(email, localFile, kind) as? DriveAssetUploadOutcome.Success)?.ref

    suspend fun ensureAssetDownloaded(
        email: String,
        sha256: String,
        fileName: String,
        kind: String
    ): File? = withContext(Dispatchers.IO) {
        if (email.isBlank() || sha256.isBlank()) return@withContext null
        try {
            val safeDirName = folderForKind(kind)
            val targetDir = File(context.filesDir, safeDirName)
            if (!targetDir.exists()) targetDir.mkdirs()
            val safeName = ZipSecurity.sanitizeFileName(fileName, "asset.bin")
            val targetFile = ZipSecurity.resolveSafeZipEntry(targetDir, safeName)
            if (targetFile.exists() && targetFile.length() > 0L) {
                return@withContext targetFile
            }

            val drive = buildDrive(email)
            val exactName = "pxasset_${sha256}_$safeName"
            val query = "name = '$exactName' and 'appDataFolder' in parents and trashed = false"
            val files = drive.files().list()
                .setSpaces("appDataFolder")
                .setQ(query)
                .setFields("files(id, name)")
                .setPageSize(1)
                .execute()
                .files

            if (files.isNullOrEmpty()) {
                onDriveConnected()
                return@withContext null
            }

            val tempFile = File(context.cacheDir, "dl_${sha256.take(12)}_$safeName")
            FileOutputStream(tempFile).use { out ->
                drive.files().get(files.first().id).executeMediaAndDownloadTo(out)
            }
            onDriveConnected()
            if (tempFile.exists() && tempFile.length() > 0L) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
                targetFile
            } else {
                tempFile.delete()
                null
            }
        } catch (e: UserRecoverableAuthIOException) {
            onAuthRequired(e.intent)
            null
        } catch (e: Exception) {
            Log.w(tag, "Asset download failed for $fileName", e)
            null
        }
    }

    suspend fun purgeHiddenAssets(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (email.isBlank()) return@withContext Result.failure(IllegalArgumentException("Account email is empty"))
        try {
            val drive = buildDrive(email)
            var pageToken: String? = null
            do {
                val result = drive.files().list()
                    .setSpaces("appDataFolder")
                    .setFields("nextPageToken, files(id, name)")
                    .setPageSize(100)
                    .setPageToken(pageToken)
                    .execute()
                result.files?.forEach { file ->
                    drive.files().delete(file.id).execute()
                }
                pageToken = result.nextPageToken
            } while (!pageToken.isNullOrBlank())
            onDriveConnected()
            Result.success(Unit)
        } catch (e: UserRecoverableAuthIOException) {
            onAuthRequired(e.intent)
            Result.failure(e)
        } catch (e: Exception) {
            Log.w(tag, "Drive purge failed", e)
            Result.failure(e)
        }
    }
}

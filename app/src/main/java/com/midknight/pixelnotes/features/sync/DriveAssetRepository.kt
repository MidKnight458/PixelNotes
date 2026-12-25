package com.midknight.pixelnotes.features.sync

import android.accounts.Account
import android.content.Context
import android.util.Log
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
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

class DriveAssetRepository(private val context: Context) {
    private val tag = "DriveAssetRepository"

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

    suspend fun uploadAssetIfMissing(
        email: String,
        localFile: File,
        kind: String
    ): SyncAssetRef? = withContext(Dispatchers.IO) {
        if (email.isBlank() || !localFile.exists() || !localFile.isFile) return@withContext null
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

            SyncAssetRef(
                sha256 = sha256,
                fileName = safeName,
                kind = kind,
                mimeType = mimeType,
                sizeBytes = localFile.length()
            )
        } catch (e: Exception) {
            Log.w(tag, "Asset upload failed for ${localFile.name}", e)
            null
        }
    }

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

            if (files.isNullOrEmpty()) return@withContext null

            val tempFile = File(context.cacheDir, "dl_${sha256.take(12)}_$safeName")
            FileOutputStream(tempFile).use { out ->
                drive.files().get(files.first().id).executeMediaAndDownloadTo(out)
            }
            if (tempFile.exists() && tempFile.length() > 0L) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
                targetFile
            } else {
                tempFile.delete()
                null
            }
        } catch (e: Exception) {
            Log.w(tag, "Asset download failed for $fileName", e)
            null
        }
    }
}

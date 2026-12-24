package com.midknight.pixelnotes.domain

import android.content.Context
import android.util.Log
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.midknight.pixelnotes.data.NoteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class CloudSyncManager(private val context: Context) {

    private val tag = "CloudSyncManager"
    private val backupFileName = "PixelNotes_Backup.zip"
    private val allowedMediaDirs = setOf("audio_notes", "custom_fonts", "imported_pdfs", "inserted_images")

    suspend fun backupToDrive(accountName: String, force: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (accountName.isBlank()) {
                return@withContext Result.failure(Exception("Account email is empty. Please sign out and sign in again."))
            }

            Log.d(tag, "Starting backup for: $accountName (force=$force)")

            val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            credential.selectedAccount = android.accounts.Account(accountName, "com.google")

            val drive = Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
                .setApplicationName("Pixel Notes")
                .build()

            val snapshotFile = File(context.cacheDir, "db_snapshot.db")
            NoteDatabase.createBackupSnapshot(context, snapshotFile)

            val localTimestamp = NoteDatabase.getDatabase(context).noteDao().getLastUpdatedTimestamp() ?: 0L
            Log.d(tag, "Database snapshot created for backup. TS: $localTimestamp")

            val zipFile = createBackupZip(snapshotFile)
            Log.d(tag, "Backup ZIP created: ${zipFile.absolutePath} (${zipFile.length()} bytes)")

            val query = "name = '$backupFileName' and 'appDataFolder' in parents and trashed = false"
            val filesList = drive.files().list()
                .setSpaces("appDataFolder")
                .setQ(query)
                .setFields("files(id, name, description)")
                .execute()
            val files = filesList.files

            val content = FileContent("application/zip", zipFile)
            val fileMetadata = com.google.api.services.drive.model.File().apply {
                description = localTimestamp.toString()
            }

            if (files.isNullOrEmpty()) {
                fileMetadata.setName(backupFileName)
                fileMetadata.setParents(listOf("appDataFolder"))
                val created = drive.files().create(fileMetadata, content).setFields("id, description").execute()
                Log.d(tag, "Created initial backup. ID: ${created.id}, TS: ${created.description}")
            } else {
                val updated = drive.files().update(files[0].id, fileMetadata, content).setFields("id, description").execute()
                Log.d(tag, "Backup updated. ID: ${updated.id}, TS: ${updated.description}")
            }

            zipFile.delete()
            snapshotFile.delete()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Backup failed for $accountName", e)
            Result.failure(e)
        }
    }

    suspend fun purgeAllCloudBackups(accountName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (accountName.isBlank()) return@withContext Result.failure(Exception("Account email is empty"))

            val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            credential.selectedAccount = android.accounts.Account(accountName, "com.google")

            val drive = Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
                .setApplicationName("Pixel Notes")
                .build()

            val filesList = drive.files().list()
                .setSpaces("appDataFolder")
                .setFields("files(id, name)")
                .execute()
            val files = filesList.files

            if (!files.isNullOrEmpty()) {
                files.forEach { file ->
                    drive.files().delete(file.id).execute()
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Purge failed for $accountName", e)
            Result.failure(e)
        }
    }

    suspend fun downloadBackupToTemp(accountName: String): File? = withContext(Dispatchers.IO) {
        try {
            if (accountName.isBlank()) return@withContext null

            val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            credential.selectedAccount = android.accounts.Account(accountName, "com.google")

            val drive = Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
                .setApplicationName("Pixel Notes")
                .build()

            val query = "name = '$backupFileName' and 'appDataFolder' in parents and trashed = false"
            val filesList = drive.files().list().setSpaces("appDataFolder").setQ(query).setFields("files(id, name)").execute()
            val files = filesList.files

            if (files.isNullOrEmpty()) return@withContext null

            val tempZip = File(context.cacheDir, "merge_temp.zip")
            FileOutputStream(tempZip).use { output ->
                drive.files().get(files[0].id).executeMediaAndDownloadTo(output)
            }
            return@withContext tempZip
        } catch (e: Exception) {
            Log.e(tag, "Download for merge failed", e)
            return@withContext null
        }
    }

    suspend fun restoreFromDrive(accountName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (accountName.isBlank()) return@withContext Result.failure(Exception("Account email is empty"))

            val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            credential.selectedAccount = android.accounts.Account(accountName, "com.google")

            val drive = Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
                .setApplicationName("Pixel Notes")
                .build()

            val query = "name = '$backupFileName' and 'appDataFolder' in parents and trashed = false"
            val filesList = drive.files().list().setSpaces("appDataFolder").setQ(query).setFields("files(id, name, description)").execute()
            val files = filesList.files

            if (files.isNullOrEmpty()) {
                return@withContext Result.failure(Exception("No backup found on Google Drive"))
            }

            val tempZip = File(context.cacheDir, "restore_temp.zip")
            try {
                FileOutputStream(tempZip).use { output ->
                    drive.files().get(files[0].id).executeMediaAndDownloadTo(output)
                }
                extractBackupZip(tempZip)
            } finally {
                tempZip.delete()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Restore failed for $accountName", e)
            Result.failure(e)
        }
    }

    fun clearLocalData() {
        try {
            NoteDatabase.closeDatabase()
            val dbFile = context.getDatabasePath("pixel_notes_database")
            if (dbFile.exists()) dbFile.delete()
            File(dbFile.path + "-shm").delete()
            File(dbFile.path + "-wal").delete()

            allowedMediaDirs.forEach { dir ->
                File(context.filesDir, dir).deleteRecursively()
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to clear local data", e)
        }
    }

    internal fun createBackupZip(dbSnapshot: File? = null): File {
        val zipFile = File(context.cacheDir, "backup_upload.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.setLevel(Deflater.BEST_COMPRESSION)

            if (dbSnapshot != null && dbSnapshot.exists()) {
                addToZip(zos, dbSnapshot, "database/pixel_notes_database")
            } else {
                val dbFile = context.getDatabasePath("pixel_notes_database")
                if (dbFile.exists()) addToZip(zos, dbFile, "database/pixel_notes_database")
            }

            allowedMediaDirs.forEach { dirName ->
                val dir = File(context.filesDir, dirName)
                if (dir.exists()) {
                    dir.listFiles()?.forEach { file ->
                        if (file.isFile) addToZip(zos, file, "files/$dirName/${file.name}")
                    }
                }
            }
        }
        return zipFile
    }

    internal fun addToZip(zos: ZipOutputStream, file: File, path: String) {
        try {
            zos.putNextEntry(ZipEntry(path))
            FileInputStream(file).use { it.copyTo(zos) }
            zos.closeEntry()
        } catch (e: Exception) {
            Log.e(tag, "Failed to add $path to ZIP", e)
        }
    }

    internal fun extractBackupZip(zipFile: File) {
        ZipSecurity.validateZipArchiveEntries(zipFile) { entryName ->
            isAllowedBackupEntry(entryName)
        }

        val stageDir = File(context.cacheDir, "restore_stage_${System.nanoTime()}")
        if (!stageDir.mkdirs()) {
            throw IllegalStateException("Unable to create restore staging directory")
        }

        try {
            var remainingBytes = ZipSecurity.MAX_TOTAL_BYTES
            var entryCount = 0
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount += 1
                    if (entryCount > ZipSecurity.MAX_ENTRY_COUNT) {
                        throw SecurityException("ZIP archive exceeds maximum entry count")
                    }
                    if (!entry.isDirectory) {
                        val normalized = entry.name.replace('\\', '/')
                        if (!isAllowedBackupEntry(normalized)) {
                            throw SecurityException("Disallowed backup entry: $normalized")
                        }
                        val stagedFile = ZipSecurity.resolveSafeZipEntry(stageDir, normalized)
                        stagedFile.parentFile?.mkdirs()
                        FileOutputStream(stagedFile).use { out ->
                            val copied = ZipSecurity.copyBounded(
                                input = zis,
                                output = out,
                                maxEntryBytes = ZipSecurity.MAX_ENTRY_BYTES,
                                remainingTotalBytes = remainingBytes
                            )
                            remainingBytes -= copied
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val stagedDb = File(stageDir, "database/pixel_notes_database")
            if (!stagedDb.exists() || stagedDb.length() == 0L) {
                throw IllegalStateException("Backup archive does not contain a valid database")
            }

            clearLocalData()

            val targetDb = context.getDatabasePath("pixel_notes_database")
            targetDb.parentFile?.mkdirs()
            stagedDb.copyTo(targetDb, overwrite = true)

            allowedMediaDirs.forEach { dirName ->
                val stagedMediaDir = File(stageDir, "files/$dirName")
                if (stagedMediaDir.exists() && stagedMediaDir.isDirectory) {
                    val targetMediaDir = File(context.filesDir, dirName)
                    targetMediaDir.mkdirs()
                    stagedMediaDir.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            val safeName = ZipSecurity.sanitizeFileName(file.name, "file")
                            val destFile = ZipSecurity.resolveSafeZipEntry(targetMediaDir, safeName)
                            file.copyTo(destFile, overwrite = true)
                        }
                    }
                }
            }
        } finally {
            stageDir.deleteRecursively()
        }
    }

    internal fun isAllowedBackupEntry(normalizedEntryName: String): Boolean {
        if (normalizedEntryName == "database/pixel_notes_database") return true
        val parts = normalizedEntryName.split('/')
        if (parts.size == 3 && parts[0] == "files" && parts[1] in allowedMediaDirs) {
            return parts[2].isNotBlank() && parts[2] != "." && parts[2] != ".."
        }
        return false
    }
}

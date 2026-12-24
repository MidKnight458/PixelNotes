package com.midknight.pixelnotes.domain

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.midknight.pixelnotes.data.NoteWithPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class SingleNotePackage(private val context: Context) {
    private val tag = "SingleNotePackage"
    private val gson = Gson()
    private val maxNoteJsonBytes = 50L * 1024L * 1024L

    suspend fun exportNote(noteWP: NoteWithPages): File? = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "pxnotes")
            exportDir.mkdirs()
            val safeStem = ZipSecurity.sanitizeFileName(noteWP.note.title, "note")
                .removeSuffix(".pxnote")
                .ifBlank { "note" }
            val tempZip = ZipSecurity.resolveSafeZipEntry(exportDir, "$safeStem.pxnote")
            if (tempZip.exists()) tempZip.delete()

            ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                val json = gson.toJson(noteWP)
                zos.putNextEntry(ZipEntry("note_data.json"))
                zos.write(json.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()

                val mediaFiles = mutableSetOf<String>()
                noteWP.pages.forEach { page ->
                    page.backgroundUri?.let { uri ->
                        if (uri.contains("imported_pdfs/")) {
                            mediaFiles.add(uri.split("?pdfPage=")[0])
                        }
                    }
                    page.imageData.forEach { img ->
                        val path = if (img.uri.startsWith("internal://")) {
                            val safeImgName = ZipSecurity.sanitizeFileName(
                                img.uri.removePrefix("internal://"),
                                "image.jpg"
                            )
                            File(context.filesDir, "inserted_images/$safeImgName").absolutePath
                        } else {
                            img.uri
                        }
                        if (path.contains("inserted_images/") || path.contains("files/")) {
                            mediaFiles.add(path)
                        }
                    }
                    page.audioData.forEach { audio ->
                        mediaFiles.add(audio.uri)
                    }
                }

                val writtenNames = mutableSetOf<String>()
                mediaFiles.forEach { filePath ->
                    val file = File(filePath)
                    if (file.exists() && file.isFile) {
                        val safeName = ZipSecurity.sanitizeFileName(file.name, "media.bin")
                        if (writtenNames.add(safeName)) {
                            zos.putNextEntry(ZipEntry("media/$safeName"))
                            FileInputStream(file).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
            }
            return@withContext tempZip
        } catch (e: Exception) {
            Log.e(tag, "Export failed", e)
            return@withContext null
        }
    }

    suspend fun importNote(zipFile: File): NoteWithPages? = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "import_temp_${System.nanoTime()}")
        try {
            if (!tempDir.mkdirs()) return@withContext null

            var noteDataJson: String? = null
            var remainingBytes = ZipSecurity.MAX_TOTAL_BYTES
            var entryCount = 0

            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount += 1
                    if (entryCount > ZipSecurity.MAX_ENTRY_COUNT) {
                        throw SecurityException("Package exceeds maximum entry count")
                    }
                    if (!entry.isDirectory) {
                        val normalized = entry.name.replace('\\', '/')
                        val destFile = ZipSecurity.resolveSafeZipEntry(tempDir, normalized)
                        when {
                            normalized == "note_data.json" -> {
                                val output = ByteArrayOutputStream()
                                val copied = ZipSecurity.copyBounded(
                                    input = zis,
                                    output = output,
                                    maxEntryBytes = maxNoteJsonBytes,
                                    remainingTotalBytes = remainingBytes
                                )
                                remainingBytes -= copied
                                noteDataJson = output.toString(StandardCharsets.UTF_8.name())
                            }
                            isAllowedMediaEntry(normalized) -> {
                                destFile.parentFile?.mkdirs()
                                FileOutputStream(destFile).use { out ->
                                    val copied = ZipSecurity.copyBounded(
                                        input = zis,
                                        output = out,
                                        maxEntryBytes = ZipSecurity.MAX_ENTRY_BYTES,
                                        remainingTotalBytes = remainingBytes
                                    )
                                    remainingBytes -= copied
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val jsonPayload = noteDataJson ?: return@withContext null
            val importedWP = gson.fromJson(jsonPayload, NoteWithPages::class.java) ?: return@withContext null
            val timestamp = System.currentTimeMillis()
            val mediaDir = File(tempDir, "media")

            val baseNote = importedWP.note.copy(
                id = 0,
                updatedAt = timestamp
            )

            val updatedPages = importedWP.pages.map { page ->
                val newImages = page.imageData.map { img ->
                    val rawName = if (img.uri.startsWith("internal://")) {
                        img.uri.removePrefix("internal://")
                    } else {
                        File(img.uri).name
                    }
                    val safeName = ZipSecurity.sanitizeFileName(rawName, "image.jpg")
                    val srcMedia = ZipSecurity.resolveSafeZipEntry(mediaDir, safeName)
                    if (srcMedia.exists() && srcMedia.isFile) {
                        val destDir = File(context.filesDir, "inserted_images").apply { mkdirs() }
                        val destMedia = ZipSecurity.resolveSafeZipEntry(destDir, safeName)
                        srcMedia.copyTo(destMedia, overwrite = true)
                        img.copy(uri = "internal://$safeName")
                    } else {
                        img
                    }
                }

                val newAudio = page.audioData.map { audio ->
                    val safeName = ZipSecurity.sanitizeFileName(File(audio.uri).name, "audio.m4a")
                    val srcMedia = ZipSecurity.resolveSafeZipEntry(mediaDir, safeName)
                    if (srcMedia.exists() && srcMedia.isFile) {
                        val destDir = File(context.filesDir, "audio_notes").apply { mkdirs() }
                        val destMedia = ZipSecurity.resolveSafeZipEntry(destDir, safeName)
                        srcMedia.copyTo(destMedia, overwrite = true)
                        audio.copy(uri = destMedia.absolutePath)
                    } else {
                        audio
                    }
                }

                var newBg = page.backgroundUri
                page.backgroundUri?.let { uri ->
                    if (uri.contains("imported_pdfs/")) {
                        val rawFileName = File(uri.split("?pdfPage=")[0]).name
                        val safeName = ZipSecurity.sanitizeFileName(rawFileName, "document.pdf")
                        val suffix = if (uri.contains("?pdfPage=")) {
                            "?pdfPage=" + uri.split("?pdfPage=")[1]
                        } else {
                            ""
                        }
                        val srcMedia = ZipSecurity.resolveSafeZipEntry(mediaDir, safeName)
                        if (srcMedia.exists() && srcMedia.isFile) {
                            val destDir = File(context.filesDir, "imported_pdfs").apply { mkdirs() }
                            val destMedia = ZipSecurity.resolveSafeZipEntry(destDir, safeName)
                            srcMedia.copyTo(destMedia, overwrite = true)
                            newBg = destMedia.absolutePath + suffix
                        }
                    }
                }

                page.copy(
                    pageId = 0,
                    noteId = 0,
                    imageData = newImages,
                    audioData = newAudio,
                    backgroundUri = newBg
                )
            }

            return@withContext NoteWithPages(baseNote, updatedPages)
        } catch (e: SecurityException) {
            Log.e(tag, "Import rejected due to security violation", e)
            return@withContext null
        } catch (e: Exception) {
            Log.e(tag, "Import failed", e)
            return@withContext null
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun isAllowedMediaEntry(normalizedEntryName: String): Boolean {
        val parts = normalizedEntryName.split('/')
        return parts.size == 2 &&
            parts[0] == "media" &&
            parts[1].isNotBlank() &&
            parts[1] != "." &&
            parts[1] != ".."
    }
}

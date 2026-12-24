package com.midknight.pixelnotes.domain

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipInputStream

object ZipSecurity {
    const val MAX_ENTRY_BYTES: Long = 250L * 1024L * 1024L
    const val MAX_TOTAL_BYTES: Long = 1024L * 1024L * 1024L
    const val MAX_ENTRY_COUNT: Int = 10_000
    private const val COPY_BUFFER_SIZE: Int = 16 * 1024
    private const val MAX_FILE_NAME_LENGTH: Int = 100

    private val DRIVE_PREFIX_REGEX = Regex("^[A-Za-z]:")
    private val UNSAFE_FILE_CHARS_REGEX = Regex("[^A-Za-z0-9._-]")

    fun resolveSafeZipEntry(targetDir: File, entryName: String): File {
        if (entryName.isBlank()) {
            throw SecurityException("ZIP entry name is blank")
        }
        if (entryName.contains('\u0000')) {
            throw SecurityException("ZIP entry contains null byte")
        }
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith('/')) {
            throw SecurityException("ZIP entry uses absolute path")
        }
        if (DRIVE_PREFIX_REGEX.containsMatchIn(normalized)) {
            throw SecurityException("ZIP entry uses drive letter prefix")
        }
        val segments = normalized.split('/')
        if (segments.any { it == ".." }) {
            throw SecurityException("ZIP entry escapes target directory")
        }
        val canonicalDir = targetDir.canonicalFile
        val canonicalTarget = File(canonicalDir, normalized).canonicalFile
        val dirPrefix = if (canonicalDir.path.endsWith(File.separator)) {
            canonicalDir.path
        } else {
            canonicalDir.path + File.separator
        }
        if (!canonicalTarget.path.startsWith(dirPrefix)) {
            throw SecurityException("ZIP entry escapes canonical target directory")
        }
        return canonicalTarget
    }

    fun sanitizeFileName(rawName: String, fallback: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        val cleaned = UNSAFE_FILE_CHARS_REGEX.replace(base, "_")
            .trimStart('.')
            .trimEnd('.')
        val resolved = if (cleaned.isEmpty()) fallback else cleaned
        return if (resolved.length > MAX_FILE_NAME_LENGTH) {
            val dotIndex = resolved.lastIndexOf('.')
            if (dotIndex > 0 && resolved.length - dotIndex <= 12) {
                val extension = resolved.substring(dotIndex)
                resolved.substring(0, MAX_FILE_NAME_LENGTH - extension.length) + extension
            } else {
                resolved.take(MAX_FILE_NAME_LENGTH)
            }
        } else {
            resolved
        }
    }

    fun copyBounded(
        input: InputStream,
        output: OutputStream,
        maxEntryBytes: Long = MAX_ENTRY_BYTES,
        remainingTotalBytes: Long = MAX_TOTAL_BYTES
    ): Long {
        if (maxEntryBytes < 0L || remainingTotalBytes < 0L) {
            throw SecurityException("ZIP extraction byte limit exceeded")
        }
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        var written = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            written += read
            if (written > maxEntryBytes || written > remainingTotalBytes) {
                throw SecurityException("ZIP entry exceeds allowed extraction size")
            }
            output.write(buffer, 0, read)
        }
        return written
    }

    fun validateZipArchiveEntries(
        zipFile: File,
        entryValidator: (String) -> Boolean
    ) {
        var count = 0
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                count += 1
                if (count > MAX_ENTRY_COUNT) {
                    throw SecurityException("ZIP archive exceeds maximum entry count")
                }
                val name = entry.name
                if (name.isBlank() || name.contains('\u0000')) {
                    throw SecurityException("ZIP archive contains invalid entry name")
                }
                val normalized = name.replace('\\', '/')
                if (normalized.startsWith('/') || DRIVE_PREFIX_REGEX.containsMatchIn(normalized)) {
                    throw SecurityException("ZIP archive contains absolute path entry")
                }
                if (normalized.split('/').any { it == ".." }) {
                    throw SecurityException("ZIP archive contains traversal entry")
                }
                if (!entry.isDirectory && !entryValidator(normalized)) {
                    throw SecurityException("ZIP archive contains disallowed entry: $normalized")
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}

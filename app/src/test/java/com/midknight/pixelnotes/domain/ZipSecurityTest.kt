package com.midknight.pixelnotes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class ZipSecurityTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolveSafeZipEntryAcceptsValidRelativePaths() {
        val target = tempFolder.newFolder("extract")
        val resolved = ZipSecurity.resolveSafeZipEntry(target, "files/inserted_images/photo.jpg")
        assertTrue(resolved.canonicalPath.startsWith(target.canonicalPath + File.separator))
        assertEquals("photo.jpg", resolved.name)
    }

    @Test
    fun resolveSafeZipEntryBlocksTraversalAndAbsolutePaths() {
        val target = tempFolder.newFolder("extract")
        val maliciousPaths = listOf(
            "",
            "../evil.txt",
            "files/../../evil.txt",
            "files\\..\\..\\evil.txt",
            "/etc/passwd",
            "\\windows\\system32\\cmd.exe",
            "C:/evil.txt",
            "safe/null\u0000byte.txt"
        )
        maliciousPaths.forEach { entry ->
            var threw = false
            try {
                ZipSecurity.resolveSafeZipEntry(target, entry)
            } catch (_: SecurityException) {
                threw = true
            }
            assertTrue("Expected SecurityException for $entry", threw)
        }
    }

    @Test
    fun sanitizeFileNameStripsTraversalAndSpecialChars() {
        assertEquals("my_note_1.pxnote", ZipSecurity.sanitizeFileName("../../my note?1.pxnote", "note"))
        assertEquals("fallback", ZipSecurity.sanitizeFileName("...///\\\\...", "fallback"))
        val longName = "a".repeat(150) + ".pdf"
        val sanitized = ZipSecurity.sanitizeFileName(longName, "doc.pdf")
        assertTrue(sanitized.length <= 100)
        assertTrue(sanitized.endsWith(".pdf"))
    }

    @Test
    fun copyBoundedEnforcesEntryAndTotalLimits() {
        val data = ByteArray(1024) { 7 }
        val out = ByteArrayOutputStream()
        val copied = ZipSecurity.copyBounded(
            input = ByteArrayInputStream(data),
            output = out,
            maxEntryBytes = 2048L,
            remainingTotalBytes = 2048L
        )
        assertEquals(1024L, copied)

        var entryExceeded = false
        try {
            ZipSecurity.copyBounded(
                input = ByteArrayInputStream(data),
                output = ByteArrayOutputStream(),
                maxEntryBytes = 512L,
                remainingTotalBytes = 2048L
            )
        } catch (_: SecurityException) {
            entryExceeded = true
        }
        assertTrue(entryExceeded)

        var totalExceeded = false
        try {
            ZipSecurity.copyBounded(
                input = ByteArrayInputStream(data),
                output = ByteArrayOutputStream(),
                maxEntryBytes = 2048L,
                remainingTotalBytes = 512L
            )
        } catch (_: SecurityException) {
            totalExceeded = true
        }
        assertTrue(totalExceeded)
    }
}

package com.midknight.pixelnotes.domain

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SingleNotePackageTest {
    @Test
    fun exportAndImportRoundTripPreservesNoteDataAndMedia(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imagesDir = File(context.filesDir, "inserted_images").apply { mkdirs() }
        val imageFile = File(imagesDir, "sample_img.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val original = NoteWithPages(
            note = Note(id = 42, title = "../Dangerous/Note Title", content = "", date = "Dec 24"),
            pages = listOf(
                PageEntity(
                    pageId = 7,
                    noteId = 42,
                    pageNumber = 0,
                    drawingData = listOf(
                        StrokeData(
                            points = listOf(PointData(10f, 10f, 0.8f), PointData(50f, 60f, 0.6f)),
                            colorArgb = -16777216,
                            strokeWidth = 6f
                        )
                    ),
                    textData = listOf(
                        TextData(x = 20f, y = 30f, text = "Hello", colorArgb = -16777216, fontSize = 32f, fontName = "Default")
                    ),
                    imageData = listOf(
                        ImageData(x = 5f, y = 5f, width = 100f, height = 100f, uri = "internal://sample_img.jpg")
                    )
                )
            )
        )

        val packager = SingleNotePackage(context)
        val exported = packager.exportNote(original)
        assertNotNull(exported)
        assertTrue(exported!!.exists())
        assertTrue(exported.canonicalPath.startsWith(File(context.cacheDir, "pxnotes").canonicalPath + File.separator))

        imageFile.delete()
        assertFalse(imageFile.exists())

        val imported = packager.importNote(exported)
        assertNotNull(imported)
        assertEquals(0, imported!!.note.id)
        assertEquals(1, imported.pages.size)
        assertEquals(1, imported.pages[0].drawingData.size)
        assertEquals("Hello", imported.pages[0].textData[0].text)
        assertTrue(File(context.filesDir, "inserted_images/sample_img.jpg").exists())
        exported.delete()
    }

    @Test
    fun importRejectsZipSlipArchive(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val maliciousZip = File(context.cacheDir, "evil.pxnote")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }

        val result = SingleNotePackage(context).importNote(maliciousZip)
        assertNull(result)
        assertFalse(File(context.cacheDir.parentFile, "escaped.txt").exists())
        maliciousZip.delete()
    }
}

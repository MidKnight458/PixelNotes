package com.midknight.pixelnotes.domain

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
class CloudSyncManagerTest {
    @Test
    fun maliciousBackupDoesNotWipeExistingLocalData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("pixel_notes_database")
        dbFile.parentFile?.mkdirs()
        dbFile.writeText("important_existing_db")

        val imagesDir = File(context.filesDir, "inserted_images").apply { mkdirs() }
        val existingImage = File(imagesDir, "keep.jpg").apply { writeText("keep_me") }

        val evilZip = File(context.cacheDir, "evil_backup.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("database/pixel_notes_database"))
            zos.write("new_db".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("files/inserted_images/../../../evil.sh"))
            zos.write("boom".toByteArray())
            zos.closeEntry()
        }

        val manager = CloudSyncManager(context)
        var rejected = false
        try {
            manager.extractBackupZip(evilZip)
        } catch (_: SecurityException) {
            rejected = true
        }

        assertTrue(rejected)
        assertEquals("important_existing_db", dbFile.readText())
        assertEquals("keep_me", existingImage.readText())
        evilZip.delete()
    }

    @Test
    fun validBackupRoundTripRestoresDatabaseAndMedia() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("pixel_notes_database")
        dbFile.parentFile?.mkdirs()
        dbFile.writeText("db_payload_v1")

        val imagesDir = File(context.filesDir, "inserted_images").apply { mkdirs() }
        val imgFile = File(imagesDir, "photo.jpg").apply { writeText("img_payload_v1") }

        val manager = CloudSyncManager(context)
        val backupZip = manager.createBackupZip()
        assertTrue(backupZip.exists())

        dbFile.writeText("corrupted")
        imgFile.delete()

        manager.extractBackupZip(backupZip)
        assertEquals("db_payload_v1", dbFile.readText())
        assertEquals("img_payload_v1", File(imagesDir, "photo.jpg").readText())
        backupZip.delete()
    }
}

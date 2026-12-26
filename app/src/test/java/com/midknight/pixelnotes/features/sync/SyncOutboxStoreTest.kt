package com.midknight.pixelnotes.features.sync

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SyncOutboxStoreTest {
    private lateinit var tempDir: File
    private lateinit var store: SyncOutboxStore

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("pixel_notes_outbox_test").toFile()
        store = SyncOutboxStore(tempDir)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun enqueueCoalescesMultipleNoteUpsertsIntoSingleLatestEntry() {
        store.enqueue(SyncOutboxOpType.NOTE_UPSERT, "note-1", nowMs = 100L)
        store.enqueue(SyncOutboxOpType.NOTE_UPSERT, "note-1", nowMs = 250L)

        val entries = store.getAll()
        assertEquals(1, entries.size)
        assertEquals(SyncOutboxOpType.NOTE_UPSERT, entries.first().type)
        assertEquals("note-1", entries.first().entityKey)
        assertEquals(250L, entries.first().enqueuedAtMs)
    }

    @Test
    fun deleteReplacesPendingUpsertAndViceVersaAcrossDomains() {
        store.enqueue(SyncOutboxOpType.NOTE_UPSERT, "note-1", nowMs = 100L)
        store.enqueue(SyncOutboxOpType.NOTE_DELETE, "note-1", nowMs = 200L)
        store.enqueue(SyncOutboxOpType.FOLDER_UPSERT, "Work", nowMs = 150L)
        store.enqueue(SyncOutboxOpType.FOLDER_DELETE, "Work", nowMs = 210L)
        store.enqueue(SyncOutboxOpType.FONT_DELETE, "Inter", nowMs = 180L)
        store.enqueue(SyncOutboxOpType.FONT_UPSERT, "Inter", nowMs = 220L)

        val entries = store.getAll()
        assertEquals(3, entries.size)
        assertEquals(SyncOutboxOpType.NOTE_DELETE, entries[0].type)
        assertEquals(SyncOutboxOpType.FOLDER_DELETE, entries[1].type)
        assertEquals(SyncOutboxOpType.FONT_UPSERT, entries[2].type)
    }

    @Test
    fun markCompletedIfUnchangedKeepsNewerEditAndRemovesMatchingEdit() {
        store.enqueue(SyncOutboxOpType.NOTE_UPSERT, "note-42", nowMs = 500L)

        assertFalse(store.markCompletedIfUnchanged(SyncOutboxOpType.NOTE_UPSERT, "note-42", expectedEnqueuedAtMs = 400L))
        assertEquals(1, store.count())

        assertTrue(store.markCompletedIfUnchanged(SyncOutboxOpType.NOTE_UPSERT, "note-42", expectedEnqueuedAtMs = 500L))
        assertEquals(0, store.count())
    }

    @Test
    fun recordFailurePersistsAttemptCountAndErrorAcrossInstances() {
        store.enqueue(SyncOutboxOpType.NOTE_UPSERT, "note-99", nowMs = 1000L)
        store.recordFailure(SyncOutboxOpType.NOTE_UPSERT, "note-99", "Network unreachable")
        store.recordFailure(SyncOutboxOpType.NOTE_UPSERT, "note-99", "Timeout")

        val reloaded = SyncOutboxStore(tempDir)
        val entries = reloaded.getAll()
        assertEquals(1, entries.size)
        assertEquals(2, entries.first().attemptCount)
        assertEquals("Timeout", entries.first().lastError)
    }

    @Test
    fun corruptJsonRecoversToEmptyAndClearRemovesQueueFile() {
        File(tempDir, "pending_ops.json").writeText("{not-valid-json")

        assertTrue(store.getAll().isEmpty())
        assertEquals(0, store.count())

        store.enqueue(SyncOutboxOpType.FOLDER_UPSERT, "School", nowMs = 123L)
        assertEquals(1, store.count())
        store.clear()
        assertEquals(0, store.count())
        assertFalse(File(tempDir, "pending_ops.json").exists())
    }
}

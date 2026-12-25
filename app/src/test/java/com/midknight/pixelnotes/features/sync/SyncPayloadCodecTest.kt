package com.midknight.pixelnotes.features.sync

import com.midknight.pixelnotes.domain.PointData
import com.midknight.pixelnotes.domain.StrokeData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SyncPayloadCodecTest {

    @Test
    fun chunkAndMergeStrokesPreservesOrderAndRespectsSizeLimit() {
        val strokes = (0 until 60).map { idx ->
            StrokeData(
                id = "stroke_$idx",
                points = (0 until 20).map { p -> PointData(p * 3f + idx, p * 2f, 0.7f) },
                colorArgb = 0xFF1A73E8.toInt(),
                strokeWidth = 8f
            )
        }

        val chunks = SyncPayloadCodec.chunkStrokes(strokes, maxChunkChars = 4_000)
        assertTrue(chunks.size > 1)
        chunks.forEach { chunk ->
            assertTrue(chunk.length <= 4_500)
        }

        val restored = SyncPayloadCodec.mergeStrokeChunks(chunks)
        assertEquals(strokes.size, restored.size)
        assertEquals(strokes.first().id, restored.first().id)
        assertEquals(strokes.last().id, restored.last().id)
    }

    @Test
    fun shouldApplyRemoteNoteEnforcesLastWriteWinsAndIgnoresSelfEcho() {
        assertFalse(
            SyncPayloadCodec.shouldApplyRemoteNote(
                localUpdatedAt = 100L,
                remoteUpdatedAt = 500L,
                remoteDeviceId = "device-a",
                localDeviceId = "device-a"
            )
        )
        assertTrue(
            SyncPayloadCodec.shouldApplyRemoteNote(
                localUpdatedAt = 100L,
                remoteUpdatedAt = 200L,
                remoteDeviceId = "device-b",
                localDeviceId = "device-a"
            )
        )
        assertFalse(
            SyncPayloadCodec.shouldApplyRemoteNote(
                localUpdatedAt = 300L,
                remoteUpdatedAt = 200L,
                remoteDeviceId = "device-b",
                localDeviceId = "device-a"
            )
        )
    }

    @Test
    fun computeFolderDocIdIsDeterministicAndSlashFree() {
        val path = "University/Math/Calculus II"
        val id1 = SyncPayloadCodec.computeFolderDocId(path)
        val id2 = SyncPayloadCodec.computeFolderDocId(path)
        val other = SyncPayloadCodec.computeFolderDocId("University/Physics")

        assertEquals(id1, id2)
        assertFalse(id1.contains('/'))
        assertTrue(id1.length == 32)
        assertFalse(id1 == other)
    }

    @Test
    fun computeFileSha256ReturnsConsistentHexDigest() {
        val temp = File.createTempFile("sha_test", ".bin")
        try {
            temp.writeText("pixel-notes-sync-test")
            val hash1 = SyncPayloadCodec.computeFileSha256(temp)
            val hash2 = SyncPayloadCodec.computeFileSha256(temp)
            assertEquals(hash1, hash2)
            assertEquals(64, hash1.length)
        } finally {
            temp.delete()
        }
    }
}

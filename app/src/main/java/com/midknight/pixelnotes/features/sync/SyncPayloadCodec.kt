package com.midknight.pixelnotes.features.sync

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.midknight.pixelnotes.domain.StrokeData
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object SyncPayloadCodec {
    const val DEFAULT_MAX_CHUNK_CHARS = 280_000
    private val gson = Gson()
    private val strokeListType = object : TypeToken<List<StrokeData>>() {}.type

    fun chunkStrokes(
        strokes: List<StrokeData>,
        maxChunkChars: Int = DEFAULT_MAX_CHUNK_CHARS
    ): List<String> {
        if (strokes.isEmpty()) return emptyList()
        val limit = maxChunkChars.coerceAtLeast(1_024)
        val chunks = mutableListOf<String>()
        val current = mutableListOf<StrokeData>()
        var currentChars = 2

        for (stroke in strokes) {
            val encoded = gson.toJson(stroke)
            val addition = encoded.length + if (current.isEmpty()) 0 else 1
            if (current.isNotEmpty() && currentChars + addition > limit) {
                chunks.add(gson.toJson(current))
                current.clear()
                currentChars = 2
            }
            current.add(stroke)
            currentChars += encoded.length + 1
        }
        if (current.isNotEmpty()) {
            chunks.add(gson.toJson(current))
        }
        return chunks
    }

    fun mergeStrokeChunks(chunks: List<String>): List<StrokeData> {
        if (chunks.isEmpty()) return emptyList()
        val result = mutableListOf<StrokeData>()
        for (chunk in chunks) {
            if (chunk.isBlank()) continue
            val parsed: List<StrokeData> = gson.fromJson(chunk, strokeListType) ?: emptyList()
            result.addAll(parsed)
        }
        return result
    }

    fun shouldApplyRemoteNote(
        localUpdatedAt: Long,
        remoteUpdatedAt: Long,
        remoteDeviceId: String?,
        localDeviceId: String
    ): Boolean {
        if (remoteDeviceId != null && remoteDeviceId == localDeviceId) {
            return false
        }
        return remoteUpdatedAt > localUpdatedAt
    }

    fun computeFolderDocId(path: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(path.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

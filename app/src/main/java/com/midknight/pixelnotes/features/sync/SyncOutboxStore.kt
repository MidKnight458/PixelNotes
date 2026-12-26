package com.midknight.pixelnotes.features.sync

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

enum class SyncOutboxOpType {
    NOTE_UPSERT,
    NOTE_DELETE,
    FOLDER_UPSERT,
    FOLDER_DELETE,
    FONT_UPSERT,
    FONT_DELETE
}

data class SyncOutboxEntry(
    val type: SyncOutboxOpType,
    val entityKey: String,
    val enqueuedAtMs: Long = System.currentTimeMillis(),
    val attemptCount: Int = 0,
    val lastError: String? = null
)

class SyncOutboxStore(private val outboxDir: File) {
    constructor(context: Context) : this(File(context.filesDir, "sync_outbox"))

    private val queueFile: File
        get() = File(outboxDir, "pending_ops.json")

    private val tempFile: File
        get() = File(outboxDir, "pending_ops.json.tmp")

    private val lock: ReentrantLock
        get() = lockFor(outboxDir)

    fun enqueue(
        type: SyncOutboxOpType,
        entityKey: String,
        nowMs: Long = System.currentTimeMillis()
    ): SyncOutboxEntry {
        val entry = SyncOutboxEntry(
            type = type,
            entityKey = entityKey,
            enqueuedAtMs = nowMs,
            attemptCount = 0,
            lastError = null
        )
        lock.withLock {
            val entries = readUnsafe().toMutableList()
            val targetDomain = domainKey(type, entityKey)
            entries.removeAll { domainKey(it.type, it.entityKey) == targetDomain }
            entries.add(entry)
            writeUnsafe(entries)
        }
        emitChanged()
        return entry
    }

    fun markCompletedIfUnchanged(
        type: SyncOutboxOpType,
        entityKey: String,
        expectedEnqueuedAtMs: Long
    ): Boolean {
        val removed = lock.withLock {
            val entries = readUnsafe().toMutableList()
            val idx = entries.indexOfFirst {
                it.type == type &&
                    it.entityKey == entityKey &&
                    it.enqueuedAtMs <= expectedEnqueuedAtMs
            }
            if (idx >= 0) {
                entries.removeAt(idx)
                writeUnsafe(entries)
                true
            } else {
                false
            }
        }
        if (removed) emitChanged()
        return removed
    }

    fun remove(type: SyncOutboxOpType, entityKey: String): Boolean {
        val removed = lock.withLock {
            val entries = readUnsafe().toMutableList()
            val changed = entries.removeAll { it.type == type && it.entityKey == entityKey }
            if (changed) writeUnsafe(entries)
            changed
        }
        if (removed) emitChanged()
        return removed
    }

    fun recordFailure(type: SyncOutboxOpType, entityKey: String, error: String?) {
        val updated = lock.withLock {
            val entries = readUnsafe().toMutableList()
            val idx = entries.indexOfFirst { it.type == type && it.entityKey == entityKey }
            if (idx >= 0) {
                val current = entries[idx]
                entries[idx] = current.copy(
                    attemptCount = current.attemptCount + 1,
                    lastError = error?.take(300)
                )
                writeUnsafe(entries)
                true
            } else {
                false
            }
        }
        if (updated) emitChanged()
    }

    fun getAll(): List<SyncOutboxEntry> = lock.withLock {
        readUnsafe().sortedBy { it.enqueuedAtMs }
    }

    fun count(): Int = lock.withLock {
        readUnsafe().size
    }

    fun clear() {
        lock.withLock {
            if (queueFile.exists()) queueFile.delete()
            if (tempFile.exists()) tempFile.delete()
        }
        emitChanged()
    }

    private fun readUnsafe(): List<SyncOutboxEntry> {
        val file = queueFile
        if (!file.exists() || !file.isFile) return emptyList()
        return try {
            val json = file.readText()
            if (json.isBlank()) return emptyList()
            gson.fromJson<List<SyncOutboxEntry>>(json, listType) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeUnsafe(entries: List<SyncOutboxEntry>) {
        if (!outboxDir.exists()) outboxDir.mkdirs()
        val tmp = tempFile
        val target = queueFile
        tmp.writeText(gson.toJson(entries))
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun domainKey(type: SyncOutboxOpType, entityKey: String): String {
        val domain = when (type) {
            SyncOutboxOpType.NOTE_UPSERT, SyncOutboxOpType.NOTE_DELETE -> "note"
            SyncOutboxOpType.FOLDER_UPSERT, SyncOutboxOpType.FOLDER_DELETE -> "folder"
            SyncOutboxOpType.FONT_UPSERT, SyncOutboxOpType.FONT_DELETE -> "font"
        }
        return "$domain:$entityKey"
    }

    private fun emitChanged() {
        outboxChangedSignal.tryEmit(System.nanoTime())
    }

    companion object {
        private val gson = Gson()
        private val listType = object : TypeToken<List<SyncOutboxEntry>>() {}.type
        private val locks = ConcurrentHashMap<String, ReentrantLock>()
        val outboxChangedSignal = MutableSharedFlow<Long>(extraBufferCapacity = 1)

        private fun lockFor(dir: File): ReentrantLock {
            val key = try {
                dir.canonicalPath
            } catch (_: Exception) {
                dir.absolutePath
            }
            return locks.computeIfAbsent(key) { ReentrantLock() }
        }
    }
}

package com.midknight.pixelnotes.features.updates.domain

import java.io.File
import java.net.URI
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<AppVersion> {
    val display: String
        get() = "v$major.$minor.$patch"

    val rawNumeric: String
        get() = "$major.$minor.$patch"

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    fun isNewerThan(other: AppVersion): Boolean = compareTo(other) > 0

    override fun toString(): String = display

    companion object {
        private val digitsRegex = Regex("^\\d+$")

        fun tryParse(raw: String?): AppVersion? {
            if (raw.isNullOrBlank()) return null
            var normalized = raw.trim()
            if (normalized.startsWith('v') || normalized.startsWith('V')) {
                normalized = normalized.substring(1)
            }
            val plusIndex = normalized.indexOf('+')
            val dashIndex = normalized.indexOf('-')
            val cutIndex = listOf(plusIndex, dashIndex)
                .filter { it >= 0 }
                .minOrNull()
            if (cutIndex != null) {
                normalized = normalized.substring(0, cutIndex)
            }
            val parts = normalized.split('.')
            if (parts.size !in 2..3) return null
            val numericParts = parts.map { part ->
                if (!digitsRegex.matches(part)) return null
                val parsed = part.toIntOrNull() ?: return null
                if (parsed < 0) return null
                parsed
            }
            val major = numericParts[0]
            val minor = numericParts[1]
            val patch = if (numericParts.size == 3) numericParts[2] else 0
            return AppVersion(major = major, minor = minor, patch = patch)
        }
    }
}

data class AppUpdateInfo(
    val tagName: String,
    val version: AppVersion,
    val releaseNotes: String,
    val apkDownloadUrl: URI,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: URI,
    val publishedAt: Instant?
)

enum class ApkInstallLaunchResult {
    LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FAILED
}

data class UpdateCacheCleanupResult(
    val deletedFiles: Int,
    val freedBytes: Long,
    val preservedApkFile: File?
)

class UpdateDownloadCancelledException : Exception("Update download cancelled")

class UpdateDownloadCancelToken {
    private val cancelled = AtomicBoolean(false)
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    val isCancelled: Boolean
        get() = cancelled.get()

    fun addListener(listener: () -> Unit) {
        if (cancelled.get()) {
            try {
                listener()
            } catch (_: Exception) {
            }
            return
        }
        listeners.add(listener)
        if (cancelled.get() && listeners.remove(listener)) {
            try {
                listener()
            } catch (_: Exception) {
            }
        }
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun cancel() {
        if (!cancelled.compareAndSet(false, true)) return
        val snapshot = listeners.toList()
        listeners.clear()
        snapshot.forEach { listener ->
            try {
                listener()
            } catch (_: Exception) {
            }
        }
    }
}

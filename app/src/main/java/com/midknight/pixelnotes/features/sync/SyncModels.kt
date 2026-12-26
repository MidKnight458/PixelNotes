package com.midknight.pixelnotes.features.sync

enum class RealtimeSyncStatus {
    OFFLINE_LOCAL,
    CONNECTING,
    SYNCING,
    SYNCED,
    ERROR
}

enum class DriveMediaStatus {
    UNKNOWN,
    CONNECTED,
    NEEDS_CONSENT,
    ERROR
}

data class RealtimeSyncUiState(
    val status: RealtimeSyncStatus = RealtimeSyncStatus.OFFLINE_LOCAL,
    val lastSyncedAtMs: Long = 0L,
    val pendingOperations: Int = 0,
    val queuedOperations: Int = 0,
    val errorMessage: String? = null,
    val isConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val driveMediaStatus: DriveMediaStatus = DriveMediaStatus.UNKNOWN,
    val hasPendingDriveConsent: Boolean = false
)

data class OutboxFlushSummary(
    val completedCount: Int = 0,
    val retryableFailureCount: Int = 0,
    val needsDriveConsent: Boolean = false,
    val remainingCount: Int = 0
)

data class SyncAssetRef(
    val sha256: String,
    val fileName: String,
    val kind: String,
    val mimeType: String,
    val sizeBytes: Long
)

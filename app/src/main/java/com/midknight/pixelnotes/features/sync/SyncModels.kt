package com.midknight.pixelnotes.features.sync

enum class RealtimeSyncStatus {
    OFFLINE_LOCAL,
    CONNECTING,
    SYNCING,
    SYNCED,
    ERROR
}

data class RealtimeSyncUiState(
    val status: RealtimeSyncStatus = RealtimeSyncStatus.OFFLINE_LOCAL,
    val lastSyncedAtMs: Long = 0L,
    val pendingOperations: Int = 0,
    val errorMessage: String? = null,
    val isConfigured: Boolean = false,
    val isSignedIn: Boolean = false
)

data class SyncAssetRef(
    val sha256: String,
    val fileName: String,
    val kind: String,
    val mimeType: String,
    val sizeBytes: Long
)

package com.midknight.pixelnotes.features.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.midknight.pixelnotes.data.NoteDatabase

class SyncFlushWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val includeReconcile = inputData.getBoolean(KEY_INCLUDE_RECONCILE, false)
        val runner = flushRunnerOverride
        val summary = if (runner != null) {
            runner(applicationContext, includeReconcile)
        } else {
            val prefs = applicationContext.getSharedPreferences("pixel_notes_prefs", Context.MODE_PRIVATE)
            val email = prefs.getString("user_email", null)
            if (email.isNullOrBlank()) {
                return Result.success()
            }
            val dao = NoteDatabase.getDatabase(applicationContext).noteDao()
            val syncManager = FirebaseRealtimeSyncManager(applicationContext, dao)
            if (!syncManager.hasActiveSession()) {
                return Result.success()
            }
            syncManager.flushPendingOutbox(email, includeRemoteReconcile = includeReconcile)
        }

        return if (summary.retryableFailureCount > 0) {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
        } else {
            Result.success()
        }
    }

    companion object {
        const val KEY_INCLUDE_RECONCILE = "include_reconcile"
        const val MAX_RETRY_ATTEMPTS = 8

        @Volatile
        internal var flushRunnerOverride: (suspend (Context, Boolean) -> OutboxFlushSummary)? = null
    }
}

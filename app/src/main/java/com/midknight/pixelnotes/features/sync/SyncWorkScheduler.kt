package com.midknight.pixelnotes.features.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.TimeUnit

interface SyncBackgroundScheduler {
    fun enqueueFlush()
    fun schedulePeriodic()
    fun cancelAll()
}

object SyncFlushCoordinator {
    val flushMutex = Mutex()
}

class WorkManagerSyncScheduler(private val context: Context) : SyncBackgroundScheduler {
    override fun enqueueFlush() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncFlushWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_FLUSH_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }

    override fun schedulePeriodic() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncFlushWorker>(6L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.MINUTES)
                .setInputData(workDataOf(SyncFlushWorker.KEY_INCLUDE_RECONCILE to true))
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }
    }

    override fun cancelAll() {
        runCatching {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(UNIQUE_FLUSH_WORK_NAME)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
        }
    }

    companion object {
        const val UNIQUE_FLUSH_WORK_NAME = "pixel_notes_sync_flush"
        const val UNIQUE_PERIODIC_WORK_NAME = "pixel_notes_periodic_sync"
    }
}

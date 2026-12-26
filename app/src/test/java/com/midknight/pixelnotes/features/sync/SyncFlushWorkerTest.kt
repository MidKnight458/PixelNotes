package com.midknight.pixelnotes.features.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyncFlushWorkerTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("pixel_notes_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        SyncFlushWorker.flushRunnerOverride = null
    }

    @After
    fun tearDown() {
        SyncFlushWorker.flushRunnerOverride = null
    }

    @Test
    fun cleanFlushReturnsSuccessAndPassesReconcileFlag() = runBlocking {
        var observedFlag = false
        SyncFlushWorker.flushRunnerOverride = { _, includeReconcile ->
            observedFlag = includeReconcile
            OutboxFlushSummary(completedCount = 3, retryableFailureCount = 0, remainingCount = 0)
        }
        val worker = TestListenableWorkerBuilder<SyncFlushWorker>(context)
            .setInputData(workDataOf(SyncFlushWorker.KEY_INCLUDE_RECONCILE to true))
            .build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(observedFlag)
    }

    @Test
    fun retryableFailureBelowLimitReturnsRetry() = runBlocking {
        SyncFlushWorker.flushRunnerOverride = { _, _ ->
            OutboxFlushSummary(completedCount = 1, retryableFailureCount = 2, remainingCount = 2)
        }
        val worker = TestListenableWorkerBuilder<SyncFlushWorker>(context)
            .setRunAttemptCount(SyncFlushWorker.MAX_RETRY_ATTEMPTS - 1)
            .build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun retryableFailureAtLimitReturnsFailure() = runBlocking {
        SyncFlushWorker.flushRunnerOverride = { _, _ ->
            OutboxFlushSummary(completedCount = 0, retryableFailureCount = 1, remainingCount = 1)
        }
        val worker = TestListenableWorkerBuilder<SyncFlushWorker>(context)
            .setRunAttemptCount(SyncFlushWorker.MAX_RETRY_ATTEMPTS)
            .build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.failure(), result)
    }

    @Test
    fun needsDriveConsentWithoutRetryableErrorsReturnsSuccess() = runBlocking {
        SyncFlushWorker.flushRunnerOverride = { _, _ ->
            OutboxFlushSummary(
                completedCount = 1,
                retryableFailureCount = 0,
                needsDriveConsent = true,
                remainingCount = 1
            )
        }
        val worker = TestListenableWorkerBuilder<SyncFlushWorker>(context).build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun signedOutStateReturnsSuccessWithoutOverride() = runBlocking {
        val worker = TestListenableWorkerBuilder<SyncFlushWorker>(context).build()

        val result = worker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }
}

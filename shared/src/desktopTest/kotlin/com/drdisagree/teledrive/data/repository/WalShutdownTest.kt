package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WAL guardian HOLD (2026-12-24): shutdown must stop and await the
 * sync writer (it runs in viewModelScopes, so cancelling Main's
 * backgroundScope never touched it) before TRUNCATE + db.close(),
 * and writersActive must report a running sync so the idle tick
 * cannot TRUNCATE mid-sync.
 */
class WalShutdownTest {

    @Test
    fun `stopWritersAndAwait cancels in-flight sync and refuses new writers`() =
        runBlocking {
            SyncHarness().use { harness ->
                val sync = harness.newSync()
                assertFalse(sync.writersActive.first())

                // Park the sync inside fetchDocuments, as a long
                // network page would.
                harness.telegram.onFetch = { delay(Long.MAX_VALUE) }
                val job = launch(Dispatchers.IO) { sync.fullResync() }
                withTimeout(10_000) { sync.writersActive.first { it } }
                assertTrue(sync.syncing.first())

                val stopped = withTimeout(10_000) {
                    sync.stopWritersAndAwait(5_000)
                }
                assertTrue("writer did not stop", stopped)
                withTimeout(10_000) { job.join() }
                assertTrue(job.isCancelled)
                assertFalse(sync.writersActive.first())
                assertFalse(sync.syncing.first())

                // A writer started after shutdown began is refused
                // at once, never queued behind the closing DB.
                harness.telegram.onFetch = {}
                val refused = withTimeout(10_000) { sync.fullResync() }
                assertTrue(refused is AppResult.Failure)
                assertFalse(sync.writersActive.first())
            }
        }
}

package com.drdisagree.teledrive.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Field-test problem #13: pause an upload, resume it, and it never uploads
 * again. The resume lands while the paused execution is still unwinding;
 * the drainer must not overwrite the resumed QUEUED row back to PAUSED,
 * and the same drain must pick the transfer up again (no reliance on a
 * later kick that may already have fired).
 */
class TransferPauseResumeRaceTest {

    private val dbFile = File.createTempFile("teledrive-race", ".db")
    private val database: TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    private val transfers = database.transferDao()

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `resume during pause unwind is not overwritten and the transfer runs again`() =
        runBlocking {
            queue("upload")
            val executions = AtomicInteger(0)
            val runner = TransferRunner { transfer ->
                if (executions.incrementAndGet() == 1) {
                    // The user pauses; the executor notices and starts
                    // unwinding — and before it returns, the user resumes.
                    transfers.setState(transfer.id, TransferState.PAUSED, 10)
                    transfers.setState(transfer.id, TransferState.QUEUED, 11)
                    TransferOutcome.Paused
                } else {
                    transfers.setCompleted(transfer.id, 12)
                    TransferOutcome.Completed
                }
            }

            val result = withTimeout(30.seconds) { drainer(runner).drain({ false }, {}) }

            assertEquals(TransferDrainResult.COMPLETED, result)
            assertEquals(2, executions.get())
            assertEquals(TransferState.COMPLETED, transfers.byId("upload")!!.state)
        }

    @Test
    fun `a pause nobody resumes stays paused and runs once`() = runBlocking {
        queue("upload")
        val executions = AtomicInteger(0)
        val runner = TransferRunner { transfer ->
            executions.incrementAndGet()
            transfers.setState(transfer.id, TransferState.PAUSED, 10)
            TransferOutcome.Paused
        }

        val result = withTimeout(30.seconds) { drainer(runner).drain({ false }, {}) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(1, executions.get())
        assertEquals(TransferState.PAUSED, transfers.byId("upload")!!.state)
    }

    @Test
    fun `resume during cancel unwind is not overwritten back to cancelled`() = runBlocking {
        queue("upload")
        val executions = AtomicInteger(0)
        val runner = TransferRunner { transfer ->
            if (executions.incrementAndGet() == 1) {
                transfers.setState(transfer.id, TransferState.CANCELLED, 10)
                transfers.setState(transfer.id, TransferState.QUEUED, 11)
                TransferOutcome.Canceled
            } else {
                transfers.setCompleted(transfer.id, 12)
                TransferOutcome.Completed
            }
        }

        val result = withTimeout(30.seconds) { drainer(runner).drain({ false }, {}) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(2, executions.get())
        assertEquals(TransferState.COMPLETED, transfers.byId("upload")!!.state)
    }

    private fun drainer(runner: TransferRunner): TransferQueueDrainer =
        TransferQueueDrainer(
            transferDao = transfers,
            fileDao = database.fileDao(),
            transferExecutor = runner,
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = FakeSettings(UserPreferences(transferRetryCount = 0)),
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(true),
            backupResumeScheduler = RecordingBackupResumeScheduler()
        )

    private suspend fun queue(id: String) {
        transfers.upsert(
            TransferEntity(
                id = id,
                type = TransferType.UPLOAD,
                fileId = null,
                displayName = id,
                localPath = null,
                chatId = null,
                messageId = null,
                remoteFileId = null,
                sizeBytes = 1,
                state = TransferState.QUEUED,
                createdAt = 1,
                updatedAt = 1
            )
        )
    }
}

package com.drdisagree.teledrive.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.repository.ActiveChannel
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.data.repository.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.util.Collections
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 poison-pill corpus for the transfer queue: one broken operation must
 * fail on its own and let every operation behind it run — the queue always
 * drains to a settled state. Pranto's history is five sync wedges caused by a
 * single bad file; every case here is one of those shapes, replayed.
 */
class TransferPoisonPillTest {

    private val dbFile = File.createTempFile("teledrive-poison", ".db")
    private val database: TeleDriveDatabase = Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    private val transfers = database.transferDao()
    private val resume = RecordingBackupResumeScheduler()
    private val terminalFailures = Collections.synchronizedList(mutableListOf<String>())

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    @Test
    fun `a transfer that fails cleanly does not stop the transfers behind it`() = runBlocking {
        queue("first", fileId = null, createdAt = 1)
        queue("second", fileId = null, createdAt = 2)

        val result = withTimeout(30.seconds) { drain(retryCount = 0) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(TransferState.FAILED, transfers.byId("first")!!.state)
        assertEquals(TransferState.FAILED, transfers.byId("second")!!.state)
        assertEquals(setOf("first", "second"), terminalFailures.toSet())
    }

    @Test
    fun `an operation on a file record that no longer exists fails alone`() = runBlocking {
        queue("ghost", fileId = "no-such-file", createdAt = 1)
        queue("behind", fileId = null, createdAt = 2)

        val result = withTimeout(30.seconds) { drain(retryCount = 0) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(TransferState.FAILED, transfers.byId("ghost")!!.state)
        assertEquals(TransferState.FAILED, transfers.byId("behind")!!.state)
        assertTrue(terminalFailures.containsAll(listOf("ghost", "behind")))
    }

    @Test
    fun `an operation that throws mid-transfer does not wedge the queue`() = runBlocking {
        // The source path is a directory whose size disagrees with the record, so the
        // executor throws (hashing a directory) instead of returning a failure outcome.
        val directory = File.createTempFile("poison-src", "").apply { delete(); mkdirs() }
        database.fileDao().upsert(
            FileEntity(
                id = "poison", folderId = null, name = "poison.bin",
                sizeBytes = 12_345, mimeType = "application/octet-stream",
                category = FileCategory.OTHER, localPath = directory.absolutePath,
                contentHash = null, chatId = 77, messageId = 10,
                remoteFileId = "r-poison", remoteUniqueId = "u-poison",
                backupState = BackupState.NONE, partCount = 0,
                createdAt = 1, modifiedAt = 1, addedAt = 1
            )
        )
        queue("poison", fileId = "poison", createdAt = 1)
        queue("behind", fileId = null, createdAt = 2)

        val result = withTimeout(30.seconds) { drain(retryCount = 0) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(TransferState.FAILED, transfers.byId("poison")!!.state)
        assertEquals(TransferState.FAILED, transfers.byId("behind")!!.state)
        assertTrue(terminalFailures.containsAll(listOf("poison", "behind")))
        directory.delete()
    }

    @Test
    fun `a transfer cancelled while queued is left alone and the queue moves on`() = runBlocking {
        queue("victim", fileId = null, createdAt = 1)
        transfers.setState("victim", TransferState.CANCELLED, 5)
        queue("behind", fileId = null, createdAt = 2)

        val result = withTimeout(30.seconds) { drain(retryCount = 0) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(TransferState.CANCELLED, transfers.byId("victim")!!.state)
        assertEquals(TransferState.FAILED, transfers.byId("behind")!!.state)
    }

    @Test
    fun `a failing transfer is retried with backoff and then settled as failed`() = runBlocking {
        // Telegram's flood-wait answer travels this same branch: the executor maps it to
        // Failed(message, retryAfterSeconds) and the drainer waits the given delay instead
        // of the exponential backoff exercised here.
        queue("flaky", fileId = null, createdAt = 1)

        val result = withTimeout(60.seconds) { drain(retryCount = 1) }

        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(TransferState.FAILED, transfers.byId("flaky")!!.state)
        assertEquals(listOf("flaky"), terminalFailures.toList())
    }

    private suspend fun drain(retryCount: Int): TransferDrainResult =
        drainer(retryCount).drain(
            isStopped = { false },
            onTerminalFailure = { terminalFailures += it.id }
        )

    private suspend fun queue(id: String, fileId: String?, createdAt: Long) {
        transfers.upsert(
            TransferEntity(
                id = id,
                type = TransferType.UPLOAD,
                fileId = fileId,
                displayName = id,
                localPath = null,
                chatId = null,
                messageId = null,
                remoteFileId = null,
                sizeBytes = 1,
                state = TransferState.QUEUED,
                createdAt = createdAt,
                updatedAt = createdAt
            )
        )
    }

    private fun drainer(retryCount: Int): TransferQueueDrainer {
        val settings = FakeSettings(UserPreferences(transferRetryCount = retryCount))
        val codec = ManifestCodec(StreamCrypto(), unused())
        val executor = TransferExecutor(
            messages = namedErrorMessages(),
            storagePaths = unused(),
            telegramClient = unused(),
            transferDao = transfers,
            fileDao = database.fileDao(),
            backupDao = database.backupDao(),
            manifestCodec = codec,
            folderPathResolver = FolderPathResolver(
                database.folderDao(),
                ActiveChannel(settings),
                database.folderTombstoneDao()
            ),
            thumbnailStore = unused(),
            streamCrypto = StreamCrypto(),
            wrappedKeyRepository = unused(),
            downloadWriter = unused(),
            fileImporter = unused(),
            settingsRepository = settings,
            filePartDao = database.filePartDao(),
            partUploader = PartUploader(
                unused(), unused(), database.filePartDao(), codec, StreamCrypto(), unused(),
                unused(), unused<DispatcherProvider>(),
                ApkIconUploader(unused(), unused(), StreamCrypto(), unused(), unused())
            ),
            partDownloader = PartDownloader(
                unused(), database.filePartDao(), StreamCrypto(), unused(), unused()
            ),
            apkIconUploader = ApkIconUploader(unused(), unused(), StreamCrypto(), unused(), unused()),
            localCopyDeleter = unused()
        )
        return TransferQueueDrainer(
            transferDao = transfers,
            fileDao = database.fileDao(),
            transferExecutor = executor,
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = settings,
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(charging = true),
            backupResumeScheduler = resume
        )
    }
}

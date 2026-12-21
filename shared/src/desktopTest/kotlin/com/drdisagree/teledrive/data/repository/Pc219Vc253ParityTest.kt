package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.core.publish.PublishOutboxDrainer
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** vc253 parity on PC: folder-record-only move/rename, path-only quarantine, upload yield. */
class Pc219Vc253ParityTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val files = database.fileDao()
    private val folders = database.folderDao()

    @After
    fun tearDown() = harness.close()

    private fun repository() = FileRepositoryImpl(
        fileDao = files,
        folderDao = folders,
        filePartDao = database.filePartDao(),
        publishScheduler = harness.scheduler,
        localCopyDeleter = unused<LocalCopyDeleter>(),
        telegramClient = harness.telegram,
        manifestCodec = harness.codec,
        folderPathResolver = harness.folderPaths,
        activeChannel = harness.activeChannel,
        noteStore = NoteStore(harness.storagePaths),
        streamCrypto = StreamCrypto(),
        wrappedKeyRepository = unused<WrappedKeyRepository>(),
        settingsRepository = harness.settings,
        fileImporter = unused<FileImporter>()
    )

    private fun drainer() = PublishOutboxDrainer(
        fileDao = files,
        folderDao = folders,
        pendingDeleteDao = database.pendingDeleteDao(),
        telegramClient = harness.telegram,
        manifestPublisher = FileManifestPublisher(
            harness.telegram, harness.codec, harness.folderPaths, database.filePartDao()
        ),
        folderStateSynchronizer = harness.folderState,
        tombstoneDao = database.folderTombstoneDao(),
        database = database,
        transferDao = database.transferDao(),
        resolver = harness.resolver,
        reuploadEnqueuer = harness.reuploadEnqueuer
    )

    private suspend fun folder(id: String, parentId: String? = null, name: String = id) {
        folders.upsert(
            FolderEntity(
                id = id, chatId = TEST_CHAT, parentId = parentId, name = name,
                createdAt = 1, modifiedAt = 1, changedAt = 1
            )
        )
    }

    private fun fileEntity(
        id: String,
        folderId: String?,
        messageId: Long,
        pending: Boolean = false,
        remoteBase: String? = null,
        name: String = "$id.jpg",
        partCount: Int = 0
    ) = FileEntity(
        id = id, folderId = folderId, name = name, sizeBytes = 10,
        mimeType = "image/jpeg", category = FileCategory.OTHER,
        localPath = null, contentHash = null, chatId = TEST_CHAT,
        messageId = messageId, remoteFileId = "r-$id", remoteUniqueId = "u-$id",
        backupState = BackupState.BACKED_UP, partCount = partCount,
        createdAt = 1, modifiedAt = 1, addedAt = messageId,
        pendingPublish = pending, remoteBase = remoteBase
    )

    @Test
    fun `moving a folder with 2000 descendants enqueues zero caption rewrites`() = runBlocking {
        folder("root")
        folder("child", parentId = "root")
        folder("target")
        for (i in 0 until 2000) {
            files.upsert(fileEntity("f$i", if (i % 2 == 0) "root" else "child", 1000L + i))
        }
        val result = repository().moveFolder("root", "target")
        assertTrue(result is com.drdisagree.teledrive.core.common.AppResult.Success)
        assertEquals(0, files.pendingPublishCount())
        assertEquals("target", folders.byId("root")!!.parentId)
        assertTrue(folders.pendingPublishCount() > 0)
    }

    @Test
    fun `renaming a folder with 2000 descendants enqueues zero caption rewrites`() = runBlocking {
        folder("root")
        for (i in 0 until 2000) files.upsert(fileEntity("f$i", "root", 1000L + i))
        repository().renameFolder("root", "Renamed")
        assertEquals(0, files.pendingPublishCount())
        assertEquals("Renamed", folders.byId("root")!!.name)
    }

    @Test
    fun `first drain quarantines path-only rows and publishes only genuine rows`() = runBlocking {
        folder("root")
        // Path-only: current state equals last-published baseline.
        val pathOnly = fileEntity("pathonly", "root", 901, pending = true)
        files.upsert(pathOnly.copy(remoteBase = FileBase.of(pathOnly).toText()))
        // Genuine rename: name differs from baseline.
        val genuine = fileEntity("genuine", "root", 902, pending = true, name = "new.jpg")
        files.upsert(
            genuine.copy(
                remoteBase = FileBase.of(genuine.copy(name = "old.jpg")).toText()
            )
        )
        // No baseline: never guess, must publish.
        files.upsert(fileEntity("nobase", "root", 903, pending = true))
        // Split file: caption repair owns it, must not be sealed.
        val split = fileEntity("split", "root", 904, pending = true, partCount = 3)
        files.upsert(split.copy(remoteBase = FileBase.of(split).toText()))

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }
        assertTrue(settled)
        assertFalse(files.byId("pathonly")!!.pendingPublish)
        assertFalse(harness.telegram.editedCaptions.containsKey(901L))
        assertTrue(harness.telegram.editedCaptions.containsKey(902L))
        assertTrue(harness.telegram.editedCaptions.containsKey(903L))
        assertTrue(harness.telegram.editedCaptions.containsKey(904L))
        assertEquals(0, files.pendingPublishCount())

        // Idempotent: second drain edits nothing new.
        val editsBefore = harness.telegram.editedCaptions.size
        drainer().drain(isStopped = { false })
        assertEquals(editsBefore, harness.telegram.editedCaptions.size)
    }

    @Test
    fun `bulk publish yields to an active upload in a bounded window`() = runBlocking {
        folder("root")
        for (i in 0 until 30) {
            val e = fileEntity("g$i", "root", 2000L + i, pending = true, name = "new$i.jpg")
            files.upsert(e.copy(remoteBase = FileBase.of(e.copy(name = "old$i.jpg")).toText()))
        }
        database.transferDao().upsert(
            TransferEntity(
                id = "up1", type = TransferType.UPLOAD, fileId = "g0",
                displayName = "new0.jpg", localPath = null, chatId = TEST_CHAT,
                messageId = null, remoteFileId = null, sizeBytes = 10,
                state = TransferState.RUNNING, createdAt = 1, updatedAt = 1
            )
        )
        val drainer = drainer().apply {
            uploadYieldMs = 300
            uploadYieldPollMs = 50
        }
        val settled = withTimeout(30.seconds) { drainer.drain(isStopped = { false }) }
        assertFalse(settled)
        assertTrue(harness.telegram.editedCaptions.isEmpty())
        assertEquals(30, files.pendingPublishCount())

        // Upload finished: the same backlog now publishes.
        database.transferDao().upsert(
            TransferEntity(
                id = "up1", type = TransferType.UPLOAD, fileId = "g0",
                displayName = "new0.jpg", localPath = null, chatId = TEST_CHAT,
                messageId = null, remoteFileId = null, sizeBytes = 10,
                state = TransferState.COMPLETED, createdAt = 1, updatedAt = 2,
                completedAt = 2
            )
        )
        val settledAfter = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }
        assertTrue(settledAfter)
        assertEquals(0, files.pendingPublishCount())
    }

    @Test
    fun `small publish backlog does not wait for uploads`() = runBlocking {
        folder("root")
        val e = fileEntity("only", "root", 3001, pending = true, name = "new.jpg")
        files.upsert(e.copy(remoteBase = FileBase.of(e.copy(name = "old.jpg")).toText()))
        database.transferDao().upsert(
            TransferEntity(
                id = "up1", type = TransferType.UPLOAD, fileId = "only",
                displayName = "new.jpg", localPath = null, chatId = TEST_CHAT,
                messageId = null, remoteFileId = null, sizeBytes = 10,
                state = TransferState.RUNNING, createdAt = 1, updatedAt = 1
            )
        )
        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }
        assertTrue(settled)
        assertTrue(harness.telegram.editedCaptions.containsKey(3001L))
    }
}

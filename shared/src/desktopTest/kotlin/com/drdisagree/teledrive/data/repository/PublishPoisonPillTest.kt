package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.publish.PublishOutboxDrainer
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.PendingDeleteEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 poison-pill corpus for the publish outbox: one broken row must be
 * dropped or set aside on its own — every row behind it still publishes, and
 * the drain settles once the poison is gone. A drain returning false means
 * "not settled, retry me later"; it must never mean "nothing behind the bad
 * row moved".
 */
class PublishPoisonPillTest {

    private val harness = SyncHarness()
    private val database = harness.database
    private val files = database.fileDao()
    private val telegram = harness.telegram

    @After
    fun tearDown() = harness.close()

    @Test
    fun `a permanently rejected caption is dropped and the rows behind it still publish`() = runBlocking {
        pendingFile("poison", messageId = 901)
        pendingFile("good", messageId = 902)
        telegram.onEditCaption = { messageId ->
            if (messageId == 901L) throw TelegramException(400, "message not found")
        }

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settled)
        assertFalse(files.byId("poison")!!.pendingPublish)
        assertFalse(files.byId("good")!!.pendingPublish)
        assertTrue(telegram.editedCaptions.containsKey(902L))
    }

    @Test
    fun `a caption write that blows up unexpectedly is set aside, not wedging the rows behind it`() =
        runBlocking {
            pendingFile("poison", messageId = 901)
            pendingFile("good", messageId = 902)
            telegram.onEditCaption = { messageId ->
                if (messageId == 901L) throw IllegalStateException("malformed caption")
            }

            val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

            assertFalse(settled)
            assertTrue(files.byId("poison")!!.pendingPublish)
            assertFalse(files.byId("good")!!.pendingPublish)
            assertTrue(telegram.editedCaptions.containsKey(902L))

            telegram.onEditCaption = {}
            val settledAfterRecovery = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

            assertTrue(settledAfterRecovery)
            assertFalse(files.byId("poison")!!.pendingPublish)
            assertTrue(telegram.editedCaptions.containsKey(901L))
        }

    @Test
    fun `a transient telegram error is set aside and the rows behind it still publish`() = runBlocking {
        pendingFile("poison", messageId = 901)
        pendingFile("good", messageId = 902)
        telegram.onEditCaption = { messageId ->
            if (messageId == 901L) throw TelegramException(500, "internal error")
        }

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertFalse(settled)
        assertTrue(files.byId("poison")!!.pendingPublish)
        assertFalse(files.byId("good")!!.pendingPublish)
        assertTrue(telegram.editedCaptions.containsKey(902L))

        telegram.onEditCaption = {}
        val settledAfterRecovery = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settledAfterRecovery)
        assertFalse(files.byId("poison")!!.pendingPublish)
    }

    @Test
    fun `a flood wait is waited out inline and publishing continues`() = runBlocking {
        pendingFile("throttled", messageId = 901)
        pendingFile("good", messageId = 902)
        var tripped = false
        telegram.onEditCaption = { messageId ->
            if (messageId == 901L && !tripped) {
                tripped = true
                throw TelegramException(429, "retry after 1", retryAfterSeconds = 1)
            }
        }

        val settled = withTimeout(60.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settled)
        assertFalse(files.byId("throttled")!!.pendingPublish)
        assertFalse(files.byId("good")!!.pendingPublish)
        assertTrue(telegram.editedCaptions.containsKey(901L))
        assertTrue(telegram.editedCaptions.containsKey(902L))
    }

    @Test
    fun `a remote missing file is left out of publishing and blocks nothing`() = runBlocking {
        pendingFile("gone", messageId = 901, remoteMissing = true)
        pendingFile("good", messageId = 902)

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settled)
        assertFalse(telegram.editedCaptions.containsKey(901L))
        assertTrue(telegram.editedCaptions.containsKey(902L))
        // Untouched by the drain: the flag stays for the repair ladder to own.
        assertTrue(files.byId("gone")!!.pendingPublish)
        assertEquals(0, files.pendingPublishCount())
    }

    @Test
    fun `a delete replay that fails transiently does not block publishing`() = runBlocking {
        database.pendingDeleteDao().upsertAll(
            listOf(PendingDeleteEntity(chatId = TEST_CHAT, messageId = 555, fileId = "gone-file"))
        )
        pendingFile("good", messageId = 902)
        telegram.onDelete = { throw TelegramException(500, "internal error") }

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertFalse(settled)
        assertFalse(files.byId("good")!!.pendingPublish)
        assertTrue(telegram.editedCaptions.containsKey(902L))
        assertTrue(database.pendingDeleteDao().oldest(10).isNotEmpty())

        telegram.onDelete = {}
        val settledAfterRecovery = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settledAfterRecovery)
        assertTrue(database.pendingDeleteDao().oldest(10).isEmpty())
        assertTrue(telegram.deletedMessages.contains(555L))
    }

    @Test
    fun `a delete replay that is permanently rejected is dropped and publishing continues`() = runBlocking {
        database.pendingDeleteDao().upsertAll(
            listOf(PendingDeleteEntity(chatId = TEST_CHAT, messageId = 555, fileId = "gone-file"))
        )
        pendingFile("good", messageId = 902)
        telegram.onDelete = { throw TelegramException(400, "message not found") }

        val settled = withTimeout(30.seconds) { drainer().drain(isStopped = { false }) }

        assertTrue(settled)
        assertTrue(database.pendingDeleteDao().oldest(10).isEmpty())
        assertFalse(files.byId("good")!!.pendingPublish)
        assertTrue(telegram.editedCaptions.containsKey(902L))
    }

    private suspend fun pendingFile(id: String, messageId: Long, remoteMissing: Boolean = false) {
        files.upsert(
            FileEntity(
                id = id, folderId = null, name = "$id.jpg",
                sizeBytes = 10, mimeType = "image/jpeg",
                category = FileCategory.OTHER, localPath = null, contentHash = null,
                chatId = TEST_CHAT, messageId = messageId,
                remoteFileId = "r-$id", remoteUniqueId = "u-$id",
                backupState = BackupState.BACKED_UP, partCount = 0,
                createdAt = 1, modifiedAt = 1, addedAt = 1,
                pendingPublish = true, remoteMissing = remoteMissing
            )
        )
    }

    private fun drainer() = PublishOutboxDrainer(
        fileDao = files,
        folderDao = database.folderDao(),
        pendingDeleteDao = database.pendingDeleteDao(),
        telegramClient = telegram,
        manifestPublisher = FileManifestPublisher(
            telegram, harness.codec, harness.folderPaths, database.filePartDao()
        ),
        folderStateSynchronizer = harness.folderState,
        tombstoneDao = database.folderTombstoneDao(),
        database = database,
        transferDao = database.transferDao(),
        resolver = harness.resolver,
        reuploadEnqueuer = harness.reuploadEnqueuer
    )
}

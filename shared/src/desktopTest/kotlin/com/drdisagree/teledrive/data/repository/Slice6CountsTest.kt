package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.throttleLatest
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.StorageChannelEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.ExclusionRepository
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 6 (D13/D14/D35): drive counts are live. A file landing in,
 * preparing in, or leaving the index moves the channel numbers on the
 * same collection — no restart, no manual refresh — and the stored
 * bytes keep the slice-2 gate (only what Telegram holds).
 */
class Slice6CountsTest {

    private val harness = SyncHarness()
    private val db = harness.database

    @After
    fun tearDown() = harness.close()

    private fun repository() = ChannelRepositoryImpl(
        channelDao = db.storageChannelDao(),
        telegramClient = harness.telegram,
        settingsRepository = harness.settings,
        syncRepository = harness.newSync(),
        channelOwnership = ChannelOwnership(
            db.fileDao(), db.folderDao(), db.exclusionDao()
        ),
        exclusionRepository = object : ExclusionRepository by unused() {
            override suspend fun ensureDefaults(chatId: Long) = Unit
        }
    )

    private fun file(
        id: String,
        size: Long,
        messageId: Long?,
        pendingPublish: Boolean = false,
        remoteMissing: Boolean = false,
        trashedAt: Long? = null
    ) = FileEntity(
        id = id, folderId = null, name = "$id.bin", sizeBytes = size,
        mimeType = "application/octet-stream", category = FileCategory.OTHER,
        localPath = null, contentHash = null, chatId = TEST_CHAT,
        messageId = messageId, remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.NONE, trashedAt = trashedAt,
        pendingPublish = pendingPublish, remoteMissing = remoteMissing,
        createdAt = 1, modifiedAt = 1, addedAt = 1
    )

    private suspend fun seedChannel() {
        db.storageChannelDao().upsert(
            StorageChannelEntity(
                chatId = TEST_CHAT, title = "Drive 1",
                addedAt = 1, lastOpenedAt = 1
            )
        )
    }

    /** Waits until the live collection shows a channel matching [match]. */
    private suspend fun awaitChannel(
        seen: MutableList<DriveChannel>,
        match: (DriveChannel) -> Boolean
    ): DriveChannel = withTimeout(10_000) {
        while (true) {
            seen.lastOrNull()?.takeIf(match)?.let { return@withTimeout it }
            delay(25)
        }
        @Suppress("UNREACHABLE_CODE") seen.last()
    }

    @Test
    fun `counts move on the same collection without restart`() = runBlocking {
        seedChannel()
        db.fileDao().upsert(file("a", size = 100, messageId = 1))
        val seen = mutableListOf<DriveChannel>()
        val job = async {
            repository().observeChannels().collect { channels ->
                channels.firstOrNull()?.let { synchronized(seen) { seen += it } }
            }
        }
        try {
            val first = awaitChannel(seen) { it.fileCount == 1 }
            assertEquals(100L, first.storedBytes)
            assertTrue(first.isActive)

            // A preparing file joins the index: file count climbs, but
            // stored bytes do not claim bytes Telegram does not hold.
            db.fileDao().upsert(
                file("b", size = 50, messageId = null, pendingPublish = true)
            )
            val preparing = awaitChannel(seen) { it.fileCount == 2 }
            assertEquals(100L, preparing.storedBytes)
            assertEquals(1, preparing.pendingFiles)

            // It lands on Telegram: bytes climb on the same collection.
            db.fileDao().setRemoteMapping(
                "b", TEST_CHAT, 2, "r2", "u2", BackupState.BACKED_UP
            )
            db.fileDao().clearPendingPublish("b")
            val landed = awaitChannel(seen) { it.storedBytes == 150L }
            assertEquals(2, landed.fileCount)
            assertEquals(0, landed.pendingFiles)

            // Trashing moves the numbers back down, live.
            db.fileDao().moveToTrash(listOf("a"), trashedAt = 5)
            val trashed = awaitChannel(seen) { it.fileCount == 1 }
            assertEquals(50L, trashed.storedBytes)

            // A remote-missing mark is counted live too.
            db.fileDao().markRemoteMissing("b")
            val missing = awaitChannel(seen) { it.missingFiles == 1 }
            assertEquals(1, missing.fileCount)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `a drive with no files reports true zero counts`() = runBlocking {
        seedChannel()
        val channel = repository().observeChannels().first().single()
        assertEquals(0, channel.fileCount)
        assertEquals(0L, channel.storedBytes)
        assertEquals(0, channel.pendingFiles)
        assertEquals(0, channel.missingFiles)
    }

    @Test
    fun `throttleLatest emits first at once then bounds a burst`() = runBlocking {
        val source = kotlinx.coroutines.flow.MutableSharedFlow<Int>(
            extraBufferCapacity = 64
        )
        val received = mutableListOf<Int>()
        val job = async {
            source.throttleLatest(120).collect {
                synchronized(received) { received += it }
            }
        }
        delay(50)
        source.emit(0)
        withTimeout(2_000) {
            while (synchronized(received) { received.isEmpty() }) delay(10)
        }
        // First value arrived without waiting out the period.
        assertEquals(listOf(0), synchronized(received) { received.toList() })
        repeat(30) { source.emit(it + 1) }
        delay(500)
        job.cancel()
        val all = synchronized(received) { received.toList() }
        assertTrue("burst bounded, got $all", all.size <= 4)
        assertEquals(30, all.last())
    }
}

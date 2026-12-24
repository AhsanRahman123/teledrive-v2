package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PC 2.1.15 folder-open fix: folder rows paint before recursive
 * totals (unknown, never false-zero), totals decorate after, a
 * write burst cannot starve the rows, and decoration aggregates
 * (kind counts / total count / paths) still arrive coalesced.
 */
class FolderOpenFirstPaintTest {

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

    private suspend fun seed() {
        folders.upsert(FolderEntity(id = "root", chatId = TEST_CHAT, parentId = null, name = "Root", createdAt = 1, modifiedAt = 1, changedAt = 1))
        folders.upsert(FolderEntity(id = "child", chatId = TEST_CHAT, parentId = "root", name = "Child", createdAt = 1, modifiedAt = 1, changedAt = 1))
        files.upsert(FileEntity(id = "a", folderId = "root", name = "a.jpg", sizeBytes = 100, mimeType = "image/jpeg", category = FileCategory.IMAGE, localPath = null, contentHash = null, chatId = TEST_CHAT, messageId = 1, remoteFileId = "r-a", remoteUniqueId = "u-a", backupState = BackupState.BACKED_UP, createdAt = 1, modifiedAt = 1, addedAt = 1))
        files.upsert(FileEntity(id = "b", folderId = "child", name = "b.jpg", sizeBytes = 250, mimeType = "image/jpeg", category = FileCategory.IMAGE, localPath = null, contentHash = null, chatId = TEST_CHAT, messageId = 2, remoteFileId = "r-b", remoteUniqueId = "u-b", backupState = BackupState.BACKED_UP, createdAt = 1, modifiedAt = 1, addedAt = 2))
    }

    @Test
    fun `rows paint with unknown size then totals decorate`() = runBlocking {
        seed()
        val emissions = withTimeout(10_000) {
            repository().observeFolders(parentId = null, showHidden = false, showArchived = false).take(2).toList()
        }
        assertEquals(1, emissions[0].size)
        assertEquals("Root", emissions[0][0].name)
        assertEquals(DriveFolder.UNKNOWN_TOTAL_SIZE, emissions[0][0].totalSizeBytes)
        // Q2: counts are unknown on first paint, never a false 0.
        assertEquals(DriveFolder.UNKNOWN_COUNT, emissions[0][0].fileCount)
        assertEquals(DriveFolder.UNKNOWN_COUNT, emissions[0][0].folderCount)
        assertEquals(350L, emissions[1][0].totalSizeBytes)
        assertEquals(1, emissions[1][0].fileCount)
        assertEquals(1, emissions[1][0].folderCount)
    }

    @Test
    fun `write burst never starves rows and totals settle after quiet`() = runBlocking {
        seed()
        val repo = repository()
        val acc = java.util.Collections.synchronizedList(mutableListOf<List<DriveFolder>>())
        val job = async {
            repo.observeFolders(parentId = null, showHidden = false, showArchived = false).collect { acc.add(it) }
        }
        // Burst of writes while collecting (sync-like).
        repeat(30) { i ->
            files.upsert(FileEntity(id = "burst$i", folderId = "child", name = "burst$i.jpg", sizeBytes = if (i == 0) 50 else 0, mimeType = "image/jpeg", category = FileCategory.IMAGE, localPath = null, contentHash = null, chatId = TEST_CHAT, messageId = 100L + i, remoteFileId = "r-burst$i", remoteUniqueId = "u-burst$i", backupState = BackupState.BACKED_UP, createdAt = 1, modifiedAt = 1, addedAt = 100L + i))
            delay(20)
        }
        withTimeout(10_000) {
            while (acc.lastOrNull()?.firstOrNull()?.totalSizeBytes != 400L) delay(25)
        }
        job.cancel()
        assertTrue("rows painted during burst", acc.size >= 2)
        assertEquals(400L, acc.last()[0].totalSizeBytes)
        Unit
    }

    @Test
    fun `coalesced decoration still delivers counts and paths`() = runBlocking {
        seed()
        val repo = repository()
        val count = withTimeout(10_000) { repo.observeCount(FileQuerySpec()).first { it == 2 } }
        assertEquals(2, count)
        val paths = withTimeout(10_000) { repo.observeFolderPaths().first { it["child"] != null } }
        assertTrue(paths["child"]!!.contains("Child"))
        val kinds = withTimeout(10_000) { repo.observeKindCounts(FileQuerySpec()).first { it.isNotEmpty() } }
        assertEquals(2, kinds.sumOf { it.second })
    }
}

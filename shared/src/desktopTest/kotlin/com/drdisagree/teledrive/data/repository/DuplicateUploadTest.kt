package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.testing.unused
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateUploadTest {

    private val harness = SyncHarness()
    private val database = harness.database

    @After
    fun tearDown() = harness.close()

    private fun repository() = FileRepositoryImpl(
        fileDao = database.fileDao(),
        folderDao = database.folderDao(),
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

    private fun entity(
        id: String,
        name: String,
        size: Long,
        hash: String?,
        folderId: String? = null,
        trashedAt: Long? = null,
        preTrashFolderId: String? = null
    ) = FileEntity(
        id = id, folderId = folderId, name = name, sizeBytes = size,
        mimeType = "text/plain", category = FileCategory.OTHER,
        localPath = null, contentHash = hash, chatId = TEST_CHAT,
        messageId = 42, remoteFileId = "r-$id", remoteUniqueId = "u-$id",
        backupState = BackupState.BACKED_UP, trashedAt = trashedAt,
        preTrashFolderId = preTrashFolderId,
        createdAt = 1, modifiedAt = 1, addedAt = 1
    )

    @Test
    fun `duplicate match names the existing location`(): Unit = runBlocking {
        val dir = File.createTempFile("dup", "").also { it.delete(); it.mkdirs() }
        val source = File(dir, "a.txt").apply { writeText("hello world") }
        database.folderDao().upsert(
            FolderEntity(
                id = "alpha", chatId = TEST_CHAT, parentId = null, name = "Alpha",
                createdAt = 1, modifiedAt = 1, changedAt = 1
            )
        )
        database.fileDao().upsert(
            entity("existing", "a.txt", source.length(), Hashing.sha256(source), "alpha")
        )
        val match = repository().duplicateMatch(source.absolutePath)!!
        assertEquals("existing", match.existing.id)
        assertEquals("Alpha", match.locationPath)
        assertEquals(false, match.trashed)

        val other = File(dir, "b.txt").apply { writeText("different!") }
        assertNull(repository().duplicateMatch(other.absolutePath))
        dir.deleteRecursively()
    }

    @Test
    fun `trashed copy matches with trash location and upload anyway creates a new row`(): Unit =
        runBlocking {
            val dir = File.createTempFile("dup", "").also { it.delete(); it.mkdirs() }
            val source = File(dir, "a.txt").apply { writeText("hello world") }
            database.fileDao().upsert(
                entity(
                    "trashed", "a.txt", source.length(), Hashing.sha256(source),
                    trashedAt = 99, preTrashFolderId = null
                )
            )
            val match = repository().duplicateMatch(source.absolutePath)!!
            assertTrue(match.trashed)
            assertEquals("Trash / Drive root", match.locationPath)

            val imported = repository().importLocalFileAsNew(
                source.absolutePath, null, "a.txt"
            )
            val drive = (imported as com.drdisagree.teledrive.core.common.AppResult.Success).value
            assertNotEquals("trashed", drive.id)
            // Trashed copy is not revived by Upload anyway.
            assertEquals(99L, database.fileDao().byId("trashed")!!.trashedAt)
            dir.deleteRecursively()
        }
}

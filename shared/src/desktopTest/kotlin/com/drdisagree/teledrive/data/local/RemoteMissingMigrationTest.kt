package com.drdisagree.teledrive.data.local

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteMissingMigrationTest {

    @Test
    fun `version 18 file rows upgrade with the remote-missing mark unset`() = runBlocking {
        val file = File.createTempFile("teledrive-v18", ".db")
        file.delete()
        createLegacyDatabase(
            file,
            version = 18,
            """INSERT INTO files (id, folderId, name, sizeBytes, mimeType, category,
               localPath, contentHash, chatId, messageId, remoteFileId, remoteUniqueId,
               backupState, isHidden, isArchived, isFavorite, isAvailableOffline,
               isEncrypted, width, height, durationMs, trashedAt, preTrashFolderId,
               pendingPublish, partCount, iconFileId, createdAt, modifiedAt, addedAt,
               manifestExtra, remoteBase)
               VALUES ('f1', NULL, 'gone.mkv', 1024, 'video/x-matroska', 'VIDEO',
               NULL, NULL, 7, 42, 'remote-1', 'unique-1',
               'BACKED_UP', 0, 0, 0, 0,
               0, NULL, NULL, NULL, NULL, NULL,
               1, 0, NULL, 1000, 1000, 1000,
               NULL, NULL)"""
        )

        val database = openMigrated(file)
        try {
            val dao = database.fileDao()
            val row = dao.byId("f1")!!
            assertFalse(row.remoteMissing)
            assertTrue(row.pendingPublish)
            // The pending row is inside the publish cycle before the mark.
            assertEquals(1, dao.pendingPublishCount())
            assertEquals(listOf("f1"), dao.pendingPublish(10).map { it.id })

            dao.markRemoteMissing("f1")

            val marked = dao.byId("f1")!!
            assertTrue(marked.remoteMissing)
            assertFalse(marked.pendingPublish)
            // The stored (dead) mapping is kept as the record of the binding.
            assertEquals(42L, marked.messageId)
            // And the row has left the publish cycle for good.
            assertEquals(0, dao.pendingPublishCount())
            assertEquals(emptyList<String>(), dao.pendingPublish(10).map { it.id })
            assertEquals(listOf("f1"), dao.remoteMissingRows().map { it.id })
        } finally {
            database.close()
            file.delete()
        }
    }
}

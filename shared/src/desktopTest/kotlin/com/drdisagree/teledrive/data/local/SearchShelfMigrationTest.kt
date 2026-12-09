package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.ShelfItemEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Migration 21 -> 22 (Phase 3, spec §3.2/§3.4): files gain the open-history
 * columns at zero (no history is invented), and the Shelf table arrives
 * empty and usable.
 */
class SearchShelfMigrationTest {

    @Test
    fun `version 21 database upgrades with open history and shelf in place`() = runBlocking {
        val file = File.createTempFile("teledrive-v21", ".db")
        file.delete()
        createLegacyDatabase(file, version = 21)

        val database = openMigrated(file)
        try {
            val files = database.fileDao()
            files.upsert(
                FileEntity(
                    id = "f1",
                    folderId = null,
                    name = "report.pdf",
                    sizeBytes = 10,
                    mimeType = "application/pdf",
                    category = FileCategory.DOCUMENT,
                    localPath = null,
                    contentHash = null,
                    chatId = 7,
                    messageId = 1,
                    remoteFileId = null,
                    remoteUniqueId = null,
                    backupState = BackupState.BACKED_UP,
                    createdAt = 1,
                    modifiedAt = 1,
                    addedAt = 1
                )
            )
            val fresh = files.byId("f1")!!
            assertEquals(0, fresh.openCount)
            assertEquals(0L, fresh.lastOpenedAt)

            files.recordOpened("f1", 1234L)
            files.recordOpened("f1", 2345L)
            val opened = files.byId("f1")!!
            assertEquals(2, opened.openCount)
            assertEquals(2345L, opened.lastOpenedAt)

            files.resetOpenHistory()
            assertEquals(0, files.byId("f1")!!.openCount)

            val shelf = database.shelfDao()
            shelf.add(ShelfItemEntity(fileId = "f1", addedAt = 5L))
            shelf.add(ShelfItemEntity(fileId = "f1", addedAt = 6L))
            assertEquals(listOf("f1"), shelf.observeAll().first().map { it.fileId })
            shelf.remove(listOf("f1"))
            assertEquals(emptyList<String>(), shelf.fileIds())
        } finally {
            database.close()
            file.delete()
        }
    }
}

package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ListProjectionTest {

    @Test
    fun `list rows never load unbounded text columns`(): Unit = runBlocking {
        assertFalse(FileQueryBuilder.LIST_PROJECTION.contains("manifestExtra"))
        assertFalse(FileQueryBuilder.LIST_PROJECTION.contains("remoteBase"))
        val dbFile = File.createTempFile("list-projection", ".db")
        val database = Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val fat = "x".repeat(3_000_000)
            database.fileDao().upsert(
                FileEntity(
                    id = "fat", folderId = null, name = "fat.jpg", sizeBytes = 10,
                    mimeType = "image/jpeg", category = FileCategory.IMAGE,
                    localPath = null, contentHash = null, chatId = 77,
                    messageId = 1, remoteFileId = "r", remoteUniqueId = "u",
                    backupState = BackupState.BACKED_UP,
                    createdAt = 1, modifiedAt = 1, addedAt = 1,
                    manifestExtra = fat, remoteBase = fat
                )
            )
            val rows = database.fileDao()
                .observeList(FileQueryBuilder.build(FileQuerySpec(chatId = 77)))
                .first()
            assertEquals(1, rows.size)
            assertEquals("fat.jpg", rows[0].name)
            assertNull(rows[0].manifestExtra)
            assertNull(rows[0].remoteBase)
            // Full row by id still carries them.
            assertEquals(fat, database.fileDao().byId("fat")!!.manifestExtra)
        } finally {
            database.close()
            dbFile.delete()
        }
    }
}

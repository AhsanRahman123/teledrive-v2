package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q2 pass mark: folder-open list queries are SEARCH USING INDEX on
 * the index that matches the query + sort, never a table SCAN.
 * (Name indexes gain COLLATE NOCASE via MIGRATION_24_25 on upgraded
 * databases, which also removes the ORDER BY temp b-tree; a fresh
 * database carries the BINARY twin Room generates.)
 */
class FolderOpenPlanTest {

    private suspend fun plan(db: TeleDriveDatabase, sql: String): String =
        db.useReaderConnection { transactor ->
            transactor.usePrepared("EXPLAIN QUERY PLAN $sql") { statement ->
                buildString {
                    while (statement.step()) appendLine(statement.getText(3))
                }
            }
        }

    @Test
    fun `children and file page queries search by matching index`() = runBlocking {
        val file = File.createTempFile("teledrive-plan", ".db")
        file.delete()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            // Force creation.
            db.folderDao().allFolders(null)
            val children = plan(
                db,
                "SELECT * FROM folders WHERE parentId IS NULL AND chatId IS 7 " +
                    "AND trashedAt IS NULL AND isHidden = 0 AND isArchived = 0 " +
                    "ORDER BY name COLLATE NOCASE ASC"
            )
            assertTrue(children, children.contains("SEARCH folders USING INDEX"))
            assertTrue(children, children.contains("index_folders_chatId_parentId_trashedAt_isHidden_isArchived_name_id"))
            assertTrue(children, !children.contains("SCAN folders"))

            for ((sort, index) in listOf(
                "name COLLATE NOCASE ASC" to "index_files_chatId_folderId_trashedAt_isHidden_isArchived_name_id",
                "modifiedAt DESC" to "index_files_chatId_folderId_trashedAt_isHidden_isArchived_modifiedAt_id",
                "addedAt DESC" to "index_files_chatId_folderId_trashedAt_isHidden_isArchived_addedAt_id",
                "sizeBytes ASC" to "index_files_chatId_folderId_trashedAt_isHidden_isArchived_sizeBytes_id"
            )) {
                val page = plan(
                    db,
                    "SELECT id, name FROM files WHERE trashedAt IS NULL AND chatId = 7 " +
                        "AND folderId = 'big' AND isHidden = 0 AND isArchived = 0 " +
                        "ORDER BY $sort, id ASC LIMIT 60 OFFSET 0"
                )
                assertTrue(page, page.contains("SEARCH files USING INDEX"))
                assertTrue(page, page.contains(index))
                assertTrue(page, !page.contains("SCAN files"))
                if (!sort.startsWith("name")) {
                    assertTrue(page, !page.contains("USE TEMP B-TREE FOR ORDER BY"))
                }
            }
        } finally {
            db.close()
            file.delete()
        }
    }
}

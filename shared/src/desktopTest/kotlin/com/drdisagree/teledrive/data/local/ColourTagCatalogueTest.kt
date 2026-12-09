package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.repository.TagRepositoryImpl
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemKind
import com.drdisagree.teledrive.domain.model.TagItemRef
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec §3.6's rules, proven against the real catalogue: one colour tag
 * per item, rename propagates to every tagged item, and the gather
 * query returns a colour's items across folders.
 */
class ColourTagCatalogueTest {

    private fun openDatabase(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private fun file(id: String, folderId: String?, name: String, trashedAt: Long? = null) =
        FileEntity(
            id = id,
            folderId = folderId,
            name = name,
            sizeBytes = 10L,
            mimeType = "text/plain",
            category = FileCategory.DOCUMENT,
            localPath = null,
            contentHash = null,
            chatId = 7L,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.NONE,
            trashedAt = trashedAt,
            createdAt = 1L,
            modifiedAt = 1L,
            addedAt = 1L
        )

    private fun folder(id: String, name: String) = FolderEntity(
        id = id,
        chatId = 7L,
        parentId = null,
        name = name,
        createdAt = 1L,
        modifiedAt = 1L
    )

    @Test
    fun `an item wears one tag only - a second colour replaces the first`() = runBlocking {
        val dbFile = File.createTempFile("teledrive-tags", ".db")
        val database = openDatabase(dbFile)
        try {
            val tags = TagRepositoryImpl(database.itemTagDao())
            tags.setTag(TagItemKind.FILE, "f1", TagColour.RED)
            tags.setTag(TagItemKind.FILE, "f1", TagColour.BLUE)

            val all = tags.observeTags().first()
            assertEquals(1, all.size)
            assertEquals(TagColour.BLUE, all[TagItemRef(TagItemKind.FILE, "f1")])
            // The same id as a folder is a different item and stays untagged.
            assertTrue(TagItemRef(TagItemKind.FOLDER, "f1") !in all)
        } finally {
            database.close()
            dbFile.delete()
        }
    }

    @Test
    fun `setting a null colour removes the tag`() = runBlocking {
        val dbFile = File.createTempFile("teledrive-tags", ".db")
        val database = openDatabase(dbFile)
        try {
            val tags = TagRepositoryImpl(database.itemTagDao())
            tags.setTag(TagItemKind.FOLDER, "fld", TagColour.GREEN)
            tags.setTag(TagItemKind.FOLDER, "fld", null)
            assertTrue(tags.observeTags().first().isEmpty())
            assertTrue(tags.observeColourCounts().first().isEmpty())
        } finally {
            database.close()
            dbFile.delete()
        }
    }

    @Test
    fun `gather returns a colours files and folders across folders, trashed excluded`() =
        runBlocking {
            val dbFile = File.createTempFile("teledrive-tags", ".db")
            val database = openDatabase(dbFile)
            try {
                database.folderDao().upsert(folder("fld-a", "Alpha"))
                database.folderDao().upsert(folder("fld-b", "Beta"))
                database.fileDao().upsert(file("f1", "fld-a", "one.txt"))
                database.fileDao().upsert(file("f2", "fld-b", "two.txt"))
                database.fileDao().upsert(file("f3", "fld-b", "three.txt", trashedAt = 5L))
                database.fileDao().upsert(file("f4", "fld-a", "four.txt"))

                val tags = TagRepositoryImpl(database.itemTagDao())
                tags.setTag(TagItemKind.FILE, "f1", TagColour.RED)
                tags.setTag(TagItemKind.FILE, "f2", TagColour.RED)
                tags.setTag(TagItemKind.FILE, "f3", TagColour.RED)
                tags.setTag(TagItemKind.FILE, "f4", TagColour.BLUE)
                tags.setTag(TagItemKind.FOLDER, "fld-b", TagColour.RED)

                assertEquals(
                    listOf("f1", "f2"),
                    tags.observeFilesWithColour(TagColour.RED).first().map { it.id }
                )
                assertEquals(
                    listOf("fld-b"),
                    tags.observeFoldersWithColour(TagColour.RED).first().map { it.id }
                )
                assertEquals(
                    mapOf(TagColour.RED to 4, TagColour.BLUE to 1),
                    tags.observeColourCounts().first()
                )
            } finally {
                database.close()
                dbFile.delete()
            }
        }

    @Test
    fun `renaming a colour reaches every tagged item and blank names are ignored`() =
        runBlocking {
            val dbFile = File.createTempFile("teledrive-tags", ".db")
            val database = openDatabase(dbFile)
            try {
                val tags = TagRepositoryImpl(database.itemTagDao())
                assertEquals("Red", tags.observeColourNames().first()[TagColour.RED])

                tags.renameColour(TagColour.RED, "Urgent")
                assertEquals("Urgent", tags.observeColourNames().first()[TagColour.RED])
                // Untouched colours keep their default names.
                assertEquals("Blue", tags.observeColourNames().first()[TagColour.BLUE])

                tags.renameColour(TagColour.RED, "   ")
                assertEquals("Urgent", tags.observeColourNames().first()[TagColour.RED])
            } finally {
                database.close()
                dbFile.delete()
            }
        }
}

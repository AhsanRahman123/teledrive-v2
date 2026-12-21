package com.drdisagree.teledrive.presentation.trash

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TrashItem
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guardian F2: the trash's mixed selection set partitions into
 * file/folder ids for the trashed Properties + live-total queries,
 * nested (expanded-child) selections included.
 */
class TrashSelectionPartitionTest {

    private fun fileItem(id: String) = TrashItem.File(
        DriveFile(
            id = id,
            folderId = null,
            name = id,
            sizeBytes = 10,
            mimeType = "video/mp4",
            category = FileCategory.VIDEO,
            localPath = null,
            contentHash = null,
            chatId = -1001,
            messageId = 7,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.BACKED_UP,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            isAvailableOffline = false,
            isEncrypted = false,
            width = null,
            height = null,
            durationMs = null,
            trashedAt = 5L,
            createdAt = 0,
            modifiedAt = 0,
            addedAt = 0
        )
    )

    private fun folderItem(id: String) = TrashItem.Folder(
        DriveFolder(
            id = id,
            parentId = null,
            name = id,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            trashedAt = 5L,
            createdAt = 0,
            modifiedAt = 0
        )
    )

    @Test
    fun `mixed selection partitions files folders and nested children`() {
        val known = listOf(
            fileItem("loose"),
            folderItem("root"),
            // Expanded children ride in the known set too.
            fileItem("nestedFile"),
            folderItem("nestedFolder"),
            fileItem("unselected")
        )
        val (fileIds, folderIds) = partitionTrashSelection(
            setOf("loose", "root", "nestedFile", "nestedFolder"),
            known
        )
        assertEquals(setOf("loose", "nestedFile"), fileIds.toSet())
        assertEquals(setOf("root", "nestedFolder"), folderIds.toSet())
    }

    @Test
    fun `unknown id counts as file id and empty stays empty`() {
        val (fileIds, folderIds) = partitionTrashSelection(
            setOf("gone"), listOf(folderItem("root"))
        )
        assertEquals(listOf("gone"), fileIds)
        assertEquals(emptyList<String>(), folderIds)
        val (noFiles, noFolders) = partitionTrashSelection(
            emptySet(), listOf(fileItem("a"), folderItem("b"))
        )
        assertEquals(emptyList<String>(), noFiles)
        assertEquals(emptyList<String>(), noFolders)
    }
}

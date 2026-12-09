package com.drdisagree.teledrive.desktop.ui.image

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The folder-scope rule (spec Part 5, §0.6): the viewer's filmstrip,
 * prev/next and slideshow see exactly the images of the sequence the viewer
 * was opened from — in its order, with nothing from anywhere else.
 */
class FolderImageScopeTest {

    private fun file(id: String, mimeType: String, category: FileCategory) = DriveFile(
        id = id,
        folderId = "folder-a",
        name = id,
        sizeBytes = 100,
        mimeType = mimeType,
        category = category,
        localPath = null,
        contentHash = null,
        chatId = 1L,
        messageId = 1L,
        remoteFileId = null,
        remoteUniqueId = null,
        backupState = BackupState.BACKED_UP,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isEncrypted = false,
        width = null,
        height = null,
        durationMs = null,
        trashedAt = null,
        createdAt = 0,
        modifiedAt = 0,
        addedAt = 0
    )

    @Test
    fun scopeKeepsOnlyImagesInSequenceOrder() {
        val sequence = listOf(
            file("clip", "video/mp4", FileCategory.VIDEO),
            file("first", "image/jpeg", FileCategory.IMAGE),
            file("song", "audio/mpeg", FileCategory.AUDIO),
            file("second", "image/png", FileCategory.IMAGE),
            file("notes", "text/plain", FileCategory.DOCUMENT),
            file("third", "image/webp", FileCategory.IMAGE)
        )
        val images = FolderImageScope.imagesIn(sequence)
        assertEquals(listOf("first", "second", "third"), images.map { it.id })
        assertEquals(0, FolderImageScope.indexOf(images, "first"))
        assertEquals(2, FolderImageScope.indexOf(images, "third"))
        // A file of the folder that is not an image is not in the image scope.
        assertEquals(-1, FolderImageScope.indexOf(images, "clip"))
    }

    @Test
    fun aFolderWithoutImagesScopesToNothing() {
        val sequence = listOf(file("clip", "video/mp4", FileCategory.VIDEO))
        assertEquals(emptyList<DriveFile>(), FolderImageScope.imagesIn(sequence))
    }
}

package com.drdisagree.teledrive.presentation.components

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** 2.1.9: pill is number-only; type word lives on the icon. */
class ThumbnailPillSpecTest {

    private fun file(
        name: String,
        mime: String,
        category: FileCategory,
        durationMs: Long? = null
    ) = DriveFile(
        id = "1", folderId = null, name = name, sizeBytes = 10,
        mimeType = mime, category = category, localPath = null,
        contentHash = null, chatId = null, messageId = null,
        remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.NONE, isHidden = false,
        isArchived = false, isFavorite = false, isEncrypted = false,
        width = null, height = null, durationMs = durationMs,
        trashedAt = null, createdAt = 0, modifiedAt = 0, addedAt = 0
    )

    @Test
    fun `document pill is number only at every tile size`() {
        val html = file("page.html", "text/html", FileCategory.DOCUMENT)
        for (tile in listOf(40f, 64f, 120f, 200f)) {
            assertEquals(
                "7",
                thumbnailPillSpec(7, html, tile, realThumbnail = false).text
            )
            assertEquals(
                "7",
                thumbnailPillSpec(7, html, tile, realThumbnail = true).text
            )
        }
    }

    @Test
    fun `video pill keeps duration without kind word`() {
        val video = file(
            "clip.mp4", "video/mp4", FileCategory.VIDEO,
            durationMs = 65_000
        )
        val spec = thumbnailPillSpec(3, video, 120f, realThumbnail = true)
        assertFalse(spec.text.contains("Video"))
        assertEquals("3 · 1:05", spec.text)
    }
}

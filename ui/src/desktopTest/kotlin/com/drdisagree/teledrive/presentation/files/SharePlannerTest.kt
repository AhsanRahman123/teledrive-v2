package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharePlannerTest {

    private fun file(
        name: String,
        localPath: String? = null,
        chatId: Long? = null,
        messageId: Long? = null
    ) = DriveFile(
        id = name,
        folderId = null,
        name = name,
        sizeBytes = 10,
        mimeType = "video/mp4",
        category = FileCategory.VIDEO,
        localPath = localPath,
        contentHash = null,
        chatId = chatId,
        messageId = messageId,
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
    fun `two videos without local copies share as links, never nothing`() {
        val plan = planShare(
            listOf(
                file("a.mp4", chatId = -1001234567890L, messageId = 41),
                file("b.mp4", chatId = -1001234567890L, messageId = 42)
            )
        )
        assertTrue(plan.localPaths.isEmpty())
        assertEquals(2, plan.links.size)
        assertTrue(plan.leftOutNames.isEmpty())
    }

    @Test
    fun `existing local file shares as file, missing path falls back to link`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val plan = planShare(
                listOf(
                    file("real.mp4", localPath = real.absolutePath),
                    file(
                        "gone.mp4",
                        localPath = "/nonexistent/gone.mp4",
                        chatId = -1001234567890L,
                        messageId = 7
                    ),
                    file("orphan.mp4")
                )
            )
            assertEquals(listOf(real.absolutePath), plan.localPaths)
            assertEquals(1, plan.links.size)
            assertEquals(listOf("orphan.mp4"), plan.leftOutNames)
        } finally {
            real.delete()
        }
    }

    @Test
    fun `mixed folder and file selection shares each file once`() {
        val inside = file("inside.mp4", chatId = -1001234567890L, messageId = 9)
        val plan = planShare(listOf(inside, inside, file("other.mp4", chatId = -1001234567890L, messageId = 10)))
        assertEquals(2, plan.links.size)
        assertEquals(plan.links.distinct(), plan.links)
    }
}

class LinkPlanTest {
    private fun file(name: String, chatId: Long? = null, messageId: Long? = null) = DriveFile(
        id = name, folderId = null, name = name, sizeBytes = 10,
        mimeType = "video/mp4", category = FileCategory.VIDEO, localPath = null,
        contentHash = null, chatId = chatId, messageId = messageId,
        remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.BACKED_UP, isHidden = false, isArchived = false,
        isFavorite = false, isEncrypted = false, width = null, height = null,
        durationMs = null, trashedAt = null, createdAt = 0, modifiedAt = 0, addedAt = 0
    )

    @Test
    fun `copy links dedupes and names left-outs, never refuses all`() {
        val a = file("a.mp4", chatId = -1001234567890L, messageId = 41)
        val plan = planLinks(
            listOf(a, a, file("b.mp4", chatId = -1001234567890L, messageId = 42), file("c.mp4"))
        )
        assertEquals(2, plan.links.size)
        assertEquals(listOf("c.mp4"), plan.leftOutNames)
        assertEquals(plan.links.joinToString("\n"), plan.text)
        assertTrue(planLinks(listOf(file("x.mp4"))).isEmpty)
    }
}

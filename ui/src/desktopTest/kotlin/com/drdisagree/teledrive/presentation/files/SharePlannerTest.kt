package com.drdisagree.teledrive.presentation.files

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 3 (D05/D30/D31): Share ALWAYS copies the link, on every
 * surface. A local copy never wins over the link, links are never
 * dropped because another file is local, and the left-out count
 * names only files that truly have no link. Copying the local
 * files themselves is the separate, exactly-labelled "Copy files"
 * action ([planCopyFiles]).
 */
class SharePlannerTest {

    private fun file(
        name: String,
        localPath: String? = null,
        chatId: Long? = null,
        messageId: Long? = null,
        trashedAt: Long? = null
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
        trashedAt = trashedAt,
        createdAt = 0,
        modifiedAt = 0,
        addedAt = 0
    )

    private val chat = -1001234567890L

    @Test
    fun `remote-only selection shares every link`() {
        val plan = planShare(
            listOf(
                file("a.mp4", chatId = chat, messageId = 41),
                file("b.mp4", chatId = chat, messageId = 42)
            )
        )
        assertEquals(2, plan.links.size)
        assertTrue(plan.leftOutNames.isEmpty())
        assertEquals(plan.links.joinToString("\n"), plan.text)
    }

    @Test
    fun `local copy never wins over the link`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val plan = planShare(
                listOf(
                    file(
                        "real.mp4",
                        localPath = real.absolutePath,
                        chatId = chat,
                        messageId = 7
                    )
                )
            )
            assertEquals(1, plan.links.size)
            assertTrue(plan.leftOutNames.isEmpty())
        } finally {
            real.delete()
        }
    }

    @Test
    fun `mixed local and remote selection drops no link`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val plan = planShare(
                listOf(
                    file(
                        "local.mp4",
                        localPath = real.absolutePath,
                        chatId = chat,
                        messageId = 1
                    ),
                    file("remote.mp4", chatId = chat, messageId = 2),
                    file("gone.mp4", localPath = "/nonexistent/gone.mp4", chatId = chat, messageId = 3)
                )
            )
            assertEquals(3, plan.links.size)
            assertTrue(plan.leftOutNames.isEmpty())
        } finally {
            real.delete()
        }
    }

    @Test
    fun `left-out count names only files truly without a link`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val plan = planShare(
                listOf(
                    file("linked.mp4", chatId = chat, messageId = 1),
                    // Local copy but no link yet: Share cannot link
                    // it, so it is honestly left out — and only it.
                    file("local-only.mp4", localPath = real.absolutePath),
                    file("orphan.mp4")
                )
            )
            assertEquals(1, plan.links.size)
            assertEquals(listOf("local-only.mp4", "orphan.mp4"), plan.leftOutNames)
        } finally {
            real.delete()
        }
    }

    @Test
    fun `local-only selection with no links shares nothing and says so`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val plan = planShare(
                listOf(file("only.mp4", localPath = real.absolutePath))
            )
            assertTrue(plan.isEmpty)
            assertEquals(listOf("only.mp4"), plan.leftOutNames)
        } finally {
            real.delete()
        }
    }

    @Test
    fun `trashed file shares its link like any other`() {
        val plan = planShare(
            listOf(file("trashed.mp4", chatId = chat, messageId = 9, trashedAt = 123L))
        )
        assertEquals(1, plan.links.size)
        assertTrue(plan.leftOutNames.isEmpty())
    }

    @Test
    fun `folder expansion naming a file twice shares it once`() {
        val inside = file("inside.mp4", chatId = chat, messageId = 9)
        val plan = planShare(
            listOf(inside, inside, file("other.mp4", chatId = chat, messageId = 10))
        )
        assertEquals(2, plan.links.size)
        assertEquals(plan.links.distinct(), plan.links)
    }

    @Test
    fun `share and copy links agree on every composition`() {
        val real = File.createTempFile("share-plan", ".mp4")
        try {
            val files = listOf(
                file("a.mp4", localPath = real.absolutePath, chatId = chat, messageId = 1),
                file("b.mp4", chatId = chat, messageId = 2),
                file("c.mp4", localPath = real.absolutePath)
            )
            assertEquals(planLinks(files), planShare(files))
        } finally {
            real.delete()
        }
    }
}

class CopyFilesPlanTest {

    private fun file(
        name: String,
        localPath: String? = null,
        chatId: Long? = null,
        messageId: Long? = null
    ) = DriveFile(
        id = name, folderId = null, name = name, sizeBytes = 10,
        mimeType = "video/mp4", category = FileCategory.VIDEO, localPath = localPath,
        contentHash = null, chatId = chatId, messageId = messageId,
        remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.BACKED_UP, isHidden = false, isArchived = false,
        isFavorite = false, isEncrypted = false, width = null, height = null,
        durationMs = null, trashedAt = null, createdAt = 0, modifiedAt = 0, addedAt = 0
    )

    @Test
    fun `copy files takes existing local copies only, left-outs honest`() {
        val real = File.createTempFile("copy-files", ".mp4")
        try {
            val plan = planCopyFiles(
                listOf(
                    file("real.mp4", localPath = real.absolutePath, chatId = -1001234567890L, messageId = 1),
                    file("remote.mp4", chatId = -1001234567890L, messageId = 2),
                    file("gone.mp4", localPath = "/nonexistent/gone.mp4")
                )
            )
            assertEquals(listOf(real.absolutePath), plan.localPaths)
            assertEquals(listOf("remote.mp4", "gone.mp4"), plan.leftOutNames)
            assertEquals("video/mp4", plan.mimeType)
        } finally {
            real.delete()
        }
    }

    @Test
    fun `copy files with no local copy is empty, never a link fallback`() {
        val plan = planCopyFiles(
            listOf(file("remote.mp4", chatId = -1001234567890L, messageId = 2))
        )
        assertTrue(plan.isEmpty)
        assertEquals(listOf("remote.mp4"), plan.leftOutNames)
    }

    @Test
    fun `copy files dedupes folder expansion`() {
        val real = File.createTempFile("copy-files", ".mp4")
        try {
            val inside = file("inside.mp4", localPath = real.absolutePath)
            val plan = planCopyFiles(listOf(inside, inside))
            assertEquals(listOf(real.absolutePath), plan.localPaths)
            assertTrue(plan.leftOutNames.isEmpty())
        } finally {
            real.delete()
        }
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

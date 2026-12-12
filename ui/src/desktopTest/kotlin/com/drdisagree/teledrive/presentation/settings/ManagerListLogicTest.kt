package com.drdisagree.teledrive.presentation.settings

import com.drdisagree.teledrive.domain.model.ThumbnailPolicy
import com.drdisagree.teledrive.domain.repository.StorageExplorerEntry
import com.drdisagree.teledrive.domain.repository.StorageExplorerRoot
import com.drdisagree.teledrive.domain.repository.ThumbnailFolderUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailQueueItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Field test B3-B8: manager sort/filter must change the visible list. */
class ManagerListLogicTest {

    private fun root(
        id: String,
        category: String,
        size: Long,
        canDeleteContents: Boolean = false,
        modified: Long = 0L
    ) = StorageExplorerRoot(
        id = id, name = id, path = "/$id", category = category,
        exists = true, isDirectory = true, sizeBytes = size,
        fileCount = 1, directoryCount = 0,
        canDeleteContents = canDeleteContents, lastModifiedAt = modified
    )

    private val roots = listOf(
        root("App data", "App data", 8_300, modified = 10),
        root("App cache", "Cache", 545, canDeleteContents = true, modified = 30),
        root("Telegram downloaded files", "Telegram", 7_700, modified = 20),
        root("Thumbnail cache", "Cache", 21, canDeleteContents = true, modified = 40)
    )

    @Test
    fun `storage locations respond to cache only and can delete`() {
        assertEquals(
            listOf("App cache", "Thumbnail cache"),
            storageRootsVisible(roots, "CACHE", "LARGEST", "").map { it.id }
        )
        assertEquals(
            listOf("App cache", "Thumbnail cache"),
            storageRootsVisible(roots, "DELETABLE", "LARGEST", "").map { it.id }
        )
        assertEquals(4, storageRootsVisible(roots, "ALL", "LARGEST", "").size)
    }

    @Test
    fun `storage locations respond to sort and search`() {
        assertEquals(
            listOf("Thumbnail cache", "App cache", "Telegram downloaded files", "App data"),
            storageRootsVisible(roots, "ALL", "SMALLEST", "").map { it.id }
        )
        assertEquals(
            listOf("Thumbnail cache", "App cache", "Telegram downloaded files", "App data"),
            storageRootsVisible(roots, "ALL", "NEWEST", "").map { it.id }
        )
        assertEquals(
            listOf("Thumbnail cache"),
            storageRootsVisible(roots, "ALL", "LARGEST", "thumbnail").map { it.id }
        )
    }

    private fun entry(path: String, size: Long, canDelete: Boolean, category: String = "Cache") =
        StorageExplorerEntry(
            path = path, rootId = "CACHE", parentPath = "/cache",
            name = path.substringAfterLast('/'), category = category,
            sizeBytes = size, lastModifiedAt = size, isDirectory = false,
            canDelete = canDelete
        )

    @Test
    fun `storage items filter sort and honest total`() {
        val entries = listOf(
            entry("/cache/big.bin", 900, canDelete = true),
            entry("/cache/small.bin", 10, canDelete = true),
            entry("/cache/keep.db", 500, canDelete = false, category = "App data")
        )
        val deletable = storageEntriesVisible(
            entries, rootId = null, currentPath = null,
            filter = "DELETABLE", sort = "SMALLEST", query = ""
        )
        assertEquals(listOf("small.bin", "big.bin"), deletable.first.map { it.name })
        assertEquals(2, deletable.second)

        val capped = storageEntriesVisible(
            entries, rootId = null, currentPath = null,
            filter = "ALL", sort = "LARGEST", query = "", limit = 1
        )
        assertEquals(1, capped.first.size)
        assertEquals(3, capped.second)
    }

    private fun folder(name: String, generated: Int, missing: Int, bytes: Long) =
        ThumbnailFolderUsage(
            id = name, name = name, parentId = null, totalBytes = bytes,
            cachedFiles = generated, directBytes = bytes,
            directCachedFiles = generated,
            eligibleFiles = generated + missing,
            generatedFiles = generated, missingFiles = missing,
            policy = ThumbnailPolicy.INHERIT
        )

    @Test
    fun `thumbnail folders respond to generated missing and sorts`() {
        val folders = listOf(
            folder("aaa", generated = 0, missing = 4029, bytes = 0),
            folder("1234", generated = 10, missing = 527, bytes = 5_000),
            folder("insta", generated = 82, missing = 0, bytes = 9_000)
        )
        assertEquals(
            listOf("insta", "1234"),
            thumbnailFoldersVisible(folders, "GENERATED", "MOST_GENERATED").map { it.id }
        )
        assertEquals(
            listOf("aaa", "1234"),
            thumbnailFoldersVisible(folders, "MISSING", "MOST_MISSING").map { it.id }
        )
        assertEquals(
            listOf("aaa", "1234", "insta"),
            thumbnailFoldersVisible(folders, "ALL", "CACHE_SMALLEST").map { it.id }
        )
    }

    @Test
    fun `queue row state is honest`() {
        fun item(attempts: Int, queuedAt: Long, paused: Boolean = false) =
            ThumbnailQueueItem(
                fileId = "f", name = "f.jpg", mimeType = "image/jpeg",
                fileSizeBytes = 10, queuedAt = queuedAt, attempts = attempts,
                isForced = true, isPaused = paused
            )
        assertEquals("Generating now", queueRowState(item(0, 0), "f", now = 1_000))
        assertEquals("Waiting", queueRowState(item(0, 0), "other", now = 1_000))
        assertEquals("Paused", queueRowState(item(0, 0, paused = true), null, now = 1_000))
        assertEquals(
            "Failed after 5 attempts — Retry to try again",
            queueRowState(item(5, 0), null, now = 1_000)
        )
        assertEquals(
            "Attempt 2 failed — waiting to retry",
            queueRowState(item(2, 5_000), null, now = 1_000)
        )
    }

    @Test
    fun `selection count is explained when folders are ticked`() {
        // 2.1.2: "134 selected" while visible rows were unchecked.
        assertEquals(
            "2 rows you ticked here + 132 items inside the folders " +
                "and locations you ticked",
            managerSelectionBreakdown(134, selectedVisibleRows = 2, selectedInsideFolders = 132)
        )
        assertNull(managerSelectionBreakdown(3, 3, 0))
        assertNull(managerSelectionBreakdown(0, 0, 0))
    }

    @Test
    fun `queue labels are plain and honest`() {
        assertNull(queueAttemptsLabel(0))
        assertEquals("Attempts: 2", queueAttemptsLabel(2))
        // A folder really can be named %NEW%; say where the file
        // lives instead of showing a bare mystery label.
        assertEquals("in %NEW%", queueFolderLabel("%NEW%"))
        assertNull(queueFolderLabel(""))
        assertNull(queueFolderLabel(null))
    }

    @Test
    fun `rate only when measured`() {
        assertNull(thumbnailsPerMinute(done = 0, elapsedMs = 60_000))
        assertNull(thumbnailsPerMinute(done = 5, elapsedMs = 0))
        assertEquals(30.0, thumbnailsPerMinute(done = 15, elapsedMs = 30_000)!!, 0.001)
    }
}

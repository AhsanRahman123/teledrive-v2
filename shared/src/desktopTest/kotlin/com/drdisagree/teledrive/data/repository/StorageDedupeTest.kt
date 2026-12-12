package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.domain.repository.StorageExplorerEntry
import com.drdisagree.teledrive.domain.repository.StorageExplorerRoot
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Storage Explorer duplicates (2.1.2 managers test): overlapping
 * roots each walked the same paths, so All files repeated rows.
 */
class StorageDedupeTest {

    private fun root(id: String, path: String) = StorageExplorerRoot(
        id = id, name = id, path = path, category = "Cache",
        exists = true, isDirectory = true, sizeBytes = 0,
        fileCount = 0, directoryCount = 0, canDeleteContents = false
    )

    private fun entry(path: String, rootId: String, canDelete: Boolean) =
        StorageExplorerEntry(
            path = path, rootId = rootId,
            parentPath = path.substringBeforeLast('/'),
            name = path.substringAfterLast('/'), category = "Cache",
            sizeBytes = 10, lastModifiedAt = 0, isDirectory = false,
            canDelete = canDelete
        )

    @Test
    fun `one row per path, deletable and most specific root wins`() {
        val roots = listOf(
            root("APP_DATA", "/data"),
            root("APP_CACHE", "/data/cache"),
            root("THUMBNAILS", "/data/cache/thumbs")
        )
        val entries = listOf(
            entry("/data/cache/temp.bin", "APP_DATA", canDelete = false),
            entry("/data/cache/temp.bin", "APP_CACHE", canDelete = true),
            entry("/data/cache/thumbs/a.jpg", "APP_DATA", canDelete = false),
            entry("/data/cache/thumbs/a.jpg", "APP_CACHE", canDelete = true),
            entry("/data/cache/thumbs/a.jpg", "THUMBNAILS", canDelete = true),
            entry("/data/settings.db", "APP_DATA", canDelete = false)
        )
        val deduped = dedupeStorageEntries(entries, roots)
        assertEquals(3, deduped.size)
        val byPath = deduped.associateBy { it.path }
        assertEquals("APP_CACHE", byPath["/data/cache/temp.bin"]?.rootId)
        assertEquals(true, byPath["/data/cache/temp.bin"]?.canDelete)
        assertEquals("THUMBNAILS", byPath["/data/cache/thumbs/a.jpg"]?.rootId)
        assertEquals(false, byPath["/data/settings.db"]?.canDelete)
    }
}

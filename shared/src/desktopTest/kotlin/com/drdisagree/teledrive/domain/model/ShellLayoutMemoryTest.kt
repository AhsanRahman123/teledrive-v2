package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One layout mechanism (field test #5): a global default plus a
 * per-place memory keyed by place — folder, collection, gallery —
 * so changing the default holds everywhere not overridden, and a
 * place the user adjusted keeps its own layout.
 */
class ShellLayoutMemoryTest {

    private val prefs = UserPreferences(
        viewMode = ViewMode.DETAILS,
        gridSize = 4,
        sortField = FileSortField.SIZE,
        sortDirection = SortDirection.DESCENDING
    )

    @Test
    fun `collection without memory follows the global default`() {
        val resolved = FolderViewMemory.resolveKey("", "collection:VIDEOS", prefs)
        assertEquals(ViewMode.DETAILS, resolved.viewMode)
        assertEquals(FileSortField.SIZE, resolved.sortField)
    }

    @Test
    fun `collection memory overrides the default and survives a default change`() {
        val own = FolderViewState(
            viewMode = ViewMode.GRID,
            gridSize = 3,
            sortField = FileSortField.NAME,
            sortDirection = SortDirection.ASCENDING
        )
        val encoded = FolderViewMemory.withEntryKey("", "collection:VIDEOS", own)
        val changedDefault = prefs.copy(viewMode = ViewMode.LIST)
        assertEquals(own, FolderViewMemory.resolveKey(encoded, "collection:VIDEOS", changedDefault))
        // A place never adjusted follows the new default.
        assertEquals(
            ViewMode.LIST,
            FolderViewMemory.resolveKey(encoded, "collection:DOCUMENTS", changedDefault).viewMode
        )
        assertEquals(
            ViewMode.LIST,
            FolderViewMemory.resolve(encoded, "folder-9", changedDefault).viewMode
        )
    }

    @Test
    fun `gallery key does not collide with a folder id`() {
        val own = FolderViewState(
            viewMode = ViewMode.LIST,
            gridSize = 2,
            sortField = FileSortField.DATE_ADDED,
            sortDirection = SortDirection.DESCENDING
        )
        val encoded = FolderViewMemory.withEntryKey("", FolderViewMemory.GALLERY_KEY, own)
        assertEquals(own, FolderViewMemory.resolveKey(encoded, FolderViewMemory.GALLERY_KEY, prefs))
        assertEquals(
            ViewMode.DETAILS,
            FolderViewMemory.resolve(encoded, "gallery", prefs).viewMode
        )
    }

    @Test
    fun `subtype filters exist for every category section`() {
        for (category in FileCategory.entries) {
            assertTrue(
                "no subtypes for $category",
                SubtypeFilters.forCategory(category).isNotEmpty()
            )
        }
        val documents = SubtypeFilters.forCategory(FileCategory.DOCUMENT)
        assertTrue(documents.any { "pdf" in it.extensions })
        assertTrue(documents.any { "html" in it.extensions })
        val other = SubtypeFilters.forCategory(FileCategory.OTHER)
        assertTrue(other.any { "apk" in it.extensions })
        val archives = SubtypeFilters.forCategory(FileCategory.ARCHIVE)
        assertTrue(archives.any { "zip" in it.extensions })
        assertTrue(archives.any { "7z" in it.extensions })
    }
}

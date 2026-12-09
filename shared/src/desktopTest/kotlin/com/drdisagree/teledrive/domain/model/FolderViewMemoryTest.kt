package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderViewMemoryTest {

    private val prefs = UserPreferences(
        viewMode = ViewMode.GRID,
        gridSize = 3,
        sortField = FileSortField.NAME,
        sortDirection = SortDirection.ASCENDING
    )

    @Test
    fun `unremembered folder resolves to the global default`() {
        val resolved = FolderViewMemory.resolve("", "folder-1", prefs)
        assertEquals(ViewMode.GRID, resolved.viewMode)
        assertEquals(FileSortField.NAME, resolved.sortField)
        assertEquals(0, resolved.scrollIndex)
    }

    @Test
    fun `remembered folder resolves to its own state, others keep the default`() {
        val state = FolderViewState(
            viewMode = ViewMode.LIST,
            gridSize = 5,
            sortField = FileSortField.SIZE,
            sortDirection = SortDirection.DESCENDING,
            scrollIndex = 42,
            scrollOffset = 17
        )
        val encoded = FolderViewMemory.withEntry("", "folder-1", state)
        assertEquals(state, FolderViewMemory.resolve(encoded, "folder-1", prefs))
        assertEquals(
            FileSortField.NAME,
            FolderViewMemory.resolve(encoded, "folder-2", prefs).sortField
        )
    }

    @Test
    fun `root folder uses the root key`() {
        val state = FolderViewState(
            viewMode = ViewMode.LIST,
            gridSize = 3,
            sortField = FileSortField.DATE_MODIFIED,
            sortDirection = SortDirection.DESCENDING
        )
        val encoded = FolderViewMemory.withEntry("", null, state)
        assertEquals(state, FolderViewMemory.entry(encoded, null))
        assertNull(FolderViewMemory.entry(encoded, "folder-1"))
    }

    @Test
    fun `scroll updates preserve the remembered view and sort`() {
        val state = FolderViewState(
            viewMode = ViewMode.LIST,
            gridSize = 4,
            sortField = FileSortField.SIZE,
            sortDirection = SortDirection.DESCENDING
        )
        var encoded = FolderViewMemory.withEntry("", "f", state)
        encoded = FolderViewMemory.withScroll(encoded, "f", 9, 3, prefs)
        val resolved = FolderViewMemory.resolve(encoded, "f", prefs)
        assertEquals(ViewMode.LIST, resolved.viewMode)
        assertEquals(FileSortField.SIZE, resolved.sortField)
        assertEquals(9, resolved.scrollIndex)
        assertEquals(3, resolved.scrollOffset)
    }

    @Test
    fun `malformed lines are skipped, never fatal`() {
        val good = FolderViewMemory.withEntry(
            "",
            "good",
            FolderViewState(ViewMode.GRID, 3, FileSortField.NAME, SortDirection.ASCENDING)
        )
        val corrupted = "garbage line\n" + good + "\nbad\tNOPE\tX\tY\tZ\t1\t2\n"
        val decoded = FolderViewMemory.decode(corrupted)
        assertEquals(1, decoded.size)
        assertEquals(ViewMode.GRID, decoded["good"]?.viewMode)
    }

    @Test
    fun `encode decode round trip holds several folders`() {
        val map = mapOf(
            "a" to FolderViewState(ViewMode.GRID, 3, FileSortField.NAME, SortDirection.ASCENDING, 1, 2),
            "b" to FolderViewState(ViewMode.LIST, 6, FileSortField.TYPE, SortDirection.DESCENDING, 0, 0)
        )
        assertEquals(map, FolderViewMemory.decode(FolderViewMemory.encode(map)))
    }
}

package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Files per-layout zoom isolation (his explicit spec): Details,
 * List and Grid each keep their own zoom; zooming one never
 * changes another and never switches the layout itself.
 */
class LayoutZoomIsolationTest {

    private fun state(mode: ViewMode) = FolderViewState(
        viewMode = mode,
        gridSize = 4,
        sortField = FileSortField.NAME,
        sortDirection = SortDirection.ASCENDING
    )

    @Test
    fun zoomingListLeavesGridAndDetailsAlone() {
        var s = state(ViewMode.LIST)
        repeat(3) { s = s.withLayoutZoom(zoomIn = true) }
        assertEquals(ViewMode.LIST, s.viewMode)
        assertEquals(4, s.gridSize)
        assertEquals(1f, s.detailsZoom, 0f)
        assertEquals(s.listZoom, s.layoutZoom, 0f)
        assertTrue(s.listZoom > 1f)
    }

    @Test
    fun zoomingDetailsLeavesListAndGridAlone() {
        var s = state(ViewMode.DETAILS).copy(listZoom = 1.5f)
        repeat(2) { s = s.withLayoutZoom(zoomIn = false) }
        assertEquals(ViewMode.DETAILS, s.viewMode)
        assertEquals(4, s.gridSize)
        assertEquals(1.5f, s.listZoom, 0f)
        assertTrue(s.detailsZoom < 1f)
    }

    @Test
    fun zoomingGridChangesColumnsOnlyAndNeverSwitchesLayout() {
        var s = state(ViewMode.GRID).copy(listZoom = 1.5f, detailsZoom = 0.8f)
        repeat(20) { s = s.withLayoutZoom(zoomIn = false) }
        assertEquals(ViewMode.GRID, s.viewMode)
        assertEquals(FolderViewState.MAX_LAYOUT_GRID_COLUMNS, s.gridSize)
        assertEquals(1.5f, s.listZoom, 0f)
        assertEquals(0.8f, s.detailsZoom, 0f)
        repeat(30) { s = s.withLayoutZoom(zoomIn = true) }
        assertEquals(ViewMode.GRID, s.viewMode)
        assertEquals(FolderViewState.MIN_LAYOUT_GRID_COLUMNS, s.gridSize)
    }

    @Test
    fun zoomClampsAndRoundTripsThroughMemory() {
        var s = state(ViewMode.LIST)
        repeat(30) { s = s.withLayoutZoom(zoomIn = true) }
        assertEquals(FolderViewState.MAX_LIST_ZOOM, s.listZoom, 0f)
        val encoded = FolderViewMemory.withEntry("", "folder-1", s)
        val restored = FolderViewMemory.entry(encoded, "folder-1")
        assertEquals(s, restored)
        // Old 9-field lines still decode with zoom at 1.
        val legacy = listOf(
            "folder-2", "LIST", "3", "NAME", "ASCENDING", "0", "0", "", "true"
        ).joinToString("\t")
        val legacyState = FolderViewMemory.entry(legacy, "folder-2")
        assertEquals(1f, legacyState?.listZoom ?: -1f, 0f)
        assertEquals(1f, legacyState?.detailsZoom ?: -1f, 0f)
    }

    private fun assertTrue(value: Boolean) =
        org.junit.Assert.assertTrue(value)

    @Test
    fun `details zoom caps before columns clip`() {
        var s = state(ViewMode.DETAILS)
        repeat(30) { s = s.withLayoutZoom(zoomIn = true) }
        assertEquals(FolderViewState.MAX_DETAILS_ZOOM, s.detailsZoom, 0f)
        assertEquals(1f, s.listZoom, 0f)
    }

    @Test
    fun `collection and gallery keys keep per-layout zoom too`() {
        // Bug hunt: Collections/Gallery still used the old
        // layout-switching zoom; their memory keys must round-trip
        // list/details zoom like Files folders do.
        val zoomed = state(ViewMode.LIST).copy(listZoom = 1.4f, detailsZoom = 0.8f)
        for (key in listOf(
            FolderViewMemory.collectionKey("FAVORITES"),
            FolderViewMemory.GALLERY_KEY
        )) {
            val encoded = FolderViewMemory.withEntryKey("", key, zoomed)
            assertEquals(zoomed, FolderViewMemory.entryKey(encoded, key))
        }
    }
}

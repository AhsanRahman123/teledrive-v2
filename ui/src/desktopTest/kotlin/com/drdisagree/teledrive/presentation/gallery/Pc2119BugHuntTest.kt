package com.drdisagree.teledrive.presentation.gallery

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.toRoute
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.navigation.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bug-hunt HIGHs H4/H5 (PC 2.1.19): Albums hidden scope, route-key
 * collision, global Gallery Audio search. Failing checks first.
 */
class Pc2119BugHuntTest {

    @Test
    fun `hidden shown only inside explicitly opened hidden folder`() {
        // Normal album/audio folder: hidden+archived stay out (H4 blanket).
        val normal = galleryFolderVisibility(
            folderScoped = true, folderHidden = false,
            folderArchived = false, title = "Holidays",
            globalAudioSearch = false
        )
        assertFalse(normal.showHidden)
        assertFalse(normal.showArchived)
        // Explicitly opened hidden/dot folder: its contents show.
        assertTrue(
            galleryFolderVisibility(
                folderScoped = true, folderHidden = true,
                folderArchived = false, title = ".adult",
                globalAudioSearch = false
            ).showHidden
        )
        assertTrue(
            galleryFolderVisibility(
                folderScoped = true, folderHidden = false,
                folderArchived = false, title = ".adult",
                globalAudioSearch = false
            ).showHidden
        )
        // Archived only when the opened folder itself is archived.
        val archived = galleryFolderVisibility(
            folderScoped = true, folderHidden = false,
            folderArchived = true, title = "Old",
            globalAudioSearch = false
        )
        assertFalse(archived.showHidden)
        assertTrue(archived.showArchived)
        // Root lists and global search never show hidden/archived.
        val root = galleryFolderVisibility(
            folderScoped = false, folderHidden = true,
            folderArchived = true, title = ".adult",
            globalAudioSearch = false
        )
        assertFalse(root.showHidden)
        assertFalse(root.showArchived)
        val search = galleryFolderVisibility(
            folderScoped = true, folderHidden = true,
            folderArchived = true, title = ".adult",
            globalAudioSearch = true
        )
        assertFalse(search.showHidden)
        assertFalse(search.showArchived)
    }

    @Test
    fun `audio folder route keys cannot parse as album route`() {
        val audioHandle = SavedStateHandle(
            mapOf("audioFolderId" to "f1", "audioTitle" to "Rock")
        )
        val audio = audioHandle.toRoute<Route.GalleryAudioFolder>()
        assertEquals("f1", audio.audioFolderId)
        assertEquals("Rock", audio.audioTitle)
        // The album route must NOT parse from audio keys (H5 collision:
        // both routes used folderId/title, so each parsed as the other).
        assertNull(
            runCatching { audioHandle.toRoute<Route.GalleryAlbum>() }
                .getOrNull()
        )
        val albumHandle = SavedStateHandle(
            mapOf("folderId" to "f2", "title" to "Holidays")
        )
        assertEquals("f2", albumHandle.toRoute<Route.GalleryAlbum>().folderId)
        assertNull(
            runCatching { albumHandle.toRoute<Route.GalleryAudioFolder>() }
                .getOrNull()
        )
    }

    @Test
    fun `gallery audio search is global and queues only results`() {
        assertTrue(isGlobalAudioSearch("song", true, GalleryTab.AUDIO))
        assertTrue(isGlobalAudioSearch("song", false, GalleryTab.AUDIO))
        assertFalse(isGlobalAudioSearch("", true, GalleryTab.AUDIO))
        assertFalse(isGlobalAudioSearch("song", false, GalleryTab.ALL))
        assertFalse(isGlobalAudioSearch("song", false, GalleryTab.ALBUMS))
        assertFalse(
            isGlobalAudioSearch(
                "song", false, GalleryTab.AUDIO, isAlbumView = true
            )
        )

        val seq = audioSearchSequence(
            query = "song",
            sortField = FileSortField.NAME,
            sortDirection = SortDirection.ASCENDING
        )
        // Songs across folders: no folder scope at all.
        assertNull(seq.folderId)
        assertFalse(seq.filterByFolder)
        assertFalse(seq.includeSubfolders)
        assertEquals("song", seq.nameQuery)
        assertEquals(listOf(FileCategory.AUDIO), seq.categories)
        assertFalse(seq.showHidden)
        assertFalse(seq.showArchived)
    }

    @Test
    fun `audio folder sequence hidden only when explicitly scoped`() {
        val normal = audioFolderSequence(
            folderId = "rock",
            sortField = FileSortField.NAME,
            sortDirection = SortDirection.ASCENDING,
            nameQuery = null,
            subtree = false
        )
        assertFalse(normal.showHidden)
        assertFalse(normal.showArchived)
        val hidden = audioFolderSequence(
            folderId = "adult",
            sortField = FileSortField.NAME,
            sortDirection = SortDirection.ASCENDING,
            nameQuery = null,
            subtree = false,
            showHidden = true,
            showArchived = false
        )
        assertTrue(hidden.showHidden)
        assertFalse(hidden.showArchived)
    }
}

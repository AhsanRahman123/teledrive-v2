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

    /**
     * Albums/Audio separation on a mixed real-library-shaped
     * folder (2.1.18 recording: opening an album landed on the
     * Audio screen, "No audio, 0 items"): the album view over
     * a folder holding photos, videos, songs and documents
     * lists photos/videos only and never false-empties; the
     * audio view over the same folder lists songs only.
     */
    @Test
    fun `album and audio views separate a mixed folder`() {
        data class Item(val name: String, val category: FileCategory)
        val folder = listOf(
            Item("IMG_001.jpg", FileCategory.IMAGE),
            Item("IMG_002.png", FileCategory.IMAGE),
            Item("clip.mp4", FileCategory.VIDEO),
            Item("song-one.mp3", FileCategory.AUDIO),
            Item("song-two.opus", FileCategory.AUDIO),
            Item("song-three.m4a", FileCategory.AUDIO),
            Item("notes.txt", FileCategory.DOCUMENT)
        )
        fun visible(
            tab: GalleryTab,
            audioFolder: Boolean,
            album: Boolean
        ) = folder.filter {
            it.category in galleryCategories(tab, audioFolder, album)
        }.map { it.name }

        // Opening the album: photos/videos, never the Audio
        // screen's song list, never 0 items over real media.
        assertEquals(
            listOf("IMG_001.jpg", "IMG_002.png", "clip.mp4"),
            visible(GalleryTab.ALL, audioFolder = false, album = true)
        )
        // Albums tab itself: same separation.
        assertEquals(
            listOf("IMG_001.jpg", "IMG_002.png", "clip.mp4"),
            visible(GalleryTab.ALBUMS, audioFolder = false, album = false)
        )
        // Audio folder + Audio tab: songs only.
        assertEquals(
            listOf("song-one.mp3", "song-two.opus", "song-three.m4a"),
            visible(GalleryTab.AUDIO, audioFolder = true, album = false)
        )
        assertEquals(
            listOf("song-one.mp3", "song-two.opus", "song-three.m4a"),
            visible(GalleryTab.AUDIO, audioFolder = false, album = false)
        )
        // Even if both flags were somehow set, audio-folder
        // wins deterministically and album never shows songs.
        assertTrue(
            galleryCategories(
                GalleryTab.ALL,
                isAudioFolderView = false,
                isAlbumView = true
            ).none { it == FileCategory.AUDIO }
        )
    }
}

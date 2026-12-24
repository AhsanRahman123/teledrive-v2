package com.drdisagree.teledrive.presentation.gallery

import com.drdisagree.teledrive.domain.model.AlbumSortField
import com.drdisagree.teledrive.domain.model.AudioGalleryMode
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.components.SelectionCapabilities

data class GalleryFilters(
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val availableOfflineOnly: Boolean = false,
    val backedUpOnly: Boolean = false,
    val notBackedUpOnly: Boolean = false,
    val missingThumbnailOnly: Boolean = false,
    val withThumbnailOnly: Boolean = false,
    val extensionQuery: String = "",
    val minSizeMb: String = "",
    val maxSizeMb: String = "",
    val modifiedAfterDate: String = "",
    val modifiedBeforeDate: String = ""
)

data class GalleryUiState(
    val tab: GalleryTab = GalleryTab.ALL,
    val albums: List<MediaAlbum> = emptyList(),
    /** False until the albums query lands; media tabs never wait for it. */
    val albumsLoaded: Boolean = false,
    val albumTitle: String? = null,
    val viewMode: ViewMode = ViewMode.GRID,
    /** Per-layout zoom scale for List/Details rows (1 in Grid). */
    val layoutZoom: Float = 1f,
    val isAlbumView: Boolean = false,
    val gridSize: Int = 3,
    val albumGridSize: Int = 3,
    val loaded: Boolean = false,
    val capabilities: SelectionCapabilities = SelectionCapabilities(),
    val sortField: FileSortField = FileSortField.DATE_MODIFIED,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val filters: GalleryFilters = GalleryFilters(),
    val selection: Set<String> = emptySet(),
    /** Audio folder card selection (separate from song selection). */
    val albumSelection: Set<String> = emptySet(),
    val audioMode: AudioGalleryMode = AudioGalleryMode.ALL,
    val audioTree: AudioFolderTree? = null,
    val audioFoldersLoaded: Boolean = false,
    val audioFolderSortField: AlbumSortField = AlbumSortField.DATE_MODIFIED,
    val audioFolderSortDirection: SortDirection = SortDirection.DESCENDING,
    val isAudioFolderView: Boolean = false,
    val audioFolderId: String? = null,
    /** vc233 manual Hide/Show filters strip, persistent. */
    val headerCollapsed: Boolean = false
) {
    val selectionMode: Boolean
        get() = selection.isNotEmpty() || albumSelection.isNotEmpty()
    val allSelectedFavorite: Boolean get() = selectionMode && !capabilities.anyUnfavorited
    val allSelectedAvailableOffline: Boolean get() = selectionMode && !capabilities.anyNotAvailableOffline
    val hasActiveFilters: Boolean get() =
        filters.searchQuery.isNotBlank() ||
                filters.favoritesOnly ||
                filters.availableOfflineOnly ||
                filters.backedUpOnly ||
                filters.notBackedUpOnly ||
                filters.missingThumbnailOnly ||
                filters.withThumbnailOnly ||
                filters.extensionQuery.isNotBlank() ||
                filters.minSizeMb.isNotBlank() ||
                filters.maxSizeMb.isNotBlank() ||
                filters.modifiedAfterDate.isNotBlank() ||
                filters.modifiedBeforeDate.isNotBlank()
}

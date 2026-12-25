package com.drdisagree.teledrive.presentation.navigation

import kotlinx.serialization.Serializable

sealed interface Route {

    @Serializable
    data object Onboarding : Route

    @Serializable
    data object Home : Route

    @Serializable
    data class Files(
        val folderId: String? = null,
        val focusFileId: String? = null
    ) : Route

    @Serializable
    data object Gallery : Route

    @Serializable
    data class GalleryAlbum(val folderId: String?, val title: String) : Route

    /** Audio folder (subfolders + direct songs); never GalleryAlbum,
     * whose queue is photo/video-scoped. Arg names are deliberately
     * NOT folderId/title (H5, Android vc265 parity): sharing
     * GalleryAlbum's SavedStateHandle keys made each route parse as
     * the other — album as AUDIO-only folder (photos/videos
     * false-empty), audio folder as album ("No media" over songs).
     * audioFolderId null = Drive root. */
    @Serializable
    data class GalleryAudioFolder(
        val audioFolderId: String?,
        val audioTitle: String
    ) : Route

    @Serializable
    /**
     * The fields besides [fileId] reproduce the grid's list, so paging sideways keeps the order the
     * user saw.
     */
    data class Preview(
        val fileId: String,
        val mediaOnly: Boolean = false,
        val folderId: String? = null,
        val filterByFolder: Boolean = false,
        val nameQuery: String? = null,
        val categories: String? = null,
        val favoritesOnly: Boolean = false,
        val availableOfflineOnly: Boolean = false,
        val hiddenOnly: Boolean = false,
        val archivedOnly: Boolean = false,
        val backedUpOnly: Boolean = false,
        val notBackedUpOnly: Boolean = false,
        val missingThumbnailOnly: Boolean = false,
        val withThumbnailOnly: Boolean = false,
        val extension: String? = null,
        /** Comma-joined subtype-section extensions the preview must stay inside. */
        val extensions: String? = null,
        val minSizeBytes: Long? = null,
        val maxSizeBytes: Long? = null,
        val modifiedAfter: Long? = null,
        val modifiedBefore: Long? = null,
        val sortField: String? = null,
        val sortDescending: Boolean = false,
        /** Explicit file sequence (comma-joined ids) — a selection opened as one playlist (§3.4). */
        val fileIds: String? = null,
        /** Item 17: kind-chip subtree scope. */
        val includeSubfolders: Boolean = false,
        val showHidden: Boolean = false,
        val showArchived: Boolean = false,
        val excludeExtensions: String? = null,
        /** Item 12: comma-joined FileKind names the queue must stay inside. */
        val kindScope: String? = null
    ) : Route

    @Serializable
    data object Transfers : Route

    @Serializable
    data object Recent : Route

    /** Search (spec §3.2); a non-null [folderId] opens it scoped to that folder. */
    @Serializable
    data class Search(val folderId: String? = null) : Route

    /**
     * Duplicate manager (parity item 31). A non-null [folderId]
     * scopes to that folder's tree; null scans the whole drive —
     * the entry he could not find at the root (field test 11).
     */
    @Serializable
    data class DuplicateManager(val folderId: String? = null) : Route

    /** Empty-items finder (parity item 32); null folderId is the drive root. */
    @Serializable
    data class EmptyItems(val folderId: String? = null) : Route

    @Serializable
    data object Trash : Route

    @Serializable
    data object Channels : Route

    @Serializable
    data class NoteEditor(
        val fileId: String? = null,
        val folderId: String? = null,
        val title: String? = null,
        val sharedText: String? = null
    ) : Route

    @Serializable
    data class Collection(val type: String) : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data class SettingsSection(val section: String) : Route

    @Serializable
    data object Exclusions : Route

    @Serializable
    data object Proxy : Route
}

package com.drdisagree.teledrive.presentation.gallery

import com.drdisagree.teledrive.core.common.runGuarded
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.common.toUiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.core.common.AppResult
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_copy_files_none
import com.drdisagree.teledrive.resources.files_copy_files_partial
import com.drdisagree.teledrive.resources.files_share_partial
import com.drdisagree.teledrive.resources.files_share_links_copied
import com.drdisagree.teledrive.resources.files_share_copied_count
import com.drdisagree.teledrive.resources.shelf_removed
import com.drdisagree.teledrive.resources.files_shelf_added
import com.drdisagree.teledrive.resources.files_archived_done
import com.drdisagree.teledrive.resources.files_hidden_done
import com.drdisagree.teledrive.resources.files_favorite_removed
import com.drdisagree.teledrive.resources.files_favorite_added
import com.drdisagree.teledrive.presentation.files.LinkPlan
import com.drdisagree.teledrive.presentation.files.planLinks
import com.drdisagree.teledrive.presentation.files.planCopyFiles
import com.drdisagree.teledrive.presentation.files.planShare
import com.drdisagree.teledrive.resources.files_copied_count
import com.drdisagree.teledrive.resources.common_drive_root
import com.drdisagree.teledrive.core.telegram.TelegramMessageLink
import com.drdisagree.teledrive.resources.files_copied_to_clipboard
import com.drdisagree.teledrive.resources.files_link_copied
import com.drdisagree.teledrive.resources.files_link_unavailable
import com.drdisagree.teledrive.resources.files_cut_count
import com.drdisagree.teledrive.resources.files_copied_all
import com.drdisagree.teledrive.resources.files_copied_partial
import com.drdisagree.teledrive.resources.files_kept_offline_copies
import com.drdisagree.teledrive.resources.files_queued_for_download
import com.drdisagree.teledrive.resources.files_removed_local_copies
import com.drdisagree.teledrive.resources.files_share_needs_local
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.domain.model.AlbumSortField
import com.drdisagree.teledrive.domain.model.AudioGalleryMode
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.files.ShareRequest
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.files.CutItems
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.common.folderPathOrNull
import com.drdisagree.teledrive.presentation.common.ListPosition
import com.drdisagree.teledrive.presentation.components.MAX_GRID_COLUMNS
import com.drdisagree.teledrive.presentation.components.MIN_GRID_COLUMNS
import com.drdisagree.teledrive.presentation.components.SelectionCapabilities
import com.drdisagree.teledrive.presentation.components.zoomedIn
import com.drdisagree.teledrive.presentation.components.zoomedOut
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import kotlin.time.Duration.Companion.milliseconds

private const val BYTES_PER_MEGABYTE = 1024L * 1024L

private fun String.toSizeBytes(): Long? = trim().toLongOrNull()
    ?.takeIf { it >= 0L }
    ?.coerceAtMost(Long.MAX_VALUE / BYTES_PER_MEGABYTE)
    ?.times(BYTES_PER_MEGABYTE)

private fun String.toStartOfDayMillis(): Long? = trim().takeIf { it.isNotEmpty() }
    ?.let { value ->
        runCatching {
            java.time.LocalDate.parse(value)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }

private fun String.toEndOfDayMillis(): Long? = trim().takeIf { it.isNotEmpty() }
    ?.let { value ->
        runCatching {
            java.time.LocalDate.parse(value).plusDays(1)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli() - 1L
        }.getOrNull()
    }

private fun albumComparator(
    field: FileSortField,
    direction: SortDirection
): Comparator<MediaAlbum> {
    val ascending = when (field) {
        FileSortField.SIZE -> compareBy<MediaAlbum> { it.itemCount }
        FileSortField.DATE_MODIFIED, FileSortField.DATE_ADDED ->
            compareBy<MediaAlbum> { it.latestAt }
        else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() }
    }
    return if (direction == SortDirection.ASCENDING) {
        ascending.thenBy { it.folderId.orEmpty() }
    } else {
        ascending.reversed().thenBy { it.folderId.orEmpty() }
    }
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
private data class AudioExtras(
    val tree: AudioFolderTree?,
    val loaded: Boolean,
    val mode: AudioGalleryMode,
    val sort: Pair<AlbumSortField, SortDirection>,
    val selectedFolders: Set<String>
)

class GalleryViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val syncRepository: SyncRepository,
    private val makeAvailableOffline: MakeAvailableOfflineUseCase,
    private val clipboard: FileClipboard,
    private val dropImporter: com.drdisagree.teledrive.presentation.files.DropImporter,
    private val shelfRepository: com.drdisagree.teledrive.domain.repository.ShelfRepository,
    private val cacheRepository: CacheRepository? = null,
    private val storagePaths: com.drdisagree.teledrive.core.files.AppStoragePaths
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private fun report(error: AppError) {
        _messages.tryEmit(error.toUiText())
    }

    private fun AppResult<*>.reportFailure() {
        if (this is AppResult.Failure) report(error)
    }

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 2)
    val shareRequests = _shareRequests.asSharedFlow()

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()
    private var pendingLocalCopyIds: List<String> = emptyList()

    private val _infoTarget = MutableStateFlow<DriveFile?>(null)
    val infoTarget: StateFlow<DriveFile?> = _infoTarget.asStateFlow()

    private val _propertiesOpen = MutableStateFlow(false)
    val propertiesOpen: StateFlow<Boolean> = _propertiesOpen.asStateFlow()

    private val _selectionProperties =
        MutableStateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?>(null)
    val selectionProperties:
        StateFlow<com.drdisagree.teledrive.domain.model.SelectionProperties?> =
        _selectionProperties.asStateFlow()

    fun showSelectionProperties() {
        val fileIds = selection.value.toList()
        val folderIds = emptyList<String>()
        if (fileIds.isEmpty() && folderIds.isEmpty()) return
        _propertiesOpen.value = true
        _selectionProperties.value = null
        viewModelScope.launch {
            _selectionProperties.value = runCatching {
                fileRepository.selectionProperties(fileIds, folderIds)
            }.getOrElse {
                com.drdisagree.teledrive.domain.model.SelectionProperties()
            }
        }
        clearSelection()
    }

    fun dismissProperties() {
        _propertiesOpen.value = false
        _selectionProperties.value = null
    }

    /**
     * Albums are one row per folder, shown flat with no parent context, so two
     * different folders that share a name are indistinguishable in the list.
     * When a display name repeats, attach the parent folder's path so they can
     * be told apart. Nothing is merged here.
     */
    private suspend fun labelDuplicateAlbums(albums: List<MediaAlbum>): List<MediaAlbum> {
        fun key(name: String?) = name?.trim()?.lowercase().orEmpty()
        val counts = albums.groupingBy { key(it.name) }.eachCount()
        if (counts.values.none { it > 1 }) return albums
        return albums.map { album ->
            if ((counts[key(album.name)] ?: 0) < 2) return@map album
            val parentId = album.folderId?.let { fileRepository.getFolder(it)?.parentId }
            album.copy(locationLabel = folderPathLabel(parentId))
        }
    }

    private suspend fun folderPathLabel(folderId: String?): String {
        if (folderId == null) return "Drive root"
        var currentId: String? = folderId
        val visited = mutableSetOf<String>()
        val segments = mutableListOf<String>()
        while (currentId != null && visited.add(currentId)) {
            val folder = fileRepository.getFolder(currentId) ?: break
            segments += folder.name
            currentId = folder.parentId
        }
        return segments.asReversed().joinToString(" / ").ifBlank { "Unknown folder" }
    }

    private val route: Route.GalleryAlbum? = runCatching {
        savedStateHandle.toRoute<Route.GalleryAlbum>()
    }.getOrNull()

    private val albumFolderId: String? = route?.folderId
    private val isAlbumView: Boolean = route != null

    // Audio folder route (never GalleryAlbum — see Route docs).
    private val audioRoute: Route.GalleryAudioFolder? = runCatching {
        savedStateHandle.toRoute<Route.GalleryAudioFolder>()
    }.getOrNull()
    private val isAudioFolderView: Boolean = audioRoute != null
    private val audioFolderId: String? = audioRoute?.audioFolderId
    private val scopedFolderId: String? =
        if (isAudioFolderView) audioFolderId else albumFolderId
    private val isFolderScopedView: Boolean = isAlbumView || isAudioFolderView
    private val scopedTitle: String? = route?.title ?: audioRoute?.audioTitle

    // The explicitly opened folder itself (H4): hidden/archived
    // contents show only when THIS folder is hidden/archived, the
    // Files rule. Null until loaded / at root; the dot-name check
    // in galleryFolderVisibility covers the first paint.
    private val scopedFolder = MutableStateFlow<DriveFolder?>(null)

    private fun visibility(
        folder: DriveFolder?,
        globalAudioSearch: Boolean
    ): GalleryVisibility = galleryFolderVisibility(
        folderScoped = isFolderScopedView,
        folderHidden = folder?.isHidden == true,
        folderArchived = folder?.isArchived == true,
        title = scopedTitle,
        globalAudioSearch = globalAudioSearch
    )

    private val tab = MutableStateFlow(
        if (isAudioFolderView) GalleryTab.AUDIO else GalleryTab.ALL
    )
    private val filters = MutableStateFlow(GalleryFilters())

    fun setSearchQuery(value: String) {
        if (filters.value.searchQuery != value) clearSelection()
        filters.update { it.copy(searchQuery = value) }
    }

    fun setFavoritesFilter(enabled: Boolean) {
        clearSelection()
        filters.update { it.copy(favoritesOnly = enabled) }
    }

    fun setOfflineFilter(enabled: Boolean) {
        clearSelection()
        filters.update { it.copy(availableOfflineOnly = enabled) }
    }

    fun setBackedUpFilter(enabled: Boolean) {
        clearSelection()
        filters.update {
            it.copy(
                backedUpOnly = enabled,
                notBackedUpOnly = if (enabled) false else it.notBackedUpOnly
            )
        }
    }

    fun setNotBackedUpFilter(enabled: Boolean) {
        clearSelection()
        filters.update {
            it.copy(
                notBackedUpOnly = enabled,
                backedUpOnly = if (enabled) false else it.backedUpOnly
            )
        }
    }

    fun setMissingThumbnailFilter(enabled: Boolean) {
        clearSelection()
        filters.update {
            it.copy(
                missingThumbnailOnly = enabled,
                withThumbnailOnly = if (enabled) false else it.withThumbnailOnly
            )
        }
    }

    fun setWithThumbnailFilter(enabled: Boolean) {
        clearSelection()
        filters.update {
            it.copy(
                withThumbnailOnly = enabled,
                missingThumbnailOnly = if (enabled) false else it.missingThumbnailOnly
            )
        }
    }

    fun setAdvancedFilters(
        extension: String = filters.value.extensionQuery,
        minSizeMb: String = filters.value.minSizeMb,
        maxSizeMb: String = filters.value.maxSizeMb,
        modifiedAfterDate: String = filters.value.modifiedAfterDate,
        modifiedBeforeDate: String = filters.value.modifiedBeforeDate
    ) {
        clearSelection()
        filters.update {
            it.copy(
                extensionQuery = extension,
                minSizeMb = minSizeMb,
                maxSizeMb = maxSizeMb,
                modifiedAfterDate = modifiedAfterDate,
                modifiedBeforeDate = modifiedBeforeDate
            )
        }
    }

    fun clearFilters() {
        clearSelection()
        filters.update { GalleryFilters() }
    }

    private val sort = settingsRepository.preferences
        .map { it.gallerySortField to it.gallerySortDirection }
        .distinctUntilChanged()

    val listPosition = ListPosition(savedStateHandle)

    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private var rangeBase: Set<String>? = null
    private val _allSelected = MutableStateFlow(false)
    val allSelected: StateFlow<Boolean> = _allSelected.asStateFlow()
    private val _selectionModeEnabled = MutableStateFlow(false)
    val selectionModeEnabled: StateFlow<Boolean> = _selectionModeEnabled.asStateFlow()

    fun startSelectionMode() {
        _selectionModeEnabled.update { true }
    }

    // Typing in the search / advanced-filter fields must not re-query on every
    // keystroke; the chip toggles go through the same short debounce.
    // The FIRST value passes immediately: debouncing it put a built-in
    // 250ms floor under every Gallery entry before queries even started
    // (2026-12-24 section CPU report §4).
    @OptIn(FlowPreview::class)
    private val debouncedFilters: Flow<GalleryFilters> = flow {
        emit(filters.value)
        emitAll(filters.drop(1).debounce(250.milliseconds))
    }

    private val spec: Flow<FileQuerySpec> = combine(
        tab,
        sort,
        debouncedFilters,
        settingsRepository.preferences,
        scopedFolder
    ) { currentTab, (field, direction), currentFilters, _, folder ->
        // H5: Gallery Audio search = Files search — global songs
        // across folders from the Audio root and inside a folder.
        val audioSearch = isGlobalAudioSearch(
            currentFilters.searchQuery, isAudioFolderView, currentTab,
            isAlbumView
        )
        val vis = visibility(folder, audioSearch)
        // Inside an audio folder: direct songs only, filters live in All.
        val f = if (isAudioFolderView) GalleryFilters() else currentFilters
        FileQuerySpec(
            folderId = if (audioSearch) null else scopedFolderId,
            filterByFolder = isFolderScopedView && !audioSearch,
            nameQuery = currentFilters.searchQuery.trim().ifEmpty { null },
            categories = galleryCategories(
                currentTab, isAudioFolderView, isAlbumView
            ),
            favoritesOnly = f.favoritesOnly,
            availableOfflineOnly = f.availableOfflineOnly,
            backedUpOnly = f.backedUpOnly,
            notBackedUpOnly = f.notBackedUpOnly,
            missingThumbnailOnly = f.missingThumbnailOnly,
            withThumbnailOnly = f.withThumbnailOnly,
            extension = f.extensionQuery.trim().removePrefix(".")
                .takeIf { it.isNotBlank() },
            minSizeBytes = f.minSizeMb.toSizeBytes(),
            maxSizeBytes = f.maxSizeMb.toSizeBytes(),
            modifiedAfter = f.modifiedAfterDate.toStartOfDayMillis(),
            modifiedBefore = f.modifiedBeforeDate.toEndOfDayMillis(),
            // Album search reaches the album subtree; audio search
            // is global above, so no subtree scope for it. H4:
            // hidden/archived only inside an explicitly opened
            // hidden/archived folder (".adult" shows its songs;
            // a normal folder never leaks hidden material).
            includeSubfolders = isAlbumView &&
                currentFilters.searchQuery.isNotBlank(),
            showHidden = vis.showHidden,
            showArchived = vis.showArchived,
            sortField = field,
            sortDirection = direction
        )
    }.distinctUntilChanged()

    private val albumSort = settingsRepository.preferences
        .map { it.albumSortField to it.albumSortDirection }
        .distinctUntilChanged()

    // Albums load only on the Albums tab and never gate the media tabs:
    // the GROUP BY + cover subquery + duplicate labelling used to run on
    // every Gallery entry and hold uiState (and the whole screen) until
    // it finished, even on All/Photos/Videos where albums are not shown
    // (2026-12-24 section CPU report §4).
    private val albums: StateFlow<List<MediaAlbum>?> = combine(
        tab,
        debouncedFilters.map { it.searchQuery }.distinctUntilChanged(),
        albumSort
    ) { currentTab, query, sortValue -> Triple(currentTab, query, sortValue) }
        .flatMapLatest { (currentTab, query, sortValue) ->
            if (isFolderScopedView || currentTab != GalleryTab.ALBUMS) {
                flowOf(emptyList())
            } else {
                // Null first: the Albums tab shows its skeleton, never a
                // false-empty grid, while the query runs.
                flow<List<MediaAlbum>?> {
                    emit(null)
                    emitAll(
                        // H4: Albums root unchanged — hidden albums
                        // never surface in the Albums list itself.
                        fileRepository.observeAlbums(showHidden = false, showArchived = false)
                    .mapLatest { rows ->
                        val filtered = rows.asSequence()
                            .filter { album ->
                                query.isBlank() ||
                                        album.name?.contains(query, ignoreCase = true) == true
                            }
                            .toList()
                            .let {
                                com.drdisagree.teledrive.domain.model.sortAlbums(
                                    it, sortValue.first, sortValue.second
                                )
                            }
                        labelDuplicateAlbums(filtered)
                    }
                    )
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Audio Folders: persisted mode + own sort; decoupled tree pipeline
    // (never gates media first paint), active only in Folders mode /
    // inside an audio folder. First emission direct counts, subtree
    // decoration second, Default dispatcher, no recursive CTE.
    private val audioModePref = settingsRepository.preferences
        .map { it.audioGalleryMode }.distinctUntilChanged()
    private val audioFolderSort = settingsRepository.preferences
        .map { it.audioFolderSortField to it.audioFolderSortDirection }
        .distinctUntilChanged()
    private val albumSelection = MutableStateFlow<Set<String>>(emptySet())
    private val audioTreeState = MutableStateFlow<AudioFolderTree?>(null)
    private val audioFoldersLoaded = MutableStateFlow(false)

    private val audioTreeFlow: Flow<AudioFolderTree?> = combine(
        tab, audioModePref
    ) { currentTab, mode ->
        isAudioFolderView ||
            (currentTab == GalleryTab.AUDIO && mode == AudioGalleryMode.FOLDERS)
    }.distinctUntilChanged().flatMapLatest { active ->
        if (!active) {
            flowOf(null)
        } else {
            combine(
                // H4: Audio root likewise — hidden folders do
                // not surface as cards; an explicitly opened
                // hidden folder shows its own contents via spec.
                fileRepository.observeAlbums(
                    showHidden = false,
                    showArchived = false,
                    categories = listOf(FileCategory.AUDIO)
                ),
                fileRepository.observeAllFolders()
            ) { rows, folders -> rows to folders }
                .distinctUntilChanged()
                .flatMapLatest { (rows, folders) ->
                    flow {
                        emit(buildAudioFolderTree(rows, folders, false))
                        emit(buildAudioFolderTree(rows, folders, true))
                    }
                }
                .flowOn(Dispatchers.Default)
        }
    }

    init {
        scopedFolderId?.let { id ->
            viewModelScope.launch {
                fileRepository.observeFolder(id).collect { folder ->
                    scopedFolder.value = folder
                }
            }
        }
        viewModelScope.launch {
            audioTreeFlow.collect { tree ->
                if (tree != null) {
                    audioTreeState.value = tree
                    audioFoldersLoaded.value = true
                }
            }
        }
    }

    fun setAudioMode(mode: AudioGalleryMode) {
        clearSelection()
        viewModelScope.launch {
            settingsRepository.update { it.copy(audioGalleryMode = mode) }
        }
    }

    fun setAudioFolderSort(field: AlbumSortField, direction: SortDirection) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    audioFolderSortField = field,
                    audioFolderSortDirection = direction
                )
            }
        }
    }

    fun toggleAlbumSelection(folderId: String) {
        selection.update { emptySet() }
        _allSelected.update { false }
        albumSelection.update { current ->
            if (folderId in current) current - folderId else current + folderId
        }
        _selectionModeEnabled.update { albumSelection.value.isNotEmpty() }
    }

    /**
     * Play all / Shuffle inside an audio folder. Shuffle is an explicit
     * shuffled id sequence drawn from exactly this folder's audio ids
     * (set equality); Play all keeps listing order. [subtree] only for
     * the explicit subfolders button.
     */
    suspend fun audioFolderPlayTarget(
        shuffle: Boolean,
        subtree: Boolean
    ): Pair<String, PreviewSequence>? {
        val (field, direction) = sort.first()
        val query = filters.value.searchQuery.trim().ifEmpty { null }
        // H5: searching plays the global results on screen; browsing
        // plays this folder only, hidden contents only when this
        // explicitly opened folder is itself hidden/archived (H4).
        val vis = visibility(scopedFolder.value, query != null)
        val ids = fileRepository.fileIds(
            FileQuerySpec(
                folderId = if (query != null) null else audioFolderId,
                filterByFolder = query == null,
                includeSubfolders = subtree && query == null,
                categories = listOf(FileCategory.AUDIO),
                nameQuery = query,
                showHidden = vis.showHidden,
                showArchived = vis.showArchived,
                sortField = field,
                sortDirection = direction
            )
        )
        if (ids.isEmpty()) return null
        return if (shuffle) {
            val shuffled = ids.shuffled()
            shuffled.first() to PreviewSequence(
                folderId = if (query != null) null else audioFolderId,
                filterByFolder = query == null,
                nameQuery = query,
                categories = listOf(FileCategory.AUDIO),
                sortField = field,
                sortDirection = direction,
                fileIds = shuffled,
                includeSubfolders = subtree && query == null,
                showHidden = vis.showHidden,
                showArchived = vis.showArchived,
                queueScope =
                    com.drdisagree.teledrive.domain.model.QueueScope.ofKind(
                        com.drdisagree.teledrive.core.files.FileKind.AUDIO
                    )
            )
        } else if (query != null) {
            ids.first() to audioSearchSequence(query, field, direction)
        } else {
            ids.first() to audioFolderSequence(
                folderId = audioFolderId,
                sortField = field,
                sortDirection = direction,
                nameQuery = null,
                subtree = subtree,
                showHidden = vis.showHidden,
                showArchived = vis.showArchived
            )
        }
    }

    /** Shuffle all on the Audio All view: explicit shuffled audio ids. */
    suspend fun audioShuffleAllTarget(): Pair<String, PreviewSequence>? {
        val (field, direction) = sort.first()
        val ids = fileRepository.fileIds(spec.first())
        if (ids.isEmpty()) return null
        val shuffled = ids.shuffled()
        return shuffled.first() to PreviewSequence(
            categories = listOf(FileCategory.AUDIO),
            sortField = field,
            sortDirection = direction,
            fileIds = shuffled,
            queueScope =
                com.drdisagree.teledrive.domain.model.QueueScope.ofKind(
                    com.drdisagree.teledrive.core.files.FileKind.AUDIO
                )
        )
    }

    val previewSequence: StateFlow<PreviewSequence> = combine(
        tab,
        sort,
        filters,
        scopedFolder
    ) { current, (field, dir), currentFilters, folder ->
        // H5: tap-song queue follows the listing — global search
        // results while searching in any Gallery Audio context,
        // this folder's direct songs while browsing it.
        if (isGlobalAudioSearch(
                currentFilters.searchQuery, isAudioFolderView, current,
                isAlbumView
            )
        ) {
            return@combine audioSearchSequence(
                currentFilters.searchQuery, field, dir
            )
        }
        if (isAudioFolderView) {
            val vis = visibility(folder, globalAudioSearch = false)
            return@combine audioFolderSequence(
                folderId = audioFolderId,
                sortField = field,
                sortDirection = dir,
                nameQuery = null,
                subtree = false,
                showHidden = vis.showHidden,
                showArchived = vis.showArchived
            )
        }
        val vis = visibility(folder, globalAudioSearch = false)
        PreviewSequence(
            folderId = albumFolderId,
            filterByFolder = isAlbumView,
            nameQuery = currentFilters.searchQuery.trim().ifEmpty { null },
            categories = galleryCategories(
                current, isAudioFolderView = false, isAlbumView
            ),
            favoritesOnly = currentFilters.favoritesOnly,
            availableOfflineOnly = currentFilters.availableOfflineOnly,
            backedUpOnly = currentFilters.backedUpOnly,
            notBackedUpOnly = currentFilters.notBackedUpOnly,
            missingThumbnailOnly = currentFilters.missingThumbnailOnly,
            withThumbnailOnly = currentFilters.withThumbnailOnly,
            extension = currentFilters.extensionQuery.trim().removePrefix(".")
                .takeIf { it.isNotBlank() },
            minSizeBytes = currentFilters.minSizeMb.toSizeBytes(),
            maxSizeBytes = currentFilters.maxSizeMb.toSizeBytes(),
            modifiedAfter = currentFilters.modifiedAfterDate.toStartOfDayMillis(),
            modifiedBefore = currentFilters.modifiedBeforeDate.toEndOfDayMillis(),
            sortField = field,
            sortDirection = dir,
            includeSubfolders = isAlbumView &&
                currentFilters.searchQuery.isNotBlank(),
            showHidden = vis.showHidden,
            showArchived = vis.showArchived,
            // Albums queues stay photo+video; Audio queues stay audio.
            queueScope = when {
                isAlbumView ->
                    com.drdisagree.teledrive.domain.model.QueueScope.ALBUM
                current == GalleryTab.AUDIO ->
                    com.drdisagree.teledrive.domain.model.QueueScope.ofKind(
                        com.drdisagree.teledrive.core.files.FileKind.AUDIO
                    )
                else -> null
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PreviewSequence())

    val pagedMedia: Flow<PagingData<GalleryListItem>> = spec
        .flatMapLatest { current ->
            fileRepository.pagedFiles(current).map { data -> withDayHeaders(data, current) }
        }
        .cachedIn(viewModelScope)

    /**
     * True total for the current scope (item 9 counts truth): the
     * tab/footer count must never be paging's loaded-so-far count,
     * which flipped as pages landed and on every tab switch.
     */
    val totalCount: StateFlow<Int> = spec
        .flatMapLatest { fileRepository.observeCount(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val selectionCapabilities: Flow<Pair<Set<String>, SelectionCapabilities>> = selection
        .flatMapLatest { ids ->
            flow {
                emit(ids to SelectionCapabilities.of(fileRepository.getFiles(ids.toList())))
            }
        }

    val uiState: StateFlow<GalleryUiState> = combine(
        combine(tab, filters) { currentTab, currentFilters -> currentTab to currentFilters },
        sort,
        selectionCapabilities,
        settingsRepository.preferences
            .map { Triple(galleryView(it).gridSize, it.albumGridSize, it.galleryHeaderCollapsed) }
            .distinctUntilChanged(),
        combine(
            combine(
                albums,
                settingsRepository.preferences
                    .map {
                        galleryView(it).let { view -> view.viewMode to view.layoutZoom }
                    }
                    .distinctUntilChanged()
            ) { albumList, modeAndZoom -> albumList to modeAndZoom },
            combine(
                audioTreeState, audioFoldersLoaded, audioModePref,
                audioFolderSort, albumSelection
            ) { tree, loadedAudio, mode, folderSort, selectedFolders ->
                AudioExtras(tree, loadedAudio, mode, folderSort, selectedFolders)
            }
        ) { albumExtras, audioExtras -> albumExtras to audioExtras }
    ) { (currentTab, currentFilters), (field, direction), selectionState, sizes, extras ->
        val (selected, capabilities) = selectionState
        val (albumExtras, audio) = extras
        val (albumList, modeAndZoom) = albumExtras
        val (mode, layoutZoom) = modeAndZoom
        val (gridSize, albumGridSize, headerCollapsed) = sizes
        GalleryUiState(
            tab = currentTab,
            albums = albumList.orEmpty(),
            albumsLoaded = albumList != null,
            albumTitle = route?.title ?: audioRoute?.audioTitle,
            viewMode = mode,
            layoutZoom = layoutZoom,
            isAlbumView = isAlbumView,
            gridSize = gridSize,
            albumGridSize = albumGridSize,
            sortField = field,
            sortDirection = direction,
            filters = currentFilters,
            selection = selected,
            albumSelection = audio.selectedFolders,
            audioMode = audio.mode,
            audioTree = audio.tree,
            audioFoldersLoaded = audio.loaded,
            audioFolderSortField = audio.sort.first,
            audioFolderSortDirection = audio.sort.second,
            isAudioFolderView = isAudioFolderView,
            audioFolderId = audioFolderId,
            capabilities = capabilities,
            headerCollapsed = headerCollapsed,
            loaded = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GalleryUiState())

    private fun withDayHeaders(
        data: PagingData<DriveFile>,
        spec: FileQuerySpec
    ): PagingData<GalleryListItem> {
        val scope = spec.categories.joinToString("+") { it.name }
        val mapped = data.map<DriveFile, GalleryListItem> { GalleryListItem.Media(it, scope) }
        if (spec.sortField != FileSortField.DATE_MODIFIED &&
            spec.sortField != FileSortField.DATE_ADDED
        ) {
            return mapped
        }
        return mapped.insertSeparators { before, after ->
            val next = (after as? GalleryListItem.Media)?.file ?: return@insertSeparators null
            val nextDay = Formatters.dayStart(timestampFor(next, spec.sortField))
            val previous = (before as? GalleryListItem.Media)?.file
            val previousDay = previous
                ?.let { Formatters.dayStart(timestampFor(it, spec.sortField)) }
            if (previousDay == nextDay) null else GalleryListItem.DayHeader(nextDay, scope)
        }
    }

    private fun timestampFor(file: DriveFile, sortField: FileSortField): Long =
        if (sortField == FileSortField.DATE_ADDED) file.addedAt else file.modifiedAt

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /**
     * A16: thumbnail generation from the Gallery surface itself —
     * it used to live only in a context menu / Settings, so grey
     * tiles had no visible way to fix them. Selected files when a
     * selection exists, otherwise every missing thumbnail (inside
     * an album, that album's folder tree).
     */
    fun generateThumbnails() {
        val repository = cacheRepository ?: return
        val selected = selection.value
        viewModelScope.launch {
            val result = when {
                selected.isNotEmpty() -> repository.generateThumbnails(selected.toList())
                isAlbumView && albumFolderId != null ->
                    repository.generateFolderThumbnails(albumFolderId)
                else -> repository.generateAllThumbnails()
            }
            val queued = repository.thumbnailQueueCount()
            _messages.tryEmit(
                UiText.Plain(
                    "Generating thumbnails: added " + result.newlyQueued +
                        " · " + result.alreadyQueued + " already queued · " +
                        result.alreadyGenerated + " already had one. " +
                        "Queue now holds " + queued +
                        " — tiles fill in as they finish."
                )
            )
        }
    }

    fun refresh() {
        if (_refreshing.value) return
        _refreshing.update { true }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            syncRepository.fullResync()
            val elapsed = System.currentTimeMillis() - startedAt
            if (elapsed < MIN_REFRESH_VISIBLE_MS) delay((MIN_REFRESH_VISIBLE_MS - elapsed).milliseconds)
            _refreshing.update { false }
        }
    }

    /** vc233: manual strip toggle; scrolling never changes it. */
    fun toggleHeaderCollapsed() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(galleryHeaderCollapsed = !it.galleryHeaderCollapsed) }
        }
    }

    fun setAlbumSort(
        field: com.drdisagree.teledrive.domain.model.AlbumSortField,
        direction: SortDirection
    ) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(albumSortField = field, albumSortDirection = direction)
            }
        }
    }

    fun setTab(value: GalleryTab) {
        clearSelection()
        tab.update { value }
    }

    fun setSort(field: FileSortField, direction: SortDirection) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(gallerySortField = field, gallerySortDirection = direction)
            }
        }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                prefs.copy(galleryViewMode = mode).withGalleryView { it.copy(viewMode = mode) }
            }
        }
    }

    /**
     * Gallery layout through the one mechanism (field test #5): its
     * own remembered entry, seeded once from the legacy gallery
     * prefs so an existing setup does not jump.
     */
    private fun galleryView(
        prefs: com.drdisagree.teledrive.domain.model.UserPreferences
    ): com.drdisagree.teledrive.domain.model.FolderViewState =
        com.drdisagree.teledrive.domain.model.FolderViewMemory.entryKey(
            prefs.folderViewMemory,
            com.drdisagree.teledrive.domain.model.FolderViewMemory.GALLERY_KEY
        ) ?: com.drdisagree.teledrive.domain.model.FolderViewState(
            viewMode = prefs.galleryViewMode,
            gridSize = prefs.galleryGridSize,
            sortField = prefs.gallerySortField,
            sortDirection = prefs.gallerySortDirection
        )

    private fun com.drdisagree.teledrive.domain.model.UserPreferences.withGalleryView(
        transform: (
            com.drdisagree.teledrive.domain.model.FolderViewState
        ) -> com.drdisagree.teledrive.domain.model.FolderViewState
    ): com.drdisagree.teledrive.domain.model.UserPreferences = copy(
        folderViewMemory = com.drdisagree.teledrive.domain.model.FolderViewMemory
            .withEntryKey(
                folderViewMemory,
                com.drdisagree.teledrive.domain.model.FolderViewMemory.GALLERY_KEY,
                transform(galleryView(this))
            )
    )

    fun createAlbum(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            createFolderIn(parentId = null, name = name)
        }
    }

    // Per-layout zoom isolation like Files (his spec): Grid by
    // columns, List/Details scale rows, never switch layout.
    fun zoomIn() = applyZoom(zoomIn = true)

    fun zoomOut() = applyZoom(zoomIn = false)

    fun zoomAlbumsIn() = stepAlbumColumns(-1)

    fun zoomAlbumsOut() = stepAlbumColumns(1)

    private fun stepAlbumColumns(step: Int) {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                prefs.copy(
                    albumGridSize = (prefs.albumGridSize + step)
                        .coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS)
                )
            }
        }
    }

    private fun applyZoom(zoomIn: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { prefs ->
                val next = galleryView(prefs).withLayoutZoom(zoomIn)
                prefs.copy(galleryViewMode = next.viewMode, galleryGridSize = next.gridSize)
                    .withGalleryView { next }
            }
        }
    }

    /** Drag-and-drop onto Gallery uploads into the drive root. */
    fun importDropped(uris: List<String>) {
        viewModelScope.launch {
            dropImporter.import(uris)?.let { _messages.tryEmit(it) }
        }
    }

    fun toggleSelection(id: String) {
        albumSelection.update { emptySet() }
        _allSelected.update { false }
        selection.update { if (id in it) it - id else it + id }
    }

    fun clearSelection() {
        rangeBase = null
        _allSelected.update { false }
        _selectionModeEnabled.update { false }
        selection.update { emptySet() }
        albumSelection.update { emptySet() }
    }

    fun hasSelection(): Boolean =
        selection.value.isNotEmpty() || albumSelection.value.isNotEmpty()

    fun selectAll() {
        viewModelScope.launch {
            if (tab.value == GalleryTab.AUDIO && !isFolderScopedView &&
                filters.value.searchQuery.isBlank() &&
                audioModePref.first() == AudioGalleryMode.FOLDERS
            ) {
                val tree = audioTreeState.value
                val query = filters.value.searchQuery
                val folders = when {
                    tree == null -> emptySet()
                    query.isNotBlank() ->
                        tree.search(query).mapNotNull { it.folderId }.toSet()
                    else -> tree.roots.mapNotNull { it.folderId }.toSet()
                }
                selection.update { emptySet() }
                albumSelection.value = folders
                _selectionModeEnabled.value = folders.isNotEmpty()
                _allSelected.update { folders.isNotEmpty() }
            } else {
                albumSelection.update { emptySet() }
                selection.update { fileRepository.fileIds(spec.first()).toSet() }
                _allSelected.update { true }
            }
        }
    }

    private var bandMode =
        com.drdisagree.teledrive.presentation.components.BandSelectMode.ADD

    fun startRangeSelection() {
        startBandSelection(
            com.drdisagree.teledrive.presentation.components.BandSelectMode.ADD
        )
    }

    fun startBandSelection(
        mode: com.drdisagree.teledrive.presentation.components.BandSelectMode
    ) {
        rangeBase = selection.value
        bandMode = mode
    }

    fun extendRangeSelection(ids: List<String>) {
        val base = rangeBase ?: return
        _allSelected.update { false }
        selection.update {
            com.drdisagree.teledrive.presentation.components.combineBandSelection(
                base, ids.toSet(), bandMode
            )
        }
    }

    fun invertSelection() {
        viewModelScope.launch {
            val all = fileRepository.fileIds(spec.first()).toSet()
            selection.update {
                com.drdisagree.teledrive.presentation.components.invertSelection(it, all)
            }
            _allSelected.update { all.isNotEmpty() && selection.value.size == all.size }
        }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    /** Folder path for a media row's location line (parity item 40). */
    suspend fun folderPath(folderId: String): String? =
        fileRepository.folderPathOrNull(folderId)

    suspend fun childFolders(parentId: String?): List<DriveFolder> =
        fileRepository.observeFolders(parentId, showHidden = true, showArchived = true).first()

    suspend fun createFolderIn(parentId: String?, name: String): DriveFolder? =
        when (val result = fileRepository.createFolder(parentId, name)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> {
                report(result.error)
                null
            }
        }

    fun moveSelected(targetFolderId: String?) {
        val ids = selection.value.toList()
        clearSelection()
        if (ids.isEmpty()) return
        viewModelScope.launch { fileRepository.moveFiles(ids, targetFolderId).reportFailure() }
    }

    fun copySelected(targetFolderId: String?) {
        val ids = selection.value.toList()
        clearSelection()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            when (val result = fileRepository.copyFiles(ids, targetFolderId)) {
                is AppResult.Success -> _messages.tryEmit(
                    if (result.value == ids.size) {
                        UiText.Resource(Res.string.files_copied_all, result.value)
                    } else {
                        UiText.Resource(Res.string.files_copied_partial, result.value, ids.size)
                    }
                )
                is AppResult.Failure -> report(result.error)
            }
        }
    }

    /**
     * Share ALWAYS copies the link (his rule, slice 3): every file
     * that has one, local copy or not; left-outs are only files
     * with no link yet. Copying local files is [copyFilesSelected].
     */
    fun shareSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val plan = planShare(fileRepository.getFiles(ids))
            if (plan.isEmpty) {
                _messages.tryEmit(UiText.Resource(Res.string.files_share_needs_local))
            } else {
                // Toast from the hand-off result, never
                // optimistically before the clipboard write.
                _shareRequests.tryEmit(
                    ShareRequest(
                        paths = emptyList(),
                        mimeType = "text/plain",
                        text = plan.text,
                        onResult = { result ->
                            if (result is FileShareResult.Copied) {
                                _messages.tryEmit(
                                    UiText.Resource(
                                        Res.string.files_share_links_copied,
                                        plan.links.size
                                    )
                                )
                                if (plan.leftOutNames.isNotEmpty()) {
                                    _messages.tryEmit(
                                        UiText.Resource(
                                            Res.string.files_share_partial,
                                            plan.leftOutNames.size
                                        )
                                    )
                                }
                            } else {
                                _messages.tryEmit(
                                    UiText.Plain(
                                        "Couldn't copy links — clipboard unavailable"
                                    )
                                )
                            }
                        }
                    )
                )
            }
        }
    }

    /** The separate "Copy files" action: local copies as a file list. */
    fun copyFilesSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val plan = planCopyFiles(fileRepository.getFiles(ids))
            if (plan.isEmpty) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_copy_files_none)
                )
            } else {
                _shareRequests.tryEmit(
                    ShareRequest(
                        plan.localPaths, plan.mimeType,
                        onResult = { result ->
                            when (result) {
                                is FileShareResult.Copied -> {
                                    _messages.tryEmit(
                                        UiText.Resource(
                                            Res.string.files_share_copied_count,
                                            result.count
                                        )
                                    )
                                    if (plan.leftOutNames.isNotEmpty()) {
                                        _messages.tryEmit(
                                            UiText.Resource(
                                                Res.string.files_copy_files_partial,
                                                plan.leftOutNames.size
                                            )
                                        )
                                    }
                                }
                                FileShareResult.Empty -> _messages.tryEmit(
                                    UiText.Resource(
                                        Res.string.files_copy_files_none
                                    )
                                )
                                FileShareResult.Failed -> _messages.tryEmit(
                                    UiText.Plain(
                                        "Couldn't copy files — clipboard unavailable"
                                    )
                                )
                            }
                        }
                    )
                )
            }
        }
    }

    fun shelfSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val onShelf = shelfRepository.fileIds().toSet()
            if (ids.all { it in onShelf }) {
                shelfRepository.remove(ids)
                _messages.tryEmit(UiText.Resource(Res.string.shelf_removed))
            } else {
                shelfRepository.add(ids)
                _messages.tryEmit(UiText.Resource(Res.string.files_shelf_added, ids.size))
            }
        }
    }

    fun deleteLocalCopies() {
        val ids = selection.value.toList()
        clearSelection()
        removeLocalCopies(ids)
    }

    fun retryLocalCopyRemoval() {
        removeLocalCopies(pendingLocalCopyIds)
    }

    private fun removeLocalCopies(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            when (val result = fileRepository.deleteLocalCopy(ids)) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyIds = ids
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyIds = emptyList()
                        val kept = result.value.keptOffline
                        _messages.tryEmit(
                            if (kept > 0 && result.value.deletedCount == 0) {
                                UiText.Resource(Res.string.files_kept_offline_copies, kept)
                            } else {
                                UiText.Resource(
                                    Res.string.files_removed_local_copies,
                                    result.value.deletedCount
                                )
                            }
                        )
                    }
                }
                is AppResult.Failure -> report(result.error)
            }
        }
    }

    fun showInfoForSelection() {
        if (selection.value.size > 1) {
            showSelectionProperties()
            return
        }
        val fileId = selection.value.singleOrNull() ?: return
        viewModelScope.launch {
            _infoTarget.value = fileRepository.getFile(fileId)
            clearSelection()
        }
    }

    fun dismissInfo() {
        _infoTarget.value = null
    }

    fun cutSelected(): Boolean {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return false
        clearSelection()
        clipboard.cut(CutItems(ids, emptyList()))
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, ids.size))
        return true
    }

    /** Ctrl+C: pick the selection up as a copy for Ctrl+V in Files or an album. */
    fun copyToClipboardSelected(): Boolean {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return false
        clearSelection()
        clipboard.copy(CutItems(ids, emptyList(), isCut = false))
        _messages.tryEmit(UiText.Resource(Res.string.files_copied_to_clipboard, ids.size))
        return true
    }


    /** The t.me message link for the single selected file, or null when it has none. */
    suspend fun linkForSelection(): String? {
        val fileId = selection.value.singleOrNull() ?: return null
        val file = fileRepository.getFile(fileId) ?: return null
        return TelegramMessageLink.of(file)
    }

    /** Item 1: Copy links for the whole selection, deduped, left-outs counted. */
    suspend fun linksForSelection(): LinkPlan {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return LinkPlan(emptyList(), emptyList())
        return planLinks(fileRepository.getFiles(ids))
    }

    fun notifyLinksCopied(plan: LinkPlan) {
        _messages.tryEmit(
            UiText.Plain(
                when {
                    plan.isEmpty -> "No link yet for the selected files"
                    plan.leftOutNames.isEmpty() ->
                        if (plan.links.size == 1) "Link copied"
                        else "${plan.links.size} links copied"
                    else -> "${plan.links.size} links copied, " +
                        "${plan.leftOutNames.size} left out (no link yet)"
                }
            )
        )
    }

    fun notifyLinkCopied(copied: Boolean) {
        _messages.tryEmit(
            UiText.Resource(
                if (copied) Res.string.files_link_copied
                else Res.string.files_link_unavailable
            )
        )
    }

    fun hasClipboardItems(): Boolean = clipboard.peek() != null

    /**
     * Ctrl+V inside an album: a cut payload moves here (and is cleared
     * once the move ran), a copy payload copies here and stays picked
     * up. Outside an album there is no destination folder, so the key
     * is not consumed.
     */
    fun paste(): Boolean {
        if (!isFolderScopedView) return false
        val items = clipboard.peek() ?: return false
        viewModelScope.launch {
            if (items.isCut) {
                val moved = fileRepository.moveFiles(items.fileIds, scopedFolderId)
                items.folderIds.forEach { fileRepository.moveFolder(it, albumFolderId) }
                moved.reportFailure()
                if (moved is AppResult.Success) clipboard.clearIfMatches(items)
            } else {
                fileRepository.copyFiles(items.fileIds, scopedFolderId).reportFailure()
            }
        }
        return true
    }

    fun toggleSelectAll() {
        if (_allSelected.value) {
            clearSelection()
        } else {
            // Optimistic flip, as in Files: a rapid second Ctrl+A deselects.
            _allSelected.update { true }
            selectAll()
        }
    }

    fun trashSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val trashed = runGuarded(
                onFailure = { failure ->
                    _messages.tryEmit(
                        UiText.Plain(
                            "Could not move to Trash: " +
                                (failure.message ?: "unknown error")
                        )
                    )
                }
            ) {
                trashRepository.moveFilesToTrash(ids).reportFailure()
                true
            } ?: false
            if (trashed) trashHistory.recordTrashed(ids)
        }
    }

    private val trashHistory =
        com.drdisagree.teledrive.presentation.files.TrashUndoHistory(trashRepository)

    fun undo() {
        viewModelScope.launch { trashHistory.undo() }
    }

    fun redo() {
        viewModelScope.launch { trashHistory.redo() }
    }

    fun copySelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clipboard.copy(CutItems(ids, emptyList()))
        _messages.tryEmit(
            UiText.Resource(
                Res.string.files_copied_count,
                ids.size
            )
        )
    }

    /** Right-click: select just this item for the context actions, unless already selected. */
    fun selectForContext(id: String) {
        if (id !in selection.value) selection.value = setOf(id)
    }

    fun downloadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            var queued = 0
            ids.forEach {
                val result = transferRepository.enqueueDownload(it)
                if (result is com.drdisagree.teledrive.core.common.AppResult.Success) {
                    queued++
                } else {
                    result.reportFailure()
                }
            }
            if (queued > 0) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.files_queued_for_download, queued)
                )
            }
        }
    }


    /** Compress to zip, same shared path as Files (wholeness). */
    fun compressSelectedToZip() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val target = com.drdisagree.teledrive.presentation.common
                .compressFilesToZip(
                    ids = ids,
                    fileRepository = fileRepository,
                    transferRepository = transferRepository,
                    cacheDir = storagePaths.cacheDir,
                    emit = { _messages.tryEmit(it) }
                )
            if (target != null) {
                dropImporter.import(listOf(target.absolutePath))
                    ?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun uploadSelected() {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            ids.forEach { transferRepository.enqueueUpload(it).reportFailure() }
        }
    }

    private val _renameTarget = MutableStateFlow<DriveFile?>(null)
    val renameTarget: StateFlow<DriveFile?> = _renameTarget.asStateFlow()

    fun requestRenameSelected() {
        requestRename(selection.value.singleOrNull() ?: return)
    }

    fun requestRename(id: String) {
        viewModelScope.launch { _renameTarget.value = fileRepository.getFile(id) }
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        viewModelScope.launch { fileRepository.renameFile(target.id, newName).reportFailure() }
    }

    fun favoriteSelected(favorite: Boolean) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            fileRepository.setFilesFavorite(ids, favorite)
            _messages.tryEmit(
                UiText.Resource(
                    if (favorite) Res.string.files_favorite_added
                    else Res.string.files_favorite_removed,
                    ids.size
                )
            )
        }
    }

    fun setSelectedAvailableOffline(available: Boolean) {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            val queued = makeAvailableOffline(ids, available = available)
            if (queued > 0) {
                _messages.tryEmit(UiText.Resource(Res.string.files_queued_for_download, queued))
            }
        }
    }

    fun hideSelected(hidden: Boolean) {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            fileRepository.setFilesHidden(ids, hidden)
            _messages.tryEmit(UiText.Resource(Res.string.files_hidden_done, ids.size))
        }
    }

    fun archiveSelected(archived: Boolean) {
        val ids = selection.value.toList()
        clearSelection()
        viewModelScope.launch {
            fileRepository.setFilesArchived(ids, archived)
            _messages.tryEmit(UiText.Resource(Res.string.files_archived_done, ids.size))
        }
    }

    companion object {
        private const val MIN_REFRESH_VISIBLE_MS = 700L
    }
}
